package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.EquipoService;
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

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;

// Calendario personal y categorías en inglés (cookie «idioma» = en)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaCalendarioCategoriasWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long usuarioId;

    @BeforeEach
    public void usuarioLogeado() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("123");
        usuarioId = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
    }

    @Test
    public void elCalendarioSaleEnIngles() throws Exception {
        // WHEN, THEN
        // el calendario de diciembre de 2026 sale en inglés, con el mes y los días de la semana
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario").cookie(INGLES).param("mes", "2026-12"))
                .andExpect(content().string(allOf(
                        containsString("<title>Calendar</title>"),
                        containsString("<h1>My calendar</h1>"),
                        containsString("Tasks of Ana"),
                        containsString(">Today</a>"),
                        containsString("title=\"Previous month\""),
                        containsString("title=\"Next month\""),
                        containsString(">December 2026</h2>"),
                        containsString("<abbr title=\"Monday\">Mon</abbr>"),
                        containsString("<abbr title=\"Sunday\">Sun</abbr>"),
                        containsString("Only tasks with a start or end date are shown"))));
    }

    @Test
    public void elCalendarioSigueEnEspanyolSinCookie() throws Exception {
        // WHEN, THEN
        // sin la cookie, el mes sale en español como siempre
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario").param("mes", "2026-12"))
                .andExpect(content().string(allOf(
                        containsString(">Diciembre de 2026</h2>"),
                        containsString("<abbr title=\"Lunes\">Lun</abbr>"))));
    }

    @Test
    public void lasCategoriasSalenEnIngles() throws Exception {
        // WHEN, THEN
        // la página de categorías sale en inglés, con los colores traducidos
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Categories</title>"),
                        containsString("<h2>My categories</h2>"),
                        containsString("placeholder=\"New category\""),
                        containsString(">Category name</label>"),
                        containsString("title=\"Gray\""),
                        containsString("title=\"Turquoise\""),
                        containsString(">Create category</button>"),
                        containsString("No categories yet."),
                        containsString("← Back to my tasks"))));

        // y con una categoría, el botón de borrar y su confirmación también
        categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa", ColorCategoriaEnum.AZUL);
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/categorias").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("title=\"Delete category\""),
                        containsString("data-confirmar=\"Are you sure you want to delete the category? "
                                + "Its tasks will be left without a category.\""))));
    }

    @Test
    public void losAvisosDeLasCategoriasSalenEnIngles() throws Exception {
        // GIVEN
        // La categoría Casa
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        String url = "/usuarios/" + usuarioId + "/categorias";

        // WHEN, THEN
        // crear, repetir el nombre, dejarlo vacío y borrar avisan en inglés
        this.mockMvc.perform(post(url).cookie(INGLES).param("nombre", "Trabajo"))
                .andExpect(flash().attribute("mensaje", "Category created"));
        this.mockMvc.perform(post(url).cookie(INGLES).param("nombre", "Casa"))
                .andExpect(flash().attribute("error", "You already have a category called Casa"));
        this.mockMvc.perform(post(url).cookie(INGLES).param("nombre", " "))
                .andExpect(flash().attribute("error", "The category name cannot be empty"));
        this.mockMvc.perform(post("/categorias/" + casa + "/borrar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Category deleted"));
    }

    @Test
    public void lasCategoriasDeUnEquipoSalenEnIngles() throws Exception {
        // GIVEN
        // Un equipo de Ana con la categoría Diseño
        Long equipo = equipoService.crearEquipo("Proyecto", usuarioId).getId();
        categoriaService.nuevaCategoriaEquipo(equipo, "Diseño", null);

        // WHEN, THEN
        // su página de categorías y el error de nombre repetido salen en inglés
        this.mockMvc.perform(get("/equipos/" + equipo + "/categorias").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<h2>Categories of team Proyecto</h2>"),
                        containsString("← Back to the team"))));
        this.mockMvc.perform(post("/equipos/" + equipo + "/categorias").cookie(INGLES).param("nombre", "Diseño"))
                .andExpect(flash().attribute("error", "The team already has a category called Diseño"));
    }
}
