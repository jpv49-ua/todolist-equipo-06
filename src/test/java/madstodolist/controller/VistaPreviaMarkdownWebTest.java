package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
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

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Vista previa del Markdown de las descripciones: las pestañas «Escribir / Vista previa» piden al
// servidor el HTML del texto, convertido con el mismo Markdown que la descripción guardada
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class VistaPreviaMarkdownWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @Autowired private EquipoService equipoService;
    @Autowired private HitoService hitoService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private String vistaPrevia(String texto) throws Exception {
        return mockMvc.perform(post("/markdown/vista-previa").param("texto", texto))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    public void convierteElMarkdownYEscapaElHtml() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(registra("ana@ua"));

        assertThat(vistaPrevia("Hola **mundo**\n\n- uno")).contains("<strong>mundo</strong>").contains("<li>uno</li>");
        assertThat(vistaPrevia("<script>alert(1)</script>")).doesNotContain("<script>").contains("&lt;script&gt;");
        assertThat(vistaPrevia("")).isEmpty();
    }

    @Test
    public void sinLoginNoEntra() throws Exception {
        mockMvc.perform(post("/markdown/vista-previa").param("texto", "**hola**"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void unTextoDemasiadoLargoDa400() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(registra("ana@ua"));

        mockMvc.perform(post("/markdown/vista-previa").param("texto", "a".repeat(10001)))
                .andExpect(status().isBadRequest());
    }

    @Test
    public void losCamposDeDescripcionTienenVistaPrevia() throws Exception {
        Long ana = registra("ana@ua");
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long hito = hitoService.nuevoHito(equipo, "Entrega", null, null).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        for (String url : new String[]{"/usuarios/" + ana + "/tareas/nueva", "/tareas/" + tarea + "/editar",
                "/tareas/" + tarea + "?editar=descripcion", "/equipos/" + equipo + "/tareas/nueva", "/equipos/" + equipo + "/hitos",
                "/equipos/" + equipo + "/hitos/" + hito + "/editar"}) {
            String html = mockMvc.perform(get(url)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
            assertThat(html).as(url).containsPattern("<textarea[^>]*data-vista-previa");
        }
    }
}
