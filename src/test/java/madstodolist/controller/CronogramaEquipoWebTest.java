package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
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

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Pestaña «Cronograma» del equipo (como la vista Roadmap de GitHub Projects): una barra por
// tarea desde su inicio hasta su fin, por semanas, con hoy y las fechas límite de los hitos
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class CronogramaEquipoWebTest {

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

    private static final LocalDate HOY = LocalDate.now();
    // Por defecto empieza el lunes de hace dos semanas
    private static final LocalDate DESDE = HOY.minusWeeks(2).with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Columna (1 = el primer día) de una fecha en el cronograma por defecto
    private static long columna(LocalDate fecha) {
        return ChronoUnit.DAYS.between(DESDE, fecha) + 1;
    }

    class Escenario {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long luis = addUsuario("luis@ua", "Luis Pérez");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long api, retrasada, hecha, sinFechas;
        String url;

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            equipoService.añadirUsuarioAEquipo(equipo, luis);
            api = tareaService.nuevaTareaEquipo(equipo, Set.of(ana, luis), "Crear la API", ana).getId();
            tareaService.asignaFechas(api, HOY, HOY.plusDays(2));
            retrasada = tareaService.nuevaTareaEquipo(equipo, luis, "Revisar la PR").getId();
            tareaService.asignaFechas(retrasada, HOY.minusDays(5), HOY.minusDays(1));
            hecha = tareaService.nuevaTareaEquipo(equipo, null, "Diseñar el modelo").getId();
            tareaService.asignaFechas(hecha, HOY.minusDays(6), HOY.minusDays(3));
            tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);
            sinFechas = tareaService.nuevaTareaEquipo(equipo, null, "Pensar el logo").getId();
            url = "/equipos/" + equipo + "/cronograma";
            when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        }
    }

    // El trozo de la fila de una tarea (desde su título hasta el final de la fila)
    private static String fila(String html, String titulo) {
        int i = html.indexOf(">" + titulo + "<");
        assertThat(i).as(titulo).isPositive();
        int j = html.indexOf("</li>", i);
        return html.substring(i, j);
    }

    @Test
    public void cadaTareaTieneUnaBarraDesdeSuInicioHastaSuFin() throws Exception {
        Escenario e = new Escenario();

        String html = this.mockMvc.perform(get(e.url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("href=\"" + e.url + "\"");
        assertThat(fila(html, "Crear la API"))
                .contains("grid-column: " + columna(HOY) + " / " + (columna(HOY.plusDays(2)) + 1));
        // Hoy, marcado con una línea vertical
        assertThat(html).contains("class=\"linea-hoy\"").contains("grid-column: " + columna(HOY) + " /");
        // En rojo las que no están hechas y su fin ya pasó
        assertThat(fila(html, "Revisar la PR")).contains("barra-retrasada");
        assertThat(fila(html, "Diseñar el modelo")).doesNotContain("barra-retrasada");
        // Las que no tienen fechas van en una lista aparte
        int sinFechas = html.indexOf("Sin fechas");
        assertThat(sinFechas).isPositive();
        assertThat(html.indexOf("Pensar el logo")).isGreaterThan(sinFechas);
    }

    @Test
    public void soloLosMiembrosVenElCronograma() throws Exception {
        Escenario e = new Escenario();
        when(managerUserSession.usuarioLogeado()).thenReturn(addUsuario("pedro@ua", "Pedro"));

        this.mockMvc.perform(get(e.url)).andExpect(status().isUnauthorized());
    }

    @Test
    public void sePuedeIrALasSemanasAnterioresYSiguientes() throws Exception {
        Escenario e = new Escenario();

        // Un miércoles: empieza el lunes de esa semana
        String html = this.mockMvc.perform(get(e.url).param("desde", "2026-01-07"))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("05/01").contains("desde=2025-12-08").contains("desde=2026-02-02");
        // Hoy cae fuera: no hay línea, y las tareas de ahora no tienen barra
        assertThat(html).doesNotContain("class=\"linea-hoy\"");
        assertThat(fila(html, "Crear la API")).doesNotContain("grid-column");
    }

    @Test
    public void lasFechasLimiteDeLosHitosSeMarcan() throws Exception {
        Escenario e = new Escenario();
        hitoService.nuevoHito(e.equipo, "Versión 1.0", null, HOY.plusDays(7));
        hitoService.nuevoHito(e.equipo, "Sin fecha", null, null);

        String html = this.mockMvc.perform(get(e.url)).andReturn().getResponse().getContentAsString();

        assertThat(html).contains("class=\"marca-hito\"").contains("Versión 1.0")
                .contains("grid-column: " + columna(HOY.plusDays(7)) + " /");
        // Solo el que tiene fecha límite
        assertThat(html.split("class=\"marca-hito\"", -1).length - 1).isEqualTo(1);
    }

    @Test
    public void seAgrupaPorResponsableOPorHito() throws Exception {
        Escenario e = new Escenario();
        Long hito = hitoService.nuevoHito(e.equipo, "Versión 1.0", null, null).getId();
        tareaService.asignaHito(e.api, hito);

        String html = this.mockMvc.perform(get(e.url).param("agrupar", "responsable"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("class=\"grupo-cronograma\"").contains("Ana García").contains("Luis Pérez")
                .contains("Sin asignar");
        // La tarea compartida sale en los dos
        assertThat(html.split(">Crear la API<", -1).length - 1).isEqualTo(2);

        html = this.mockMvc.perform(get(e.url).param("agrupar", "hito"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("Versión 1.0").contains("Sin hito");
        assertThat(html.indexOf(">Crear la API<")).isLessThan(html.indexOf("Sin hito"));
    }

    @Test
    public void elCronogramaFiltraComoElTablero() throws Exception {
        Escenario e = new Escenario();

        String html = this.mockMvc.perform(get(e.url).param("responsable", e.luis.toString()))
                .andReturn().getResponse().getContentAsString();

        assertThat(html).contains("Revisar la PR").contains("Crear la API").doesNotContain("Diseñar el modelo");
    }
}
