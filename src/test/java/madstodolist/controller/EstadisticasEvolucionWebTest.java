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
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import javax.servlet.http.Cookie;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Gráfica de la evolución semanal (Chart.js) en las estadísticas personales y del equipo.
// Hoy es el miércoles 16/12/2026: las 8 semanas van del lunes 26/10 al domingo 20/12.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EstadisticasEvolucionWebTest {

    static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    static final LocalDate HOY = LocalDate.of(2026, 12, 16);
    private static final Cookie INGLES = new Cookie("idioma", "en");

    @TestConfiguration
    static class RelojFijo {
        @Bean
        @Primary
        Clock relojFijo() {
            return Clock.fixed(HOY.atTime(10, 0).atZone(ZONA).toInstant(), ZONA);
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long anaId;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Fija a mano cuándo se creó y cuándo se completó (null: no completada) la tarea
    private Long fechas(Long id, int creadaHaceDias, Integer completadaHaceDias) {
        jdbc.update("UPDATE tareas SET creada_en = ?, completada_en = ? WHERE id = ?",
                HOY.minusDays(creadaHaceDias).atTime(9, 0),
                completadaHaceDias == null ? null : HOY.minusDays(completadaHaceDias).atTime(9, 0), id);
        return id;
    }

    private Long personal(EstadoTareaEnum estado) {
        Long id = tareaService.nuevaTareaUsuario(anaId, "Tarea").getId();
        tareaService.cambiaEstadoTarea(id, estado);
        return id;
    }

    // El HTML de una sección, desde su h2 hasta el final de la sección
    private static String seccion(String html, String id) {
        int inicio = html.indexOf("id=\"" + id + "\"");
        assertThat(inicio).as("sección " + id).isPositive();
        inicio = html.lastIndexOf("<", inicio);
        return html.substring(inicio, html.indexOf("</section>", inicio));
    }

    private String pagina(String url, Cookie... cookies) throws Exception {
        var peticion = get(url);
        if (cookies.length > 0) {
            peticion = peticion.cookie(cookies);
        }
        return this.mockMvc.perform(peticion).andReturn().getResponse().getContentAsString();
    }

    private String personales(Cookie... cookies) throws Exception {
        return pagina("/usuarios/" + anaId + "/estadisticas", cookies);
    }

    @BeforeEach
    public void anaLogeada() {
        anaId = registra("ana@ua", "Ana García");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
    }

    @Test
    public void laEvolucionPersonalVaLaUltimaConSuResumenYSuGrafica() throws Exception {
        // GIVEN Ana con una tarea creada hace 2 días y otra creada hace 20 y hecha ayer
        fechas(personal(EstadoTareaEnum.TODO), 2, null);
        fechas(personal(EstadoTareaEnum.DONE), 20, 1);

        // WHEN entra en sus estadísticas
        String html = personales();
        String evolucion = seccion(html, "grafica-evolucion");

        // THEN la evolución va tras la antigüedad, con un resumen visible y un canvas accesible con los datos en JSON
        assertThat(html).containsSubsequence("<h2 id=\"grafica-antiguedad\"", "<h2 id=\"grafica-evolucion\"");
        assertThat(evolucion).contains(">Evolución semanal</h2>",
                "Del 26/10 al 20/12: 2 creadas y 1 hecha.",
                "<canvas id=\"lienzo-evolucion\"", "role=\"img\"",
                "aria-label=\"Gráfica de líneas de las tareas creadas y hechas por semana. "
                        + "Del 26/10 al 20/12: 2 creadas y 1 hecha. Los datos están en «Ver datos».\"",
                "data-evolucion=\"{&quot;semanas&quot;:[&quot;26/10&quot;,&quot;02/11&quot;,&quot;09/11&quot;,"
                        + "&quot;16/11&quot;,&quot;23/11&quot;,&quot;30/11&quot;,&quot;07/12&quot;,&quot;14/12&quot;],"
                        + "&quot;creadas&quot;:[0,0,0,0,1,0,0,1],&quot;hechas&quot;:[0,0,0,0,0,0,0,1]}\"",
                "data-texto-creadas=\"Creadas\"", "data-texto-hechas=\"Hechas\"",
                "data-texto-eje=\"Semana (desde el lunes)\"");
        // Sin JS el hueco de la gráfica no se ve: estadisticas.js lo muestra al pintarla
        assertThat(evolucion).containsPattern("class=\"lienzo-evolucion\"\\s+hidden");
    }

    @Test
    public void laTablaVerDatosTieneLasOchoSemanasYLaNota() throws Exception {
        // GIVEN Ana con una tarea creada hace 20 días y hecha ayer
        fechas(personal(EstadoTareaEnum.DONE), 20, 1);

        // WHEN entra en sus estadísticas
        String evolucion = seccion(personales(), "grafica-evolucion");

        // THEN dentro de «Ver datos» hay una tabla con semana, creadas y hechas, y después la nota
        assertThat(evolucion).containsSubsequence("<details", "<summary", "Ver datos", "</summary>",
                "<table", "<th scope=\"col\"", ">Semana</th>", "<th scope=\"col\"", ">Creadas</th>",
                "<th scope=\"col\"", ">Hechas</th>",
                "Semana del 26/10", "Semana del 23/11", ">1<", ">0<", "Semana del 14/12", ">0<", ">1<",
                "</details>",
                "En las tareas hechas antes de la versión 1.4.0, la fecha de completado es aproximada.");
        assertThat(evolucion.split("<tr", -1)).hasSize(1 + 1 + 8);
    }

    @Test
    public void laEvolucionDelEquipoCuentaSoloLasTareasDelEquipo() throws Exception {
        // GIVEN un equipo de Ana con una tarea creada hace 3 días, y una personal de Ana creada hace 2
        Long equipo = equipoService.crearEquipo("Proyecto", anaId).getId();
        fechas(tareaService.nuevaTareaEquipo(equipo, Set.of(anaId), "De equipo", anaId).getId(), 3, null);
        fechas(personal(EstadoTareaEnum.TODO), 2, null);

        // WHEN Ana entra en las estadísticas del equipo
        String html = pagina("/equipos/" + equipo + "/estadisticas");
        String evolucion = seccion(html, "grafica-evolucion");

        // THEN la evolución va la última y solo cuenta la tarea del equipo, en la semana del 07/12
        assertThat(html).containsSubsequence("<h2 id=\"grafica-antiguedad\"", "<h2 id=\"grafica-evolucion\"");
        assertThat(evolucion).contains("Del 26/10 al 20/12: 1 creada y 0 hechas.",
                "&quot;creadas&quot;:[0,0,0,0,0,0,1,0],&quot;hechas&quot;:[0,0,0,0,0,0,0,0]");
    }

    @Test
    public void sinTareasEnLasOchoSemanasMuestraUnMensaje() throws Exception {
        // GIVEN Ana con una tarea creada hace 60 días y hecha hace 59, antes de las 8 semanas
        fechas(personal(EstadoTareaEnum.DONE), 60, 59);

        // WHEN entra en sus estadísticas
        String evolucion = seccion(personales(), "grafica-evolucion");

        // THEN ve un mensaje en lugar de la gráfica y de la tabla
        assertThat(evolucion).contains("No hay tareas creadas ni hechas en las últimas 8 semanas")
                .doesNotContain("<canvas", "<details", "data-evolucion");
    }

    @Test
    public void lasEstadisticasCarganChartJsLocalYNingunScriptExterno() throws Exception {
        // GIVEN Ana con un equipo
        Long equipo = equipoService.crearEquipo("Proyecto", anaId).getId();

        // WHEN entra en sus estadísticas, en las del equipo y en su listado de tareas
        String personales = personales();
        String delEquipo = pagina("/equipos/" + equipo + "/estadisticas");
        String listado = pagina("/usuarios/" + anaId + "/tareas");

        // THEN las estadísticas cargan Chart.js desde la app y después estadisticas.js, sin scripts de fuera;
        // las demás páginas no lo cargan. (Las URL llevan el hash del contenido: /js/tema-516b….js)
        for (String html : new String[]{personales, delEquipo}) {
            assertThat(html).containsSubsequence("src=\"/js/bootstrap.bundle.min", "src=\"/js/tema",
                    "src=\"/js/vendor/chart.umd.min", "src=\"/js/estadisticas");
            assertThat(html).doesNotContainPattern("<script[^>]+src=\"(https?:)?//");
        }
        assertThat(listado).doesNotContain("/js/vendor/chart.umd.min", "/js/estadisticas");
    }

    @Test
    public void chartJsYSuLicenciaSeSirvenDesdeLaApp() throws Exception {
        // WHEN se piden Chart.js, su licencia y el script de las estadísticas
        // THEN se sirven desde la propia app
        this.mockMvc.perform(get("/js/vendor/chart.umd.min.js")).andExpect(status().isOk());
        String chart = this.mockMvc.perform(get("/js/vendor/chart.umd.min.js")).andReturn().getResponse().getContentAsString();
        assertThat(chart).startsWith("/*!\n * Chart.js v4.");
        String licencia = this.mockMvc.perform(get("/js/vendor/chart.js.LICENSE.md"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(licencia).contains("The MIT License", "Chart.js Contributors");
        this.mockMvc.perform(get("/js/estadisticas.js")).andExpect(status().isOk());
    }

    @Test
    public void elCambioDeTemaAvisaALaGraficaParaRepintarla() throws Exception {
        // WHEN se piden tema.js y estadisticas.js
        String tema = this.mockMvc.perform(get("/js/tema.js")).andReturn().getResponse().getContentAsString();
        String estadisticas = this.mockMvc.perform(get("/js/estadisticas.js")).andReturn().getResponse().getContentAsString();

        // THEN tema.js lanza el evento tema:cambiado y estadisticas.js lo escucha y lee los colores de Bootstrap
        assertThat(tema).contains("new CustomEvent('tema:cambiado'");
        assertThat(estadisticas).contains("addEventListener('tema:cambiado'", "getComputedStyle", "--bs-");
    }

    @Test
    public void laEvolucionEnIngles() throws Exception {
        // GIVEN Ana con una tarea creada hace 2 días
        fechas(personal(EstadoTareaEnum.TODO), 2, null);

        // WHEN entra en sus estadísticas con la cookie idioma=en
        String evolucion = seccion(personales(INGLES), "grafica-evolucion");

        // THEN la gráfica, su tabla y su nota salen en inglés
        assertThat(evolucion).contains(">Weekly progress</h2>", "From 26/10 to 20/12: 1 created and 0 done.",
                "aria-label=\"Line chart of tasks created and done per week. From 26/10 to 20/12: 1 created and 0 done. "
                        + "The data is under “View data”.\"",
                "data-texto-creadas=\"Created\"", "data-texto-hechas=\"Done\"", "data-texto-eje=\"Week (from Monday)\"",
                "View data", ">Week</th>", "Week of 14/12",
                "For tasks done before version 1.4.0, the completion date is approximate.");
        assertThat(evolucion).doesNotContain("Semana", "Creadas", "Hechas");
    }

    @Test
    public void sinDatosEnIngles() throws Exception {
        // GIVEN Ana sin tareas
        // WHEN entra en sus estadísticas con la cookie idioma=en
        String evolucion = seccion(personales(INGLES), "grafica-evolucion");

        // THEN el mensaje sale en inglés
        assertThat(evolucion).contains("No tasks created or done in the last 8 weeks");
    }
}
