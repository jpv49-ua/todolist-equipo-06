package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.EquipoService;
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
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

// Filtros por estado y por categoría en el calendario, como en el listado de tareas
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class CalendarioFiltrosWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long usuarioLogeado() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());
        return usuario.getId();
    }

    // Una tarea personal el día dado de diciembre de 2026, en ese estado
    private Long tareaEnDiciembre(Long usuarioId, String titulo, int dia, EstadoTareaEnum estado) {
        TareaData tarea = tareaService.nuevaTareaUsuario(usuarioId, titulo);
        tareaService.asignaFechas(tarea.getId(), LocalDate.of(2026, 12, dia), null);
        tareaService.cambiaEstadoTarea(tarea.getId(), estado);
        return tarea.getId();
    }

    private String html(String url) throws Exception {
        return this.mockMvc.perform(get(url)).andReturn().getResponse().getContentAsString();
    }

    @Test
    public void alFiltrarPorUnEstadoSoloSalenLasTareasEnEseEstado() throws Exception {
        // GIVEN una tarea por hacer y otra en progreso en diciembre
        Long usuarioId = usuarioLogeado();
        tareaEnDiciembre(usuarioId, "Lavar coche", 3, EstadoTareaEnum.TODO);
        tareaEnDiciembre(usuarioId, "Renovar DNI", 4, EstadoTareaEnum.IN_PROGRESS);

        // WHEN filtra el calendario por «En progreso»
        String html = html("/usuarios/" + usuarioId + "/calendario?mes=2026-12&estado=IN_PROGRESS");

        // THEN solo sale la que está en progreso
        assertThat(html).contains("Renovar DNI").doesNotContain("Lavar coche");
    }

    @Test
    public void alFiltrarPorUnaCategoriaSoloSalenLasTareasConEsaCategoria() throws Exception {
        // GIVEN una tarea con la categoría «Casa» y otra sin ella en diciembre
        Long usuarioId = usuarioLogeado();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long lavar = tareaEnDiciembre(usuarioId, "Lavar coche", 3, EstadoTareaEnum.TODO);
        tareaService.asignaCategorias(lavar, Set.of(casa));
        tareaEnDiciembre(usuarioId, "Renovar DNI", 4, EstadoTareaEnum.TODO);

        // WHEN filtra el calendario por «Casa»
        String html = html("/usuarios/" + usuarioId + "/calendario?mes=2026-12&categoria=" + casa);

        // THEN solo sale la que tiene esa categoría
        assertThat(html).contains("Lavar coche").doesNotContain("Renovar DNI");
    }

    @Test
    public void losDosFiltrosFuncionanCombinados() throws Exception {
        // GIVEN tres tareas en diciembre: de «Casa» en progreso, de «Casa» por hacer y en progreso sin categoría
        Long usuarioId = usuarioLogeado();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long lavar = tareaEnDiciembre(usuarioId, "Lavar coche", 3, EstadoTareaEnum.IN_PROGRESS);
        Long fontanero = tareaEnDiciembre(usuarioId, "Llamar al fontanero", 5, EstadoTareaEnum.TODO);
        tareaService.asignaCategorias(lavar, Set.of(casa));
        tareaService.asignaCategorias(fontanero, Set.of(casa));
        tareaEnDiciembre(usuarioId, "Renovar DNI", 4, EstadoTareaEnum.IN_PROGRESS);

        // WHEN filtra por «Casa» y «En progreso» a la vez
        String html = html("/usuarios/" + usuarioId + "/calendario?mes=2026-12&categoria=" + casa + "&estado=IN_PROGRESS");

        // THEN solo sale la que cumple los dos
        assertThat(html).contains("Lavar coche").doesNotContain("Llamar al fontanero").doesNotContain("Renovar DNI");
    }

    @Test
    public void elCalendarioTieneLosChipsDeCategoriaYEstadoConLosElegidos() throws Exception {
        // GIVEN un usuario con la categoría «Casa»
        Long usuarioId = usuarioLogeado();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();

        // WHEN abre el calendario de diciembre filtrado por «Casa» y «En progreso»
        String html = html("/usuarios/" + usuarioId + "/calendario?mes=2026-12&categoria=" + casa + "&estado=IN_PROGRESS");

        // THEN están los desplegables del listado, con lo elegido, en un formulario que se queda en ese mes
        assertThat(html).containsPattern("<form class=\"chips\"[^>]*action=\"/usuarios/" + usuarioId + "/calendario\"");
        assertThat(html).contains("<input type=\"hidden\" name=\"mes\" value=\"2026-12\"/>");
        assertThat(html).containsPattern("<select[^>]*name=\"categoria\"");
        assertThat(html).containsPattern("<option value=\"" + casa + "\" selected=\"selected\">Casa</option>");
        assertThat(html).containsPattern("<select[^>]*name=\"estado\"");
        assertThat(html).containsPattern("<option value=\"IN_PROGRESS\" selected=\"selected\">");
    }

    @Test
    public void losFiltrosSeMantienenAlIrAlMesAnteriorAlSiguienteYAHoy() throws Exception {
        // GIVEN un usuario con la categoría «Casa»
        Long usuarioId = usuarioLogeado();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        String calendario = "/usuarios/" + usuarioId + "/calendario";
        String filtros = "categoria=" + casa + "&amp;estado=IN_PROGRESS";

        // WHEN abre el calendario de diciembre filtrado por «Casa» y «En progreso»
        String html = html(calendario + "?mes=2026-12&categoria=" + casa + "&estado=IN_PROGRESS");

        // THEN los enlaces a Hoy, al mes anterior y al siguiente llevan los dos filtros
        assertThat(html).contains("href=\"" + calendario + "?" + filtros + "\"");
        assertThat(html).contains("href=\"" + calendario + "?mes=2026-11&amp;" + filtros + "\"");
        assertThat(html).contains("href=\"" + calendario + "?mes=2027-01&amp;" + filtros + "\"");
    }

    @Test
    public void elSelectorListaLlevaLosFiltrosDelCalendarioAlListado() throws Exception {
        // GIVEN un usuario con la categoría «Casa»
        Long usuarioId = usuarioLogeado();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();

        // WHEN abre el calendario filtrado por «Casa» y «En progreso»
        String html = html("/usuarios/" + usuarioId + "/calendario?mes=2026-12&categoria=" + casa + "&estado=IN_PROGRESS");

        // THEN «Lista» lleva al listado con los mismos filtros
        assertThat(html).containsPattern("href=\"/usuarios/" + usuarioId + "/tareas\\?categoria=" + casa
                + "&amp;estado=IN_PROGRESS\"[^>]*>Lista<");
    }

    @Test
    public void elSelectorCalendarioLlevaLosFiltrosDelListadoAlCalendario() throws Exception {
        // GIVEN un usuario con la categoría «Casa»
        Long usuarioId = usuarioLogeado();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();

        // WHEN abre su listado filtrado por «Casa» y «En progreso»
        String html = html("/usuarios/" + usuarioId + "/tareas?categoria=" + casa + "&estado=IN_PROGRESS");

        // THEN «Calendario» lleva al calendario con los mismos filtros
        assertThat(html).containsPattern("href=\"/usuarios/" + usuarioId + "/calendario\\?categoria=" + casa
                + "&amp;estado=IN_PROGRESS\"[^>]*>Calendario<");
    }

    @Test
    public void enElCalendarioDelEquipoSeFiltraIgualConLasCategoriasDelEquipo() throws Exception {
        // GIVEN un equipo con la categoría «Backend» y tres tareas en diciembre: de «Backend» en
        // progreso, de «Backend» por hacer y en progreso sin categoría
        Long usuarioId = usuarioLogeado();
        EquipoData equipo = equipoService.crearEquipo("Proyecto Web");
        equipoService.añadirUsuarioAEquipo(equipo.getId(), usuarioId);
        Long backend = categoriaService.nuevaCategoriaEquipo(equipo.getId(), "Backend").getId();
        Long api = tareaEquipoEnDiciembre(equipo.getId(), "Crear la API", 3, EstadoTareaEnum.IN_PROGRESS);
        Long tests = tareaEquipoEnDiciembre(equipo.getId(), "Escribir los tests", 5, EstadoTareaEnum.TODO);
        tareaService.asignaCategorias(api, Set.of(backend));
        tareaService.asignaCategorias(tests, Set.of(backend));
        tareaEquipoEnDiciembre(equipo.getId(), "Maquetar la portada", 4, EstadoTareaEnum.IN_PROGRESS);

        // WHEN filtra el calendario del equipo por «Backend» y «En progreso»
        String html = html("/equipos/" + equipo.getId() + "/calendario?mes=2026-12&categoria=" + backend
                + "&estado=IN_PROGRESS");

        // THEN solo sale la que cumple los dos, y el chip de categoría tiene las del equipo
        assertThat(html).contains("Crear la API").doesNotContain("Escribir los tests").doesNotContain("Maquetar la portada");
        assertThat(html).containsPattern("<option value=\"" + backend + "\" selected=\"selected\">Backend</option>");
    }

    @Test
    public void enElEquipoElSelectorListaLlevaLaCategoriaDelCalendarioAEstados() throws Exception {
        // GIVEN un equipo con la categoría «Backend»
        Long usuarioId = usuarioLogeado();
        EquipoData equipo = equipoService.crearEquipo("Proyecto Web");
        equipoService.añadirUsuarioAEquipo(equipo.getId(), usuarioId);
        Long backend = categoriaService.nuevaCategoriaEquipo(equipo.getId(), "Backend").getId();

        // WHEN abre el calendario del equipo filtrado por «Backend» y «En progreso»
        String html = html("/equipos/" + equipo.getId() + "/calendario?mes=2026-12&categoria=" + backend
                + "&estado=IN_PROGRESS");

        // THEN «Lista» lleva a Estados con la categoría (el estado no: allí cada estado es una columna)
        assertThat(html).containsPattern("href=\"/equipos/" + equipo.getId() + "/estados\\?categoria=" + backend
                + "\"[^>]*>Lista<");
    }

    @Test
    public void enElEquipoElSelectorCalendarioLlevaLaCategoriaDeEstadosAlCalendario() throws Exception {
        // GIVEN un equipo con la categoría «Backend»
        Long usuarioId = usuarioLogeado();
        EquipoData equipo = equipoService.crearEquipo("Proyecto Web");
        equipoService.añadirUsuarioAEquipo(equipo.getId(), usuarioId);
        Long backend = categoriaService.nuevaCategoriaEquipo(equipo.getId(), "Backend").getId();

        // WHEN abre Estados filtrado por «Backend»
        String html = html("/equipos/" + equipo.getId() + "/estados?categoria=" + backend);

        // THEN «Calendario» lleva al calendario del equipo con esa categoría
        assertThat(html).containsPattern("href=\"/equipos/" + equipo.getId() + "/calendario\\?categoria=" + backend
                + "\"[^>]*>Calendario<");
    }

    // Una tarea del equipo, sin asignar, el día dado de diciembre de 2026, en ese estado
    private Long tareaEquipoEnDiciembre(Long equipoId, String titulo, int dia, EstadoTareaEnum estado) {
        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, List.of(), titulo, null);
        tareaService.asignaFechas(tarea.getId(), LocalDate.of(2026, 12, dia), null);
        tareaService.cambiaEstadoTarea(tarea.getId(), estado);
        return tarea.getId();
    }
}
