package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
import madstodolist.service.RolEquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Migas de pan en los formularios y en la página de una tarea: la ruta hasta la página, con cada
// paso enlazado y el último (la página actual) con aria-current="page"
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class MigasDePanWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @Autowired private HitoService hitoService;
    @Autowired private RolEquipoService rolEquipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long ana, equipo;

    private void escenario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        ana = usuarioService.registrar(usuario).getId();
        equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    // Las migas de la página: el bloque <nav aria-label="Migas de pan">…</nav>
    private String migas(String url) throws Exception {
        String html = HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        Matcher m = Pattern.compile("(?s)<nav[^>]*aria-label=\"Migas de pan\".*?</nav>").matcher(html);
        assertThat(m.find()).as("migas en " + url).isTrue();
        return m.group();
    }

    @Test
    public void tareasPersonales() throws Exception {
        escenario();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        String misTareas = "href=\"/usuarios/" + ana + "/tareas\">Mis tareas</a>";

        assertThat(migas("/usuarios/" + ana + "/tareas/nueva")).contains(misTareas)
                .containsPattern("aria-current=\"page\"[^>]*>Nueva tarea<");
        assertThat(migas("/tareas/" + tarea + "/editar")).contains(misTareas)
                .containsPattern("aria-current=\"page\"[^>]*>Editar tarea<");
        assertThat(migas("/tareas/" + tarea)).contains(misTareas)
                .containsPattern("aria-current=\"page\"[^>]*>Comprar pan<");
    }

    @Test
    public void tareasDeEquipo() throws Exception {
        escenario();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
        String equipos = "href=\"/equipos\">Equipos</a>";
        String elEquipo = "href=\"/equipos/" + equipo + "/estados\">Proyecto Web</a>";

        assertThat(migas("/equipos/" + equipo + "/tareas/nueva")).contains(equipos).contains(elEquipo)
                .containsPattern("aria-current=\"page\"[^>]*>Nueva tarea<");
        assertThat(migas("/equipos/" + equipo + "/tareas/" + tarea + "/editar")).contains(equipos).contains(elEquipo)
                .containsPattern("aria-current=\"page\"[^>]*>Editar tarea<");
    }

    @Test
    public void hitosYRoles() throws Exception {
        escenario();
        Long hito = hitoService.nuevoHito(equipo, "Beta", null, null).getId();
        Long rol = rolEquipoService.crearRol(equipo, "Backend").getId();

        assertThat(migas("/equipos/" + equipo + "/hitos/" + hito + "/editar"))
                .contains("href=\"/equipos/" + equipo + "/estados\">Proyecto Web</a>")
                .contains("href=\"/equipos/" + equipo + "/hitos\">Hitos</a>")
                .containsPattern("aria-current=\"page\"[^>]*>Editar hito<");
        String miembros = "href=\"/equipos/" + equipo + "\">Proyecto Web</a>";
        assertThat(migas("/equipos/" + equipo + "/roles/nuevo")).contains(miembros)
                .containsPattern("aria-current=\"page\"[^>]*>Nuevo rol<");
        assertThat(migas("/equipos/" + equipo + "/roles/" + rol + "/editar")).contains(miembros)
                .containsPattern("aria-current=\"page\"[^>]*>Editar rol<");
    }
}
