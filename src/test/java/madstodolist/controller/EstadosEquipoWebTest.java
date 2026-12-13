package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Pestaña «Estados» del equipo: un kanban con una columna por estado, como el tablero de GitHub
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EstadosEquipoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private HitoService hitoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Equipo con Ana (logeada) y Luis, y una tarea en cada estado
    class Escenario {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long luis = addUsuario("luis@ua", "Luis Pérez");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long porHacer, enProgreso, hecha, descartada;
        String estados;

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            equipoService.añadirUsuarioAEquipo(equipo, luis);
            porHacer = tareaService.nuevaTareaEquipo(equipo, Set.of(ana, luis), "Crear la API", ana).getId();
            enProgreso = tareaService.nuevaTareaEquipo(equipo, luis, "Maquetar la portada").getId();
            hecha = tareaService.nuevaTareaEquipo(equipo, null, "Diseñar el modelo").getId();
            descartada = tareaService.nuevaTareaEquipo(equipo, null, "Usar MongoDB").getId();
            tareaService.cambiaEstadoTarea(enProgreso, EstadoTareaEnum.IN_PROGRESS);
            tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);
            tareaService.cambiaEstadoTarea(descartada, EstadoTareaEnum.DESCARTADA);
            estados = "/equipos/" + equipo + "/estados";
            when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        }
    }

    // Lo que hay entre la cabecera de una columna (por su estado) y la siguiente
    private static String columna(String html, EstadoTareaEnum estado) {
        int i = html.indexOf("data-estado=\"" + estado + "\"");
        assertThat(i).as("columna " + estado).isPositive();
        int j = html.indexOf("data-estado=\"", i + 1);
        return j < 0 ? html.substring(i) : html.substring(i, j);
    }

    @Test
    public void laVistaDeEstadosTieneUnaColumnaPorEstadoConSusTareas() throws Exception {
        Escenario e = new Escenario();

        String html = this.mockMvc.perform(get(e.estados))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // La pestaña se llama «Estados» (el título de la página lo prueba TitulosPestanaWebTest)
        assertThat(html).contains("href=\"" + e.estados + "\"").contains(">Estados<span class=\"contador-pestana\">")
                .doesNotContain(">Tablero</a>");
        assertThat(columna(html, EstadoTareaEnum.TODO)).contains("Crear la API").contains("Por hacer")
                // Iniciales de sus dos responsables
                .contains(">AG<").contains(">LP<");
        assertThat(columna(html, EstadoTareaEnum.IN_PROGRESS)).contains("Maquetar la portada");
        assertThat(columna(html, EstadoTareaEnum.DONE)).contains("Diseñar el modelo");
        // Las descartadas no salen salvo que se pidan
        assertThat(html).doesNotContain("Usar MongoDB").doesNotContain("data-estado=\"DESCARTADA\"");

        html = this.mockMvc.perform(get(e.estados).param("descartadas", "true"))
                .andReturn().getResponse().getContentAsString();
        assertThat(columna(html, EstadoTareaEnum.DESCARTADA)).contains("Usar MongoDB");
    }

    @Test
    public void soloLosMiembrosVenLaVistaDeEstados() throws Exception {
        Escenario e = new Escenario();
        when(managerUserSession.usuarioLogeado()).thenReturn(addUsuario("pedro@ua", "Pedro"));

        this.mockMvc.perform(get(e.estados)).andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                        .param("estado", "DONE"))
                .andExpect(status().isUnauthorized());
        assertThat(tareaService.findById(e.porHacer).getEstado()).isEqualTo(EstadoTareaEnum.TODO);
    }

    @Test
    public void moverUnaTarjetaCambiaSuEstadoYSePuedeDeshacer() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                        .param("estado", "IN_PROGRESS")
                        .param("hito", "7"))
                .andExpect(redirectedUrl(e.estados + "?hito=7"))
                .andExpect(flash().attribute("mensaje", "«Crear la API» pasa a En progreso"))
                .andExpect(flash().attribute("deshacerTareaId", e.porHacer))
                .andExpect(flash().attribute("deshacerEstado", EstadoTareaEnum.TODO));
        assertThat(tareaService.findById(e.porHacer).getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);

        // El aviso tiene el botón Deshacer, que vuelve a moverla a su estado anterior
        this.mockMvc.perform(get(e.estados)
                        .flashAttr("mensaje", "«Crear la API» pasa a En progreso")
                        .flashAttr("deshacerTareaId", e.porHacer)
                        .flashAttr("deshacerEstado", EstadoTareaEnum.TODO))
                .andExpect(content().string(allOf(
                        containsString("action=\"/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover\""),
                        containsString("name=\"estado\" value=\"TODO\""),
                        containsString("Deshacer"))));
    }

    @Test
    public void cadaTarjetaTieneElMenuMoverAConLosOtrosEstados() throws Exception {
        Escenario e = new Escenario();

        String html = this.mockMvc.perform(get(e.estados)).andReturn().getResponse().getContentAsString();
        String tarjeta = columna(html, EstadoTareaEnum.TODO);

        assertThat(tarjeta).contains("Mover a…")
                .contains("value=\"IN_PROGRESS\"").contains("value=\"DONE\"").contains("value=\"DESCARTADA\"")
                .doesNotContain("name=\"estado\" value=\"TODO\"");
    }

    @Test
    public void laVistaDeEstadosFiltraPorResponsableCategoriaEHito() throws Exception {
        Escenario e = new Escenario();
        Long hito = hitoService.nuevoHito(e.equipo, "Versión 1.0", null, null).getId();
        tareaService.asignaHito(e.enProgreso, hito);

        String html = this.mockMvc.perform(get(e.estados).param("responsable", e.ana.toString()))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Crear la API").doesNotContain("Maquetar la portada");

        html = this.mockMvc.perform(get(e.estados).param("hito", hito.toString()))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Maquetar la portada").doesNotContain("Crear la API")
                .contains("name=\"responsable\"").contains("name=\"hito\"");
    }

    @Test
    public void laVistaDeEstadosMuestraLasTarjetasEnSuOrdenYSePuedenReordenar() throws Exception {
        Escenario e = new Escenario();
        Long segunda = tareaService.nuevaTareaEquipo(e.equipo, null, "Escribir los tests").getId();
        String mover = "/equipos/" + e.equipo + "/tareas/" + segunda + "/mover";

        // Al principio de la columna, como al soltarla encima de la primera
        this.mockMvc.perform(post(mover).param("estado", "TODO").param("ordenar", "true").param("despuesDe", ""))
                .andExpect(redirectedUrl(e.estados))
                .andExpect(flash().attribute("deshacerEstado", EstadoTareaEnum.TODO))
                .andExpect(flash().attribute("deshacerDespuesDe", e.porHacer));

        String html = this.mockMvc.perform(get(e.estados)).andReturn().getResponse().getContentAsString();
        String todo = columna(html, EstadoTareaEnum.TODO);
        assertThat(todo.indexOf("Escribir los tests")).isLessThan(todo.indexOf("Crear la API"));
        // El menú tiene Bajar (detrás de la siguiente) para hacerlo sin arrastrar
        assertThat(todo).contains("Bajar").contains("name=\"despuesDe\" value=\"" + e.porHacer + "\"");

        // Deshacer la vuelve a poner detrás de la que tenía delante
        this.mockMvc.perform(post(mover).param("estado", "TODO").param("ordenar", "true")
                        .param("despuesDe", e.porHacer.toString()))
                .andExpect(status().is3xxRedirection());
        html = this.mockMvc.perform(get(e.estados)).andReturn().getResponse().getContentAsString();
        todo = columna(html, EstadoTareaEnum.TODO);
        assertThat(todo.indexOf("Crear la API")).isLessThan(todo.indexOf("Escribir los tests"));
    }

    //
    // Tareas recurrentes en la vista de estados
    //

    // Hace semanal, con fecha de fin, la tarea por hacer del escenario (creada por Ana, de Ana y Luis)
    private void haceSemanal(Escenario e) {
        tareaService.asignaFechas(e.porHacer, null, LocalDate.of(2026, 12, 15));
        tareaService.asignaRecurrencia(e.porHacer, RecurrenciaTareaEnum.SEMANAL);
    }

    // La tarea del equipo con ese título que no es la original
    private TareaData otraConTitulo(Escenario e, String titulo, Long idOriginal) {
        return tareaService.allTareasEquipo(e.equipo).stream()
                .filter(t -> t.getTitulo().equals(titulo) && !t.getId().equals(idOriginal))
                .findFirst().orElse(null);
    }

    @Test
    public void laVistaDeEstadosMuestraElIndicadorDeRecurrencia() throws Exception {
        // GIVEN la tarea por hacer es semanal
        Escenario e = new Escenario();
        haceSemanal(e);

        // WHEN, THEN su tarjeta muestra «↻ Semanal» con su explicación
        String todo = columna(this.mockMvc.perform(get(e.estados))
                .andReturn().getResponse().getContentAsString(), EstadoTareaEnum.TODO);
        assertThat(todo).contains("↻ Semanal").contains("title=\"Se repite cada semana\"");
    }

    @Test
    public void arrastrarAHechaUnaTareaRecurrenteCreaLaSiguienteCreadaPorQuienLaMueve() throws Exception {
        // GIVEN la tarea por hacer, creada por Ana, es semanal y Luis está logeado
        Escenario e = new Escenario();
        haceSemanal(e);
        when(managerUserSession.usuarioLogeado()).thenReturn(e.luis);

        // WHEN Luis la arrastra a la columna Hecha, al principio
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                        .param("estado", "DONE").param("ordenar", "true").param("despuesDe", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", "«Crear la API» pasa a Hecha"));

        // THEN la original queda hecha y sin recurrencia, y hay una nueva por hacer una semana
        // después, creada por Luis
        TareaData original = tareaService.findById(e.porHacer);
        assertThat(original.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(original.getRecurrencia()).isNull();
        TareaData siguiente = otraConTitulo(e, "Crear la API", e.porHacer);
        assertThat(siguiente).isNotNull();
        assertThat(siguiente.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(siguiente.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(siguiente.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        assertThat(siguiente.getCreadaPorId()).isEqualTo(e.luis);
    }

    @Test
    public void moverAHechaConElMenuUnaTareaRecurrenteCreaLaSiguienteCreadaPorQuienLaMueve() throws Exception {
        // GIVEN la tarea por hacer, creada por Ana, es semanal y Luis está logeado
        Escenario e = new Escenario();
        haceSemanal(e);
        when(managerUserSession.usuarioLogeado()).thenReturn(e.luis);

        // WHEN Luis la pasa a Hecha con el menú «Mover a…» (sin ordenar)
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                        .param("estado", "DONE"))
                .andExpect(status().is3xxRedirection());

        // THEN hay una nueva por hacer, semanal y creada por Luis
        TareaData siguiente = otraConTitulo(e, "Crear la API", e.porHacer);
        assertThat(siguiente).isNotNull();
        assertThat(siguiente.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(siguiente.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        assertThat(siguiente.getCreadaPorId()).isEqualTo(e.luis);
    }

    @Test
    public void deshacerElMovimientoAHechaDejaLaSiguienteRepeticion() throws Exception {
        // GIVEN la tarea por hacer es semanal y se ha movido a Hecha con el menú
        Escenario e = new Escenario();
        haceSemanal(e);
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                .param("estado", "DONE"));

        // WHEN se deshace, devolviéndola a Por hacer
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                        .param("estado", "TODO"))
                .andExpect(status().is3xxRedirection());

        // THEN la original vuelve a Por hacer sin recurrencia y la siguiente repetición sigue ahí
        TareaData original = tareaService.findById(e.porHacer);
        assertThat(original.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(original.getRecurrencia()).isNull();
        assertThat(otraConTitulo(e, "Crear la API", e.porHacer)).isNotNull();
    }
}
