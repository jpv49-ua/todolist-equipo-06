package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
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
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Los campos de título y nombre no dejan escribir más de 255 caracteres (maxlength) y la descripción
// lleva un contador (data-contador, interfaz.js). Si aun así llega uno más largo, el formulario
// vuelve con el error y sin crear nada
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class LimitesLongitudWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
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

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void losFormulariosLimitanLosCampos() throws Exception {
        escenario();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        Long deEquipo = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
        for (String url : new String[]{"/usuarios/" + ana + "/tareas/nueva", "/tareas/" + tarea + "/editar",
                "/equipos/" + equipo + "/tareas/nueva", "/equipos/" + equipo + "/tareas/" + deEquipo + "/editar"}) {
            assertThat(html(url)).as(url).containsPattern("name=\"titulo\"[^>]*maxlength=\"255\"|maxlength=\"255\"[^>]*name=\"titulo\"")
                    .containsPattern("<textarea[^>]*maxlength=\"10000\"[^>]*data-contador|<textarea[^>]*data-contador[^>]*maxlength=\"10000\"");
        }
        assertThat(html("/equipos/nuevo")).contains("maxlength=\"255\"");
        assertThat(html("/equipos/" + equipo + "/editar")).contains("maxlength=\"255\"");
        assertThat(html("/equipos/" + equipo + "/hitos")).contains("maxlength=\"255\"").contains("maxlength=\"10000\"");
        assertThat(html("/equipos/" + equipo + "/categorias")).contains("maxlength=\"255\"");
        assertThat(html("/usuarios/" + ana + "/categorias")).contains("maxlength=\"255\"");
        assertThat(html("/tareas/" + tarea + "?editar=descripcion")).contains("maxlength=\"10000\"").contains("data-contador");
        assertThat(html("/js/interfaz.js")).contains("data-contador");
    }

    @Test
    public void unTituloDemasiadoLargoVuelveAlFormularioSinCrearLaTarea() throws Exception {
        escenario();
        String largo = "x".repeat(300);
        String respuesta = HtmlUtils.htmlUnescape(mockMvc.perform(post("/usuarios/" + ana + "/tareas/nueva")
                        .param("titulo", largo).param("descripcion", "Algo"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(respuesta).contains("no puede tener más de 255 caracteres");
        assertThat(tareaService.allTareasUsuario(ana)).isEmpty();

        mockMvc.perform(post("/equipos/" + equipo + "/tareas/nueva").param("titulo", largo))
                .andExpect(status().isOk());
        assertThat(tareaService.allTareasEquipo(equipo)).isEmpty();
    }
}
