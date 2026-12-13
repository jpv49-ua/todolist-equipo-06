package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Las confirmaciones antes de borrar, expulsar o salir usan una ventana de la app (#modalConfirmar,
// interfaz.js) en lugar del confirm() del navegador: con su estilo y un botón rojo que dice qué hace.
// Los formularios la piden con data-confirmar (la pregunta) y data-confirmar-boton (el botón)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class ConfirmacionesWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void ningunaPlantillaUsaElConfirmDelNavegador() throws Exception {
        for (Resource plantilla : new PathMatchingResourcePatternResolver().getResources("classpath:templates/**/*.html")) {
            String contenido = new String(plantilla.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(contenido).as(plantilla.getFilename()).doesNotContain("confirm(");
        }
    }

    @Test
    public void lasAccionesPeligrosasPidenConfirmarConLaVentanaDeLaApp() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        Long ana = usuarioService.registrar(usuario).getId();
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String html = html("/equipos/" + equipo);
        assertThat(html).contains("data-confirmar=\"¿Estás seguro/a de que quieres eliminar el equipo?\"")
                .contains("data-confirmar-boton=\"Eliminar equipo\"")
                .contains("id=\"modalConfirmar\"");
        assertThat(html("/js/interfaz.js")).contains("data-confirmar").contains("modalConfirmar")
                .contains("window.confirmar");
    }
}
