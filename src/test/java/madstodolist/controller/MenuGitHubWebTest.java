package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.github.TokensGitHub;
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

// Con la cuenta vinculada a GitHub (la sincronización de Cuenta), el panel izquierdo lo dice con el
// logo de GitHub y la cuenta; en el móvil, donde el panel es la barra de arriba, va en el menú de
// usuario. Las dos cosas llevan a Cuenta, donde se puede desvincular.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class MenuGitHubWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @MockBean private ManagerUserSession managerUserSession;
    @MockBean private TokensGitHub tokensGitHub;

    private Long registra(String githubLogin) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        usuario.setGithubLogin(githubLogin);
        Long id = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(id);
        return id;
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void conLaCuentaVinculadaElPanelLoDice() throws Exception {
        Long ana = registra("anagarcia");
        when(tokensGitHub.estaVinculado(ana)).thenReturn(true);

        String html = html("/usuarios/" + ana + "/tareas");
        // En el panel (escritorio)
        assertThat(html).containsPattern("<a class=\"menu-github[^\"]*\" href=\"/cuenta\"")
                .contains("Conectado con GitHub")
                .contains("@anagarcia")
                .contains("class=\"icono-github\"");
        // Y en el menú de usuario (móvil)
        assertThat(html).containsPattern("<a class=\"dropdown-item menu-github-movil[^\"]*\" href=\"/cuenta\"");
    }

    @Test
    public void sinVincularNoSale() throws Exception {
        Long ana = registra("anagarcia");
        when(tokensGitHub.estaVinculado(ana)).thenReturn(false);

        assertThat(html("/usuarios/" + ana + "/tareas")).doesNotContain("menu-github").doesNotContain("Conectado con GitHub");
    }
}
