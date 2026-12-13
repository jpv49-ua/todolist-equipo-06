package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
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
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import javax.servlet.http.Cookie;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.stringContainsInOrder;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Página de estadísticas personales: una barra con las tareas hechas y pendientes del usuario
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EstadisticasUsuarioWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long anaId;
    private String url;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private void tarea(String titulo, EstadoTareaEnum estado) {
        Long id = tareaService.nuevaTareaUsuario(anaId, titulo).getId();
        tareaService.cambiaEstadoTarea(id, estado);
    }

    @BeforeEach
    public void anaLogeada() {
        anaId = registra("ana@ua", "Ana García");
        url = "/usuarios/" + anaId + "/estadisticas";
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
    }

    @Test
    public void laPaginaMuestraLosNumerosElPorcentajeYLaLeyenda() throws Exception {
        // GIVEN Ana con 1 tarea hecha, 2 pendientes y 1 descartada
        tarea("Lavar el coche", EstadoTareaEnum.DONE);
        tarea("Comprar pan", EstadoTareaEnum.TODO);
        tarea("Estudiar", EstadoTareaEnum.IN_PROGRESS);
        tarea("Pintar", EstadoTareaEnum.DESCARTADA);

        // WHEN entra en sus estadísticas
        // THEN ve el título, los números y el porcentaje al lado de la barra, las descartadas
        // aparte y la leyenda de los colores
        this.mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<title>Estadísticas</title>"),
                        containsString("class=\"progress-stacked"),
                        containsString("1 de 3 hechas (33 %)"),
                        containsString("Pendientes: 2"),
                        containsString("Descartadas: 1"),
                        stringContainsInOrder("class=\"leyenda-estadisticas", "text-bg-success", "Hechas",
                                "text-bg-warning", "Pendientes"),
                        not(containsString("No hay tareas")))));
    }

    @Test
    public void cadaSegmentoDeLaBarraTieneSusAtributosAria() throws Exception {
        // GIVEN Ana con 1 tarea hecha y 2 pendientes
        tarea("Lavar el coche", EstadoTareaEnum.DONE);
        tarea("Comprar pan", EstadoTareaEnum.TODO);
        tarea("Estudiar", EstadoTareaEnum.TODO);

        // WHEN entra en sus estadísticas
        // THEN cada segmento es una progressbar con su valor, su mínimo, su máximo y su texto,
        // y su ancho es su porcentaje
        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        stringContainsInOrder("role=\"progressbar\"", "aria-valuenow=\"1\"", "aria-valuemin=\"0\"",
                                "aria-valuemax=\"3\"", "aria-label=\"1 hecha de 3\"", "width: 33%",
                                "text-bg-success"),
                        stringContainsInOrder("role=\"progressbar\"", "aria-valuenow=\"2\"", "aria-valuemin=\"0\"",
                                "aria-valuemax=\"3\"", "aria-label=\"2 pendientes de 3\"", "width: 67%",
                                "text-bg-warning"))));
    }

    @Test
    public void lasEtiquetasAccesiblesConCeroYConUnaTareaVanEnSingularOPlural() throws Exception {
        // GIVEN Ana con 1 tarea pendiente y ninguna hecha
        tarea("Comprar pan", EstadoTareaEnum.TODO);

        // WHEN entra en sus estadísticas
        // THEN las etiquetas dicen «0 hechas de 1» y «1 pendiente de 1»
        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        containsString("aria-label=\"0 hechas de 1\""),
                        containsString("aria-label=\"1 pendiente de 1\""),
                        containsString("0 de 1 hechas (0 %)"))));
    }

    @Test
    public void sinTareasMuestraNoHayTareasEnLugarDeLaBarra() throws Exception {
        // GIVEN Ana con solo una tarea descartada
        tarea("Pintar", EstadoTareaEnum.DESCARTADA);

        // WHEN entra en sus estadísticas
        // THEN no hay barra, sino «No hay tareas», y se ve la descartada
        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        containsString("No hay tareas"),
                        containsString("Descartadas: 1"),
                        not(containsString("role=\"progressbar\"")))));
    }

    @Test
    public void soloCuentanLasTareasPersonales() throws Exception {
        // GIVEN Ana con una tarea personal hecha y una de equipo pendiente
        tarea("Lavar el coche", EstadoTareaEnum.DONE);
        Long equipo = equipoService.crearEquipo("Proyecto", anaId).getId();
        tareaService.nuevaTareaEquipo(equipo, Set.of(anaId), "Crear la API", anaId);

        // WHEN entra en sus estadísticas
        // THEN solo cuenta la personal
        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        containsString("1 de 1 hechas (100 %)"),
                        containsString("Pendientes: 0"))));
    }

    @Test
    public void lasEstadisticasDeOtroUsuarioDan401() throws Exception {
        // GIVEN Bea, otro usuario
        Long beaId = registra("bea@ua", "Bea");

        // WHEN Ana intenta ver las estadísticas de Bea
        // THEN no está autorizada
        this.mockMvc.perform(get("/usuarios/" + beaId + "/estadisticas"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void sinUsuarioLogeadoDa401() throws Exception {
        // GIVEN nadie logeado
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN / THEN entrar en las estadísticas de Ana da 401
        this.mockMvc.perform(get(url))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void elMenuLateralEnlazaALasEstadisticasYLaBarraInferiorNo() throws Exception {
        // GIVEN Ana logeada
        // WHEN entra en cualquier página
        String html = this.mockMvc.perform(get("/about"))
                .andReturn().getResponse().getContentAsString();

        // THEN el menú lateral (escritorio) enlaza a sus estadísticas, debajo de sus tareas y de Destacadas
        assertThat(html).containsPattern("class=\"menu-enlaces[\\s\\S]*href=\"/usuarios/" + anaId
                + "/tareas\">Tareas</a></li>\\s*<li><a [^>]*>Destacadas</a></li>\\s*<li><a [^>]*href=\"/usuarios/" + anaId
                + "/estadisticas\">Estadísticas</a>");
        // Y la barra inferior (móvil) no: en móvil se llega con el selector de vista
        String barraInferior = html.substring(html.indexOf("class=\"barra-inferior"));
        assertThat(barraInferior).doesNotContain("/estadisticas");
    }

    @Test
    public void elSelectorDeVistaDelListadoTieneListaCalendarioYEstadisticas() throws Exception {
        // GIVEN Ana logeada
        // WHEN entra en su listado de tareas
        // THEN el selector de vista tiene Lista (activa), Calendario y Estadísticas, en ese orden
        this.mockMvc.perform(get("/usuarios/" + anaId + "/tareas"))
                .andExpect(content().string(stringContainsInOrder(
                        "class=\"selector-vista\"",
                        "aria-current=\"page\"", ">Lista</a>",
                        "href=\"/usuarios/" + anaId + "/calendario\">Calendario</a>",
                        "href=\"/usuarios/" + anaId + "/estadisticas\">Estadísticas</a>",
                        "</nav>")));
    }

    @Test
    public void elSelectorDeVistaDelCalendarioTieneEstadisticas() throws Exception {
        // GIVEN Ana logeada
        // WHEN entra en su calendario
        // THEN el selector de vista tiene Lista, Calendario (activa) y Estadísticas, en ese orden
        this.mockMvc.perform(get("/usuarios/" + anaId + "/calendario"))
                .andExpect(content().string(stringContainsInOrder(
                        "class=\"selector-vista\"",
                        "href=\"/usuarios/" + anaId + "/tareas\">Lista</a>",
                        "aria-current=\"page\"", ">Calendario</a>",
                        "href=\"/usuarios/" + anaId + "/estadisticas\">Estadísticas</a>",
                        "</nav>")));
    }

    @Test
    public void elSelectorDeVistaMarcaEstadisticasEnSuPagina() throws Exception {
        // GIVEN Ana logeada
        // WHEN entra en sus estadísticas
        String html = this.mockMvc.perform(get(url))
                .andReturn().getResponse().getContentAsString();

        // THEN el selector enlaza a la lista y al calendario y marca Estadísticas como la vista actual
        String selector = html.substring(html.indexOf("class=\"selector-vista\""));
        selector = selector.substring(0, selector.indexOf("</nav>"));
        assertThat(selector).contains("href=\"/usuarios/" + anaId + "/tareas\">Lista</a>",
                "href=\"/usuarios/" + anaId + "/calendario\">Calendario</a>");
        assertThat(selector).containsPattern("<a[^>]*aria-current=\"page\"[^>]*>Estadísticas</a>");
        assertThat(selector).doesNotContainPattern("aria-current=\"page\"[^>]*>(Lista|Calendario)</a>");
    }

    @Test
    public void elSelectorDeVistaDeLasPaginasDeEquipoNoCambia() throws Exception {
        // GIVEN Ana, miembro de un equipo
        Long equipo = equipoService.crearEquipo("Proyecto", anaId).getId();

        // WHEN entra en los Estados del equipo y en su calendario
        // THEN el selector de vista sigue con solo Lista y Calendario
        for (String pagina : new String[]{"/equipos/" + equipo + "/estados", "/equipos/" + equipo + "/calendario"}) {
            String html = this.mockMvc.perform(get(pagina))
                    .andReturn().getResponse().getContentAsString();
            String selector = html.substring(html.indexOf("class=\"selector-vista\""));
            selector = selector.substring(0, selector.indexOf("</nav>"));
            assertThat(selector).contains(">Lista</a>", ">Calendario</a>").doesNotContain("Estadísticas");
        }
    }

    @Test
    public void elEnlaceDelMenuSeMarcaEnLaPaginaDeEstadisticas() throws Exception {
        // GIVEN Ana logeada
        // WHEN entra en sus estadísticas
        // THEN el enlace del menú está marcado como la página actual
        this.mockMvc.perform(get(url))
                .andExpect(content().string(containsString(
                        "aria-current=\"page\" href=\"/usuarios/" + anaId + "/estadisticas\">Estadísticas</a>")));
    }

    @Test
    public void laPaginaEnIngles() throws Exception {
        // GIVEN Ana con 1 tarea hecha, 1 pendiente y 1 descartada
        tarea("Lavar el coche", EstadoTareaEnum.DONE);
        tarea("Comprar pan", EstadoTareaEnum.TODO);
        tarea("Pintar", EstadoTareaEnum.DESCARTADA);

        // WHEN entra en sus estadísticas con la cookie idioma=en
        // THEN todo sale en inglés, también las etiquetas accesibles y el menú
        this.mockMvc.perform(get(url).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Statistics</title>"),
                        containsString("1 of 2 done (50%)"),
                        containsString("Pending: 1"),
                        containsString("Discarded: 1"),
                        containsString("aria-label=\"1 done out of 2\""),
                        containsString("aria-label=\"1 pending out of 2\""),
                        containsString("href=\"/usuarios/" + anaId + "/estadisticas\">Statistics</a>"),
                        not(containsString("Pendientes")),
                        not(containsString("Descartadas")))));
    }

    @Test
    public void sinTareasEnIngles() throws Exception {
        // GIVEN Ana sin tareas
        // WHEN entra en sus estadísticas en inglés
        // THEN ve «No tasks»
        this.mockMvc.perform(get(url).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("No tasks"),
                        not(containsString("No hay tareas")))));
    }
}
