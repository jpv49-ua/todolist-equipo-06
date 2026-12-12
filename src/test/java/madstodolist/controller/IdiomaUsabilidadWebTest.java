package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.AgendaDias;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import javax.servlet.http.Cookie;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Las novedades de usabilidad en inglés (cookie «idioma» = en): Hoy, la paleta Ctrl/⌘+K, cambiar el
// título en la lista, las acciones en lote, mover fechas en el calendario, los atajos y los textos
// que escriben los scripts
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaUsabilidadWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long anaId;

    @BeforeEach
    public void anaLogeada() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        anaId = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
    }

    private Long tarea(String titulo) {
        return tareaService.nuevaTareaUsuario(anaId, titulo).getId();
    }

    @Test
    public void hoySaleEnIngles() throws Exception {
        // GIVEN
        // Una tarea vencida y otra que acaba hoy
        LocalDate hoy = LocalDate.now();
        tareaService.asignaFechas(tarea("Pagar el alquiler"), null, hoy.minusDays(2));
        tareaService.asignaFechas(tarea("Llamar al banco"), null, hoy);

        // WHEN, THEN
        // la página, sus grupos y sus botones salen en inglés
        this.mockMvc.perform(get("/usuarios/" + anaId + "/hoy").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<html lang=\"en\""),
                        containsString("<title>Today</title>"),
                        containsString("<h1>Today</h1>"),
                        containsString(">Overdue</span>"),
                        containsString("title=\"Mark as done\""),
                        containsString("aria-label=\"Mark “Llamar al banco” as done\""),
                        not(containsString("Vencidas")))));
    }

    @Test
    public void hoySinTareasSaleEnIngles() throws Exception {
        // WHEN, THEN
        // sin nada que hacer, el estado vacío sale en inglés
        this.mockMvc.perform(get("/usuarios/" + anaId + "/hoy").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("Nothing for today or this week"),
                        containsString(">See all my tasks</a>"))));
    }

    @Test
    public void laAgendaDeHoyLlevaLaFechaYLosGruposEnSuIdioma() {
        // GIVEN
        // El sábado 12 de diciembre de 2026, una tarea que acaba mañana
        LocalDate sabado = LocalDate.of(2026, 12, 12);
        TareaData manana = new TareaData();
        manana.setId(1L);
        manana.setTitulo("Comprar pan");
        manana.setEstado(EstadoTareaEnum.TODO);
        manana.setFechaFin(sabado.plusDays(1));

        // WHEN
        AgendaDias enIngles = new AgendaDias(sabado, List.of(manana), Locale.ENGLISH);
        AgendaDias enEspanyol = new AgendaDias(sabado, List.of(manana));

        // THEN
        // la fecha de la cabecera y el nombre del grupo van en el idioma pedido (en español, por defecto)
        assertThat(enIngles.getFechaHoy()).isEqualTo("Saturday, December 12");
        assertThat(enIngles.getGrupos().get(0).getTitulo()).isEqualTo("Tomorrow");
        assertThat(enEspanyol.getFechaHoy()).isEqualTo("Sábado, 12 de diciembre");
        assertThat(enEspanyol.getGrupos().get(0).getTitulo()).isEqualTo("Mañana");
    }

    @Test
    public void laPaletaDevuelveLasPaginasYLasTareasEnIngles() throws Exception {
        // GIVEN
        // Una tarea personal
        tarea("Comprar pan");

        // WHEN
        String paginas = this.mockMvc.perform(get("/buscar.json").cookie(INGLES).param("q", ""))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        String tareas = this.mockMvc.perform(get("/buscar.json").cookie(INGLES).param("q", "pan"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);

        // THEN
        // los nombres de las páginas y el detalle de las tareas van en inglés
        assertThat(paginas).contains("\"titulo\":\"Today\"", "\"detalle\":\"Overdue and next 7 days\"",
                "\"titulo\":\"My tasks\"", "\"detalle\":\"Page\"", "\"titulo\":\"Account\"")
                .doesNotContain("Página");
        assertThat(tareas).contains("\"titulo\":\"Comprar pan\"", "\"detalle\":\"My tasks · To do\"");
    }

    @Test
    public void cambiarElTituloEnLaListaAvisaEnIngles() throws Exception {
        // GIVEN
        // Una tarea
        Long id = tarea("Práctica 3");

        // WHEN, THEN
        // con fetch, un título vacío da el error en inglés
        this.mockMvc.perform(post("/tareas/" + id + "/titulo").cookie(INGLES)
                        .header("X-Requested-With", "fetch").param("titulo", " "))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("The task title cannot be empty"));
        // y sin JavaScript, el aviso de que ha cambiado también sale en inglés
        this.mockMvc.perform(post("/tareas/" + id + "/titulo").cookie(INGLES).param("titulo", "Práctica 4"))
                .andExpect(flash().attribute("mensaje", "Title changed"));
    }

    @Test
    public void lasAccionesEnLoteYDeshacerlasAvisanEnIngles() throws Exception {
        // GIVEN
        // Dos tareas
        Long una = tarea("Una");
        Long otra = tarea("Otra");

        // WHEN, THEN
        // destacar las dos avisa en inglés, y deshacerlo (en la misma sesión) también
        MockHttpSession sesion = new MockHttpSession();
        this.mockMvc.perform(post("/usuarios/" + anaId + "/tareas/lote").cookie(INGLES).session(sesion)
                        .param("ids", una.toString(), otra.toString()).param("accion", "destacar"))
                .andExpect(flash().attribute("avisoDeshacer", "2 tasks starred"));
        this.mockMvc.perform(post("/usuarios/" + anaId + "/tareas/deshacer-borrado").cookie(INGLES).session(sesion))
                .andExpect(flash().attribute("mensaje", "Undone: 2 tasks starred"));
        // y una tarea ajena o que ya no existe se explica en inglés
        this.mockMvc.perform(post("/usuarios/" + anaId + "/tareas/lote").cookie(INGLES)
                        .param("ids", una.toString(), "999999").param("accion", "hecha"))
                .andExpect(flash().attribute("error", "No task has been changed: 1 of the chosen ones is not one "
                        + "of your tasks or no longer exists (maybe it was deleted in another tab). Reload the page and try again."));
    }

    @Test
    public void moverLasFechasEnElCalendarioAvisaEnIngles() throws Exception {
        // GIVEN
        // Una tarea que acaba el 15/12/2026 y otra sin fechas
        Long conFecha = tarea("Entregar");
        tareaService.asignaFechas(conFecha, null, LocalDate.of(2026, 12, 15));
        Long sinFechas = tarea("Pensar");

        // WHEN, THEN
        // moverla un día avisa en inglés, y si no tiene fechas, el error también
        this.mockMvc.perform(post("/tareas/" + conFecha + "/fechas/mover").cookie(INGLES).param("dias", "1"))
                .andExpect(flash().attribute("mensaje", "Dates of “Entregar” moved: until 16/12/2026"));
        this.mockMvc.perform(post("/tareas/" + sinFechas + "/fechas/mover").cookie(INGLES).param("dias", "1"))
                .andExpect(flash().attribute("error", "The task “Pensar” has no dates to move"));
    }

    @Test
    public void laListaLosAtajosYLosTextosDeLosScriptsSalenEnIngles() throws Exception {
        // GIVEN
        // Una tarea
        tarea("Comprar pan");

        // WHEN, THEN
        // el salto al contenido, la paleta, la ayuda de atajos, la barra de lote, el lápiz para
        // cambiar el título y los textos que reciben los scripts van en inglés
        this.mockMvc.perform(get("/usuarios/" + anaId + "/tareas").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString(">Skip to content</a>"),
                        containsString("placeholder=\"Search tasks, teams or pages…\""),
                        containsString(">Keyboard shortcuts</h2>"),
                        containsString(">Show this help</td>"),
                        containsString(">0 selected</span>"),
                        containsString(">Mark as done</button>"),
                        containsString("aria-label=\"Select “Comprar pan”\""),
                        containsString("aria-label=\"Rename\""),
                        containsString("'js.titulo.cambiado': \"Title changed to"),
                        containsString("'js.deshacer': \"Undo\""),
                        containsString("'js.lote.varias': \"{0} selected\""),
                        not(containsString("Saltar al contenido")),
                        not(containsString("Marcar hechas")))));
    }

    @Test
    public void unEquipoMuestraSusTarjetasEnIngles() throws Exception {
        // GIVEN
        // Un equipo de Ana con una tarea suya
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Crear la API");

        // WHEN, THEN
        // las opciones de la tarjeta en Estados y Reparto salen en inglés
        for (String vista : new String[]{"/estados", "/reparto"}) {
            this.mockMvc.perform(get("/equipos/" + equipoId + vista).cookie(INGLES))
                    .andExpect(content().string(allOf(
                            containsString(">Rename</button>"),
                            containsString(">Edit</a>"),
                            containsString(">Duplicate</a>"),
                            containsString(">Delete</button>"),
                            not(containsString("Cambiar título")))));
        }
    }
}
