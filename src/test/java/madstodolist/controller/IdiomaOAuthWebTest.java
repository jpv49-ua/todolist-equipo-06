package madstodolist.controller;

import madstodolist.service.UsuarioService;
import madstodolist.service.UsuarioService.ProveedorLogin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

import javax.servlet.http.Cookie;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

// Login con GitHub y Google en inglés (cookie «idioma» = en). Mismas propiedades que
// OAuthWebTest, para compartir su contexto; GitHub se simula con MockRestServiceServer.
@SpringBootTest(properties = {
        "oauth.github.client-id=id-github",
        "oauth.github.client-secret=secreto-github",
        "oauth.google.client-id=id-google",
        "oauth.google.client-secret=secreto-google",
        "app.url-base=https://todolist.example.org/"
})
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaOAuthWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    @Qualifier("restTemplateOAuth")
    private RestTemplate restTemplateOAuth;

    private MockRestServiceServer servidor;

    @BeforeEach
    public void simulaProveedores() {
        servidor = MockRestServiceServer.bindTo(restTemplateOAuth).build();
    }

    @AfterEach
    public void compruebaLlamadas() {
        servidor.verify();
    }

    private MockHttpSession iniciaLogin(String proveedor) throws Exception {
        MockHttpSession sesion = new MockHttpSession();
        mockMvc.perform(get("/login/" + proveedor).session(sesion));
        return sesion;
    }

    private String state(MockHttpSession sesion, String proveedor) {
        return (String) sesion.getAttribute(OAuthController.ATRIBUTO_STATE + proveedor);
    }

    @Test
    public void losBotonesDeGitHubYGoogleSalenEnIngles() throws Exception {
        // WHEN, THEN
        // el login y el registro ofrecen entrar con GitHub y Google, en inglés
        mockMvc.perform(get("/login").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("Sign in with GitHub"),
                        containsString("Sign in with Google"),
                        containsString("or with your email"))));
        mockMvc.perform(get("/registro").cookie(INGLES))
                .andExpect(content().string(containsString("or sign up with your email")));
    }

    @Test
    public void siSeCancelaOCaducaElLoginElErrorSaleEnIngles() throws Exception {
        // GIVEN
        // Un usuario que empieza a entrar con GitHub
        MockHttpSession sesion = iniciaLogin("github");

        // WHEN, THEN
        // si cancela en GitHub, el error sale en inglés
        mockMvc.perform(get("/login/github/callback").cookie(INGLES).session(sesion)
                        .param("error", "access_denied").param("state", state(sesion, "github")))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error", "Could not sign in with GitHub"));
        // y si el state no es el suyo, también
        mockMvc.perform(get("/login/google/callback").cookie(INGLES).param("code", "c").param("state", "inventado"))
                .andExpect(flash().attribute("error",
                        "Signing in with Google has expired or is not valid. Try again"));
    }

    @Test
    public void elErrorDelServicioAlEntrarConGitHubSaleEnIngles() throws Exception {
        // GIVEN
        // Ana ya entra con otra cuenta de GitHub (@otra-gh)
        usuarioService.loginExterno(ProveedorLogin.GITHUB, "otra-gh", "ana@ua", "Ana");
        MockHttpSession sesion = iniciaLogin("github");
        servidor.expect(requestTo("https://github.com/login/oauth/access_token"))
                .andRespond(withSuccess("{\"access_token\":\"token-github\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo("https://api.github.com/user"))
                .andRespond(withSuccess("{\"login\":\"ana-gh\",\"name\":\"Ana\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo("https://api.github.com/user/emails"))
                .andRespond(withSuccess("[{\"email\":\"ana@ua\",\"primary\":true,\"verified\":true}]",
                        MediaType.APPLICATION_JSON));

        // WHEN
        // entra con la cuenta @ana-gh, que tiene su mismo email
        mockMvc.perform(get("/login/github/callback").cookie(INGLES).session(sesion)
                        .param("code", "codigo-123").param("state", state(sesion, "github")))
                // THEN
                // el error del servicio sale en inglés
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error",
                        "The user ana@ua is already linked to another GitHub account (@otra-gh)"));
    }
}
