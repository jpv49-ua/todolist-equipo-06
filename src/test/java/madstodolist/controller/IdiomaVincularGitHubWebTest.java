package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.github.TokenGitHub;
import madstodolist.github.TokensGitHub;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.UriComponentsBuilder;

import javax.servlet.http.Cookie;
import java.time.LocalDateTime;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

// Vincular GitHub desde la cuenta, en inglés (cookie «idioma» = en). Misma configuración que
// VincularGitHubWebTest, para compartir su contexto.
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaVincularGitHubWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TokensGitHub tokensGitHub;

    @MockBean
    private GitHubOAuth gitHubOAuth;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long ana;

    @BeforeEach
    void preparar() {
        when(gitHubOAuth.isConfigurado()).thenReturn(true);
        when(gitHubOAuth.getId()).thenReturn("github");
        when(gitHubOAuth.getNombre()).thenReturn("GitHub");
        when(gitHubOAuth.urlVinculacion(anyString(), anyString())).thenAnswer(i ->
                "https://github.test/login/oauth/authorize?state=" + i.getArgument(1));
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana García");
        usuario.setPassword("123");
        ana = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    private String vincularYDevolverState(MockHttpSession sesion) throws Exception {
        String destino = this.mockMvc.perform(get("/cuenta/github/vincular").session(sesion))
                .andReturn().getResponse().getRedirectedUrl();
        return UriComponentsBuilder.fromUriString(destino).build().getQueryParams().getFirst("state");
    }

    @Test
    public void laSeccionDeGitHubDeLaCuentaSaleEnIngles() throws Exception {
        // WHEN, THEN
        // sin vincular, la sección de GitHub de la cuenta sale en inglés
        this.mockMvc.perform(get("/cuenta").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("GitHub sync"),
                        containsString("Not linked."),
                        containsString(">Link GitHub</a>"))));

        // y vinculada también
        tokensGitHub.guarda(ana, new TokenGitHub("ana-gh", "gho_1", null, null, null));
        this.mockMvc.perform(get("/cuenta").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("GitHub sync is on"),
                        containsString(">Unlink GitHub</button>"))));
    }

    @Test
    public void losAvisosDeVincularYDesvincularSalenEnIngles() throws Exception {
        // GIVEN
        // Ana empieza a vincular GitHub
        MockHttpSession sesion = new MockHttpSession();
        String state = vincularYDevolverState(sesion);
        when(gitHubOAuth.obtenTokenVinculacion(eq("el-codigo"), anyString())).thenReturn(new TokenGitHub(
                "ana-gh", "gho_1", "ghr_1", LocalDateTime.now().plusHours(8), LocalDateTime.now().plusMonths(6)));

        // WHEN, THEN
        // al volver de GitHub, el aviso sale en inglés
        this.mockMvc.perform(get("/login/github/callback").cookie(INGLES).session(sesion)
                        .param("code", "el-codigo").param("state", state))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("mensaje",
                        "GitHub linked: your changes in synced teams will show up on GitHub as @ana-gh"));

        // y al desvincular, también
        this.mockMvc.perform(post("/cuenta/github/desvincular").cookie(INGLES))
                .andExpect(flash().attribute("mensaje",
                        "GitHub unlinked: nothing will be synced on your behalf anymore"));
    }

    @Test
    public void losErroresDeVincularSalenEnIngles() throws Exception {
        // GIVEN
        // Ana empieza a vincular GitHub
        MockHttpSession sesion = new MockHttpSession();
        vincularYDevolverState(sesion);

        // WHEN, THEN
        // con otro state, el error sale en inglés
        this.mockMvc.perform(get("/login/github/callback").cookie(INGLES).session(sesion)
                        .param("code", "el-codigo").param("state", "v.otro"))
                .andExpect(flash().attribute("error",
                        "The GitHub link has expired or is not valid. Try again"));

        // y si se cancela en GitHub, también
        vincularYDevolverState(sesion);
        this.mockMvc.perform(get("/login/github/callback").cookie(INGLES).session(sesion)
                        .param("error", "access_denied").param("state", "v.otro"))
                .andExpect(flash().attribute("error", "GitHub was not linked"));
    }
}
