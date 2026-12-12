package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.EstadoTareaEnum;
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

// Gráficas con CSS de las estadísticas personales: vencimientos, pendientes por categoría y
// antigüedad (sin carga por miembro). Hoy es el miércoles 16/12/2026.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EstadisticasUsuarioGraficasWebTest {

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
    private CategoriaService categoriaService;

    @Autowired
    private JdbcTemplate jdbc;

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

    private Long tarea(EstadoTareaEnum estado) {
        Long id = tareaService.nuevaTareaUsuario(anaId, "Tarea").getId();
        tareaService.cambiaEstadoTarea(id, estado);
        return id;
    }

    private Long conFin(Long id, LocalDate fin) {
        tareaService.asignaFechas(id, null, fin);
        return id;
    }

    private Long creadaHaceDias(Long id, int dias) {
        jdbc.update("UPDATE tareas SET creada_en = ? WHERE id = ?", HOY.minusDays(dias).atTime(9, 0), id);
        return id;
    }

    // El HTML de una sección, desde su h2 hasta el final de la sección
    private static String seccion(String html, String id) {
        int inicio = html.indexOf("id=\"" + id + "\"");
        assertThat(inicio).as("sección " + id).isPositive();
        inicio = html.lastIndexOf("<", inicio);
        return html.substring(inicio, html.indexOf("</section>", inicio));
    }

    private String pagina(Cookie... cookies) throws Exception {
        var peticion = get(url);
        if (cookies.length > 0) {
            peticion = peticion.cookie(cookies);
        }
        return this.mockMvc.perform(peticion).andReturn().getResponse().getContentAsString();
    }

    @BeforeEach
    public void anaLogeada() {
        anaId = registra("ana@ua", "Ana García");
        url = "/usuarios/" + anaId + "/estadisticas";
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
    }

    @Test
    public void laPaginaPersonalTieneVencimientosCategoriasYAntiguedadPeroNoCarga() throws Exception {
        // GIVEN Ana con una tarea
        tarea(EstadoTareaEnum.TODO);

        // WHEN entra en sus estadísticas
        String html = pagina();

        // THEN las gráficas van después de su barra, en este orden, y no hay carga por miembro
        assertThat(html).containsSubsequence("id=\"titulo-mis-tareas\"", "role=\"progressbar\"",
                "<h2 id=\"grafica-vencimientos\"", "<h2 id=\"grafica-categorias\"", "<h2 id=\"grafica-antiguedad\"");
        assertThat(html).doesNotContain("grafica-carga");
    }

    @Test
    public void losVencimientosPersonales() throws Exception {
        // GIVEN Ana con 2 personales vencidas, 1 que acaba esta semana, 1 más adelante y 1 sin fecha,
        // y una de equipo vencida, que no cuenta
        conFin(tarea(EstadoTareaEnum.TODO), HOY.minusDays(3));
        conFin(tarea(EstadoTareaEnum.IN_PROGRESS), HOY.minusDays(1));
        conFin(tarea(EstadoTareaEnum.TODO), LocalDate.of(2026, 12, 18));
        conFin(tarea(EstadoTareaEnum.TODO), LocalDate.of(2027, 6, 1));
        tarea(EstadoTareaEnum.TODO);
        Long equipo = equipoService.crearEquipo("Proyecto", anaId).getId();
        conFin(tareaService.nuevaTareaEquipo(equipo, Set.of(anaId), "De equipo", anaId).getId(), HOY.minusDays(3));

        // WHEN entra en sus estadísticas
        String vencimientos = seccion(pagina(), "grafica-vencimientos");

        // THEN ve 2 vencidas, la barra de la semana actual y las de más adelante y sin fecha
        assertThat(vencimientos).containsSubsequence("Vencidas", "class=\"numero-destacado", ">2<",
                "Semana del 14/12", "aria-valuenow=\"1\"", "aria-label=\"1 tarea acaba la semana del 14/12\"",
                "width: 100.0%", "Semana del 21/12", "aria-label=\"0 tareas acaban la semana del 21/12\"");
        assertThat(vencimientos).contains("Más adelante: 1", "Sin fecha de fin: 1");
    }

    @Test
    public void lasCategoriasPersonalesConSuColorYLaNota() throws Exception {
        // GIVEN Ana con Casa (verde) en 2 pendientes, una también de Compras (morado), y una sin categoría
        Long casa = categoriaService.nuevaCategoriaUsuario(anaId, "Casa", ColorCategoriaEnum.VERDE).getId();
        Long compras = categoriaService.nuevaCategoriaUsuario(anaId, "Compras", ColorCategoriaEnum.MORADO).getId();
        tareaService.asignaCategorias(tarea(EstadoTareaEnum.TODO), List.of(casa));
        tareaService.asignaCategorias(tarea(EstadoTareaEnum.TODO), List.of(casa, compras));
        tarea(EstadoTareaEnum.TODO);

        // WHEN entra en sus estadísticas
        String categorias = seccion(pagina(), "grafica-categorias");

        // THEN hay una barra por categoría con su color, «Sin categoría» y la nota
        assertThat(categorias).containsSubsequence(
                "Casa", "aria-label=\"Casa: 2 pendientes\"",
                "width: 100.0%; background-color: " + ColorCategoriaEnum.VERDE.getHex(), ">2<",
                "Compras", "aria-label=\"Compras: 1 pendiente\"",
                "width: 50.0%; background-color: " + ColorCategoriaEnum.MORADO.getHex(), ">1<",
                "Sin categoría", "aria-label=\"Sin categoría: 1 pendiente\"", "bg-secondary",
                "Una tarea con varias categorías cuenta en cada una");
    }

    @Test
    public void laAntiguedadPersonalConLaNota() throws Exception {
        // GIVEN Ana con pendientes creadas hace 1, 7 y 31 días (y una hecha hace 40, que no cuenta)
        creadaHaceDias(tarea(EstadoTareaEnum.TODO), 1);
        creadaHaceDias(tarea(EstadoTareaEnum.TODO), 7);
        creadaHaceDias(tarea(EstadoTareaEnum.TODO), 31);
        creadaHaceDias(tarea(EstadoTareaEnum.DONE), 40);

        // WHEN entra en sus estadísticas
        String antiguedad = seccion(pagina(), "grafica-antiguedad");

        // THEN una barra por grupo, con su número, y la nota de las fechas aproximadas
        assertThat(antiguedad).containsSubsequence(
                "Menos de 1 semana", "aria-label=\"Menos de 1 semana: 1 pendiente\"", ">1<",
                "De 1 a 4 semanas", "aria-label=\"De 1 a 4 semanas: 1 pendiente\"", ">1<",
                "Más de 1 mes", "aria-label=\"Más de 1 mes: 1 pendiente\"", ">1<",
                "En las tareas creadas antes de la versión 1.4.0, la fecha de creación es aproximada.");
    }

    @Test
    public void sinPendientesLasTresGraficasMuestranUnMensaje() throws Exception {
        // GIVEN Ana con solo una tarea hecha
        tarea(EstadoTareaEnum.DONE);

        // WHEN entra en sus estadísticas
        String html = pagina();

        // THEN cada gráfica muestra «No hay tareas pendientes» en lugar de sus barras
        for (String id : new String[]{"grafica-vencimientos", "grafica-categorias", "grafica-antiguedad"}) {
            assertThat(seccion(html, id)).as(id).contains("No hay tareas pendientes")
                    .doesNotContain("role=\"progressbar\"");
        }
    }

    @Test
    public void lasGraficasPersonalesEnIngles() throws Exception {
        // GIVEN Ana con una pendiente de Casa que acaba hoy, creada hace 2 días
        Long casa = categoriaService.nuevaCategoriaUsuario(anaId, "Casa", ColorCategoriaEnum.VERDE).getId();
        Long id = creadaHaceDias(conFin(tarea(EstadoTareaEnum.TODO), HOY), 2);
        tareaService.asignaCategorias(id, List.of(casa));

        // WHEN entra en sus estadísticas con la cookie idioma=en
        String html = pagina(INGLES);

        // THEN las gráficas salen en inglés
        assertThat(seccion(html, "grafica-vencimientos")).contains(">Due dates</h2>", "Overdue",
                "Week of 14/12", "aria-label=\"1 task is due the week of 14/12\"", "Later: 0", "No due date: 0");
        assertThat(seccion(html, "grafica-categorias")).contains(">Pending by category</h2>",
                "aria-label=\"Casa: 1 pending\"", "A task with several categories counts in each");
        assertThat(seccion(html, "grafica-antiguedad")).contains(">Age of pending tasks</h2>",
                "aria-label=\"Less than 1 week: 1 pending\"", "For tasks created before version 1.4.0");
        assertThat(html).doesNotContain("Vencimientos", "Antigüedad", "Sin categoría");
    }
}
