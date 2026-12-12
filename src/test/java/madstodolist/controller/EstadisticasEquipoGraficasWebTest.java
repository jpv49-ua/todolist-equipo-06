package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.service.CategoriaService;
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
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

// Gráficas con CSS de la pestaña Estadísticas del equipo: carga por miembro y prioridad,
// vencimientos, pendientes por categoría y antigüedad. Hoy es el miércoles 16/12/2026.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EstadisticasEquipoGraficasWebTest {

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
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private JdbcTemplate jdbc;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long carlosId;
    private Long anaId;
    private Long equipoId;
    private String url;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private Long tarea(Set<Long> responsables, EstadoTareaEnum estado, PrioridadTareaEnum prioridad) {
        Long id = tareaService.nuevaTareaEquipo(equipoId, responsables, "Tarea", carlosId).getId();
        tareaService.cambiaEstadoTarea(id, estado);
        tareaService.asignaPrioridad(id, prioridad);
        return id;
    }

    private Long conFin(Long id, LocalDate fin) {
        tareaService.asignaFechas(id, null, fin);
        return id;
    }

    private void creadaHaceDias(Long id, int dias) {
        jdbc.update("UPDATE tareas SET creada_en = ? WHERE id = ?", HOY.minusDays(dias).atTime(9, 0), id);
    }

    // El HTML de una sección (desde su encabezado hasta la siguiente sección)
    private static String seccion(String html, String id) {
        int inicio = html.indexOf("id=\"" + id + "\"");
        assertThat(inicio).as("sección " + id).isPositive();
        // Desde la etiqueta que tiene el id (su h2)
        inicio = html.lastIndexOf("<", inicio);
        int fin = html.indexOf("</section>", inicio);
        return html.substring(inicio, fin);
    }

    private String pagina(Cookie... cookies) throws Exception {
        var peticion = get(url);
        if (cookies.length > 0) {
            peticion = peticion.cookie(cookies);
        }
        return this.mockMvc.perform(peticion).andReturn().getResponse().getContentAsString();
    }

    // Equipo de Carlos (logeado) con Ana
    @BeforeEach
    public void equipoDeCarlosYAna() {
        carlosId = registra("carlos@ua", "Carlos Ruiz");
        anaId = registra("ana@ua", "Ana García");
        equipoId = equipoService.crearEquipo("Proyecto", carlosId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        url = "/equipos/" + equipoId + "/estadisticas";
        when(managerUserSession.usuarioLogeado()).thenReturn(carlosId);
    }

    //
    // Carga por miembro y prioridad
    //

    @Test
    public void laCargaTieneUnaBarraApiladaPorMiembroConElColorDeCadaPrioridad() throws Exception {
        // GIVEN Ana con 2 pendientes altas y 2 bajas (y una alta hecha), y una media sin asignar
        tarea(Set.of(anaId), EstadoTareaEnum.TODO, PrioridadTareaEnum.ALTA);
        tarea(Set.of(anaId), EstadoTareaEnum.IN_PROGRESS, PrioridadTareaEnum.ALTA);
        tarea(Set.of(anaId), EstadoTareaEnum.TODO, PrioridadTareaEnum.BAJA);
        tarea(Set.of(anaId), EstadoTareaEnum.TODO, PrioridadTareaEnum.BAJA);
        tarea(Set.of(anaId), EstadoTareaEnum.DONE, PrioridadTareaEnum.ALTA);
        tarea(Set.of(), EstadoTareaEnum.TODO, PrioridadTareaEnum.MEDIA);

        // WHEN Carlos entra en las estadísticas del equipo
        String carga = seccion(pagina(), "grafica-carga");

        // THEN la gráfica tiene su h2, su leyenda (sin «Sin prioridad», que no tiene ninguna)
        // y una barra por miembro (Carlos primero) y «Sin asignar», con los números a la vista
        assertThat(carga).contains("<h2 id=\"grafica-carga\"", ">Carga por miembro y prioridad</h2>");
        assertThat(carga).containsSubsequence("class=\"leyenda-estadisticas", "background-color: #c82333", "Alta",
                "background-color: #c35400", "Media", "background-color: #1e7e34", "Baja", "</ul>");
        assertThat(carga.substring(0, carga.indexOf("</ul>"))).doesNotContain("Sin prioridad");
        assertThat(carga).containsSubsequence(
                "Carlos Ruiz (tú)", "Sin pendientes",
                "Ana García",
                "role=\"progressbar\"", "aria-valuenow=\"2\"", "aria-valuemax=\"4\"",
                "aria-label=\"2 pendientes de prioridad Alta\"", "width: 50.0%",
                "progress-bar text-white", "background-color: #c82333",
                "role=\"progressbar\"", "aria-valuenow=\"2\"", "aria-label=\"2 pendientes de prioridad Baja\"",
                "width: 50.0%", "progress-bar text-white", "background-color: #1e7e34",
                "Alta: 2", "Baja: 2", "Total: 4",
                "Sin asignar",
                "aria-label=\"1 pendiente de prioridad Media\"", "width: 25.0%", "background-color: #c35400",
                "Media: 1", "Total: 1");
        assertThat(carga).doesNotContain("aria-label=\"0 pendientes");
    }

    @Test
    public void elSegmentoSinPrioridadYSuLeyendaSoloSalenSiHayAlguna() throws Exception {
        // GIVEN Ana con una pendiente sin prioridad
        tarea(Set.of(anaId), EstadoTareaEnum.TODO, null);

        // WHEN Carlos entra en las estadísticas
        String carga = seccion(pagina(), "grafica-carga");

        // THEN la leyenda y la barra de Ana tienen «Sin prioridad»
        assertThat(carga.substring(0, carga.indexOf("</ul>"))).contains("text-bg-secondary", "Sin prioridad");
        assertThat(carga).containsSubsequence("Ana García", "aria-label=\"1 pendiente sin prioridad\"",
                "text-bg-secondary", "Sin prioridad: 1", "Total: 1");
    }

    @Test
    public void sinPendientesLaCargaMuestraUnMensaje() throws Exception {
        // GIVEN un equipo con solo una tarea hecha
        tarea(Set.of(anaId), EstadoTareaEnum.DONE, PrioridadTareaEnum.ALTA);

        // WHEN Carlos entra en las estadísticas
        String carga = seccion(pagina(), "grafica-carga");

        // THEN en lugar de las barras sale un mensaje
        assertThat(carga).contains("No hay tareas pendientes").doesNotContain("role=\"progressbar\"");
    }

    //
    // Vencimientos
    //

    @Test
    public void losVencimientosMuestranLasVencidasLasSemanasMasAdelanteYSinFecha() throws Exception {
        // GIVEN 1 vencida, 2 esta semana, 1 la siguiente, 1 más adelante y 1 sin fecha
        conFin(tarea(Set.of(anaId), EstadoTareaEnum.TODO, null), HOY.minusDays(1));
        conFin(tarea(Set.of(anaId), EstadoTareaEnum.TODO, null), HOY);
        conFin(tarea(Set.of(anaId), EstadoTareaEnum.TODO, null), LocalDate.of(2026, 12, 20));
        conFin(tarea(Set.of(), EstadoTareaEnum.TODO, null), LocalDate.of(2026, 12, 21));
        conFin(tarea(Set.of(), EstadoTareaEnum.TODO, null), LocalDate.of(2027, 3, 1));
        tarea(Set.of(), EstadoTareaEnum.TODO, null);

        // WHEN Carlos entra en las estadísticas
        String vencimientos = seccion(pagina(), "grafica-vencimientos");

        // THEN se ve el número de vencidas, una barra por semana y las de más adelante y sin fecha
        assertThat(vencimientos).contains(">Vencimientos</h2>");
        assertThat(vencimientos).containsSubsequence("Vencidas", "class=\"numero-destacado", ">1<");
        assertThat(vencimientos).containsSubsequence(
                "Semana del 14/12", "role=\"progressbar\"", "aria-valuenow=\"2\"", "aria-valuemax=\"2\"",
                "aria-label=\"2 tareas acaban la semana del 14/12\"", "width: 100.0%", ">2<",
                "Semana del 21/12", "aria-label=\"1 tarea acaba la semana del 21/12\"", "width: 50.0%",
                "Semana del 28/12", "aria-label=\"0 tareas acaban la semana del 28/12\"",
                "Semana del 01/02");
        assertThat(vencimientos).contains("Más adelante: 1", "Sin fecha de fin: 1");
    }

    @Test
    public void sinPendientesLosVencimientosMuestranUnMensaje() throws Exception {
        // GIVEN un equipo sin tareas
        // WHEN Carlos entra en las estadísticas
        String vencimientos = seccion(pagina(), "grafica-vencimientos");

        // THEN sale un mensaje en lugar de la gráfica
        assertThat(vencimientos).contains("No hay tareas pendientes").doesNotContain("Semana del");
    }

    //
    // Pendientes por categoría
    //

    @Test
    public void lasCategoriasTienenUnaBarraConSuColorSinCategoriaYUnaNota() throws Exception {
        // GIVEN Backend (azul) con 2 pendientes, una de ellas también de Frontend (rojo),
        // y una pendiente sin categoría
        Long backend = categoriaService.nuevaCategoriaEquipo(equipoId, "Backend", ColorCategoriaEnum.AZUL).getId();
        Long frontend = categoriaService.nuevaCategoriaEquipo(equipoId, "Frontend", ColorCategoriaEnum.ROJO).getId();
        tareaService.asignaCategorias(tarea(Set.of(anaId), EstadoTareaEnum.TODO, null), List.of(backend));
        tareaService.asignaCategorias(tarea(Set.of(anaId), EstadoTareaEnum.TODO, null), List.of(backend, frontend));
        tarea(Set.of(), EstadoTareaEnum.TODO, null);

        // WHEN Carlos entra en las estadísticas
        String categorias = seccion(pagina(), "grafica-categorias");

        // THEN hay una barra por categoría, con su color, y «Sin categoría» al final, más la nota
        assertThat(categorias).contains(">Pendientes por categoría</h2>");
        assertThat(categorias).containsSubsequence(
                "Backend", "role=\"progressbar\"", "aria-valuenow=\"2\"", "aria-label=\"Backend: 2 pendientes\"",
                "width: 100.0%; background-color: " + ColorCategoriaEnum.AZUL.getHex(), ">2<",
                "Frontend", "aria-label=\"Frontend: 1 pendiente\"",
                "width: 50.0%; background-color: " + ColorCategoriaEnum.ROJO.getHex(), ">1<",
                "Sin categoría", "aria-label=\"Sin categoría: 1 pendiente\"", "bg-secondary", ">1<",
                "Una tarea con varias categorías cuenta en cada una");
    }

    @Test
    public void sinPendientesLasCategoriasMuestranUnMensaje() throws Exception {
        // GIVEN un equipo con solo una tarea hecha
        tarea(Set.of(anaId), EstadoTareaEnum.DONE, null);

        // WHEN / THEN la gráfica de categorías muestra un mensaje
        String categorias = seccion(pagina(), "grafica-categorias");
        assertThat(categorias).contains("No hay tareas pendientes").doesNotContain("role=\"progressbar\"");
    }

    //
    // Antigüedad de las pendientes
    //

    @Test
    public void laAntiguedadTieneUnaBarraPorGrupoYLaNotaDeFechasAproximadas() throws Exception {
        // GIVEN pendientes creadas hace 2, 10 y 20 días, y hace 45
        creadaHaceDias(tarea(Set.of(anaId), EstadoTareaEnum.TODO, null), 2);
        creadaHaceDias(tarea(Set.of(anaId), EstadoTareaEnum.TODO, null), 10);
        creadaHaceDias(tarea(Set.of(anaId), EstadoTareaEnum.TODO, null), 20);
        creadaHaceDias(tarea(Set.of(), EstadoTareaEnum.TODO, null), 45);

        // WHEN Carlos entra en las estadísticas
        String antiguedad = seccion(pagina(), "grafica-antiguedad");

        // THEN hay una barra por grupo con su número, y la nota
        assertThat(antiguedad).contains(">Antigüedad de las pendientes</h2>");
        assertThat(antiguedad).containsSubsequence(
                "Menos de 1 semana", "aria-label=\"Menos de 1 semana: 1 pendiente\"", "width: 50.0%", ">1<",
                "De 1 a 4 semanas", "aria-valuenow=\"2\"", "aria-label=\"De 1 a 4 semanas: 2 pendientes\"",
                "width: 100.0%", ">2<",
                "Más de 1 mes", "aria-label=\"Más de 1 mes: 1 pendiente\"", ">1<",
                "En las tareas creadas antes de la versión 1.4.0, la fecha de creación es aproximada.");
    }

    @Test
    public void sinPendientesLaAntiguedadMuestraUnMensaje() throws Exception {
        // GIVEN un equipo sin tareas
        // WHEN / THEN la gráfica de antigüedad muestra un mensaje
        String antiguedad = seccion(pagina(), "grafica-antiguedad");
        assertThat(antiguedad).contains("No hay tareas pendientes").doesNotContain("role=\"progressbar\"");
    }

    @Test
    public void lasGraficasVanDebajoDeLoQueYaHabia() throws Exception {
        // GIVEN / WHEN Carlos entra en las estadísticas
        // THEN las nuevas gráficas van después de la nota de las tareas compartidas, en este orden
        assertThat(pagina()).containsSubsequence("Una tarea con varios responsables",
                "id=\"grafica-carga\"", "id=\"grafica-vencimientos\"", "id=\"grafica-categorias\"",
                "id=\"grafica-antiguedad\"");
    }

    //
    // Inglés
    //

    @Test
    public void lasGraficasEnIngles() throws Exception {
        // GIVEN una pendiente alta de Ana, de Backend, que acaba hoy y creada hace 2 días,
        // y otra sin prioridad, sin categoría y sin fecha
        Long backend = categoriaService.nuevaCategoriaEquipo(equipoId, "Backend", ColorCategoriaEnum.AZUL).getId();
        Long id = conFin(tarea(Set.of(anaId), EstadoTareaEnum.TODO, PrioridadTareaEnum.ALTA), HOY);
        tareaService.asignaCategorias(id, List.of(backend));
        creadaHaceDias(id, 2);
        creadaHaceDias(tarea(Set.of(), EstadoTareaEnum.TODO, null), 2);

        // WHEN Carlos entra en las estadísticas con la cookie idioma=en
        String html = pagina(INGLES);

        // THEN las gráficas, sus etiquetas accesibles, sus mensajes y sus notas salen en inglés
        assertThat(seccion(html, "grafica-carga")).contains(">Workload by member and priority</h2>",
                "aria-label=\"1 pending with High priority\"", "High: 1", "Total: 1",
                "aria-label=\"1 pending with no priority\"", "No priority: 1", "No pending tasks");
        assertThat(seccion(html, "grafica-vencimientos")).contains(">Due dates</h2>", "Overdue",
                "Week of 14/12", "aria-label=\"1 task is due the week of 14/12\"", "Later: 0", "No due date: 1");
        assertThat(seccion(html, "grafica-categorias")).contains(">Pending by category</h2>",
                "aria-label=\"Backend: 1 pending\"", "No category", "A task with several categories counts in each");
        assertThat(seccion(html, "grafica-antiguedad")).contains(">Age of pending tasks</h2>",
                "Less than 1 week", "aria-label=\"Less than 1 week: 2 pending\"", "1 to 4 weeks", "More than 1 month",
                "For tasks created before version 1.4.0, the creation date is approximate.");
        assertThat(html).doesNotContain("Vencimientos", "Sin categoría", "Antigüedad");
    }
}
