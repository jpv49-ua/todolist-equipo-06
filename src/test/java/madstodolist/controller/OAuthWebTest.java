package madstodolist.controller;

import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService;
import madstodolist.service.UsuarioService.ProveedorLogin;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Inicio de sesión con GitHub y Google con los dos proveedores configurados.
// GitHub y Google se simulan con MockRestServiceServer: no se hace ninguna llamada real.
@SpringBootTest(properties = {
        "oauth.github.client-id=id-github",
        "oauth.github.client-secret=secreto-github",
        "oauth.google.client-id=id-google",
        "oauth.google.client-secret=secreto-google",
        "app.url-base=https://todolist.example.org/"
})
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class OAuthWebTest {

    private static final String ID_SESION = "idUsuarioLogeado";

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

    // Empieza el login con el proveedor y devuelve la sesión con el state guardado
    private MockHttpSession iniciaLogin(String proveedor) throws Exception {
        MockHttpSession sesion = new MockHttpSession();
        mockMvc.perform(get("/login/" + proveedor).session(sesion))
                .andExpect(status().is3xxRedirection());
        return sesion;
    }

    private String state(MockHttpSession sesion, String proveedor) {
        return (String) sesion.getAttribute(OAuthController.ATRIBUTO_STATE + proveedor);
    }

    private void simulaGitHub(String login, String nombre, String email) {
        servidor.expect(requestTo("https://github.com/login/oauth/access_token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(allOf(containsString("code=codigo-123"),
                        containsString("client_secret=secreto-github"))))
                .andRespond(withSuccess("{\"access_token\":\"token-github\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo("https://api.github.com/user"))
                .andExpect(header("Authorization", "Bearer token-github"))
                .andRespond(withSuccess("{\"login\":\"" + login + "\",\"name\":\"" + nombre + "\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo("https://api.github.com/user/emails"))
                .andRespond(withSuccess("[{\"email\":\"otro@ua.es\",\"primary\":false,\"verified\":true},"
                        + "{\"email\":\"" + email + "\",\"primary\":true,\"verified\":true}]", MediaType.APPLICATION_JSON));
    }

    @Test
    public void elLoginYElRegistroMuestranLosBotonesDeGitHubYGoogle() throws Exception {
        for (String pagina : new String[]{"/login", "/registro"}) {
            mockMvc.perform(get(pagina))
                    .andExpect(status().isOk())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(allOf(
                            containsString("href=\"/login/github\""), containsString("Entrar con GitHub"),
                            containsString("href=\"/login/google\""), containsString("Entrar con Google"))));
        }
    }

    @Test
    public void entrarConGitHubRedirigeAGitHubConUnStateAleatorio() throws Exception {
        MockHttpSession sesion = new MockHttpSession();

        MvcResult resultado = mockMvc.perform(get("/login/github").session(sesion))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        String url = resultado.getResponse().getRedirectedUrl();
        assertThat(url).startsWith("https://github.com/login/oauth/authorize?");
        var parametros = UriComponentsBuilder.fromUriString(url).build().getQueryParams();
        assertThat(parametros.getFirst("client_id")).isEqualTo("id-github");
        assertThat(parametros.getFirst("redirect_uri")).isEqualTo("https://todolist.example.org/login/github/callback");
        assertThat(parametros.getFirst("scope")).isEqualTo("user:email");
        assertThat(parametros.getFirst("state")).hasSizeGreaterThanOrEqualTo(40).isEqualTo(state(sesion, "github"));
    }

    @Test
    public void volverDeGitHubCreaElUsuarioYIniciaSesion() throws Exception {
        // GIVEN
        MockHttpSession sesion = iniciaLogin("github");
        simulaGitHub("anagarcia", "Ana García", "ana@gmail.com");

        // WHEN
        MvcResult resultado = mockMvc.perform(get("/login/github/callback")
                        .param("code", "codigo-123").param("state", state(sesion, "github")).session(sesion))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        // THEN: la sesión queda iniciada con el usuario nuevo y va a su lista de tareas
        UsuarioData usuario = usuarioService.findByEmail("ana@gmail.com");
        assertThat(usuario.getGithubLogin()).isEqualTo("anagarcia");
        assertThat(resultado.getResponse().getRedirectedUrl()).isEqualTo("/usuarios/" + usuario.getId() + "/tareas");
        assertThat(sesion.getAttribute(ID_SESION)).isEqualTo(usuario.getId());
        // El state no se puede volver a usar
        assertThat(state(sesion, "github")).isNull();
    }

    @Test
    public void volverDeGitHubConUnStateDistintoNoIniciaSesion() throws Exception {
        MockHttpSession sesion = iniciaLogin("github");

        mockMvc.perform(get("/login/github/callback")
                        .param("code", "codigo-123").param("state", "otro-state").session(sesion))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error", containsString("no es válido")));

        assertThat(sesion.getAttribute(ID_SESION)).isNull();
    }

    @Test
    public void volverDeGitHubSinHaberEmpezadoElLoginNoIniciaSesion() throws Exception {
        mockMvc.perform(get("/login/github/callback").param("code", "codigo-123").param("state", "inventado"))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error", containsString("no es válido")));
    }

    @Test
    public void cancelarEnGitHubVuelveAlLogin() throws Exception {
        MockHttpSession sesion = iniciaLogin("github");

        mockMvc.perform(get("/login/github/callback")
                        .param("error", "access_denied").param("state", state(sesion, "github")).session(sesion))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error", "No se ha iniciado sesión con GitHub"));
    }

    @Test
    public void siGitHubRechazaElCodigoSeMuestraElError() throws Exception {
        MockHttpSession sesion = iniciaLogin("github");
        servidor.expect(requestTo("https://github.com/login/oauth/access_token"))
                .andRespond(withSuccess("{\"error\":\"bad_verification_code\"}", MediaType.APPLICATION_JSON));

        mockMvc.perform(get("/login/github/callback")
                        .param("code", "codigo-123").param("state", state(sesion, "github")).session(sesion))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error", containsString("bad_verification_code")));
    }

    @Test
    public void unUsuarioBloqueadoNoPuedeEntrarConGitHub() throws Exception {
        // GIVEN
        Long id = usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Ana").getId();
        usuarioService.setBloqueoUsuario(id, true);
        MockHttpSession sesion = iniciaLogin("github");
        simulaGitHub("anagarcia", "Ana García", "ana@gmail.com");

        // WHEN, THEN
        mockMvc.perform(get("/login/github/callback")
                        .param("code", "codigo-123").param("state", state(sesion, "github")).session(sesion))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error", containsString("bloqueado")));
        assertThat(sesion.getAttribute(ID_SESION)).isNull();
    }

    @Test
    public void volverDeGoogleEntraConElUsuarioDeEseEmail() throws Exception {
        // GIVEN: un usuario registrado con contraseña
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@gmail.com");
        usuario.setPassword("12345678");
        Long id = usuarioService.registrar(usuario).getId();

        MockHttpSession sesion = iniciaLogin("google");
        servidor.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(allOf(containsString("grant_type=authorization_code"),
                        containsString("redirect_uri=https%3A%2F%2Ftodolist.example.org%2Flogin%2Fgoogle%2Fcallback"))))
                .andRespond(withSuccess("{\"access_token\":\"token-google\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo("https://openidconnect.googleapis.com/v1/userinfo"))
                .andExpect(header("Authorization", "Bearer token-google"))
                .andRespond(withSuccess("{\"sub\":\"1\",\"email\":\"ana@gmail.com\",\"email_verified\":true,\"name\":\"Ana\"}",
                        MediaType.APPLICATION_JSON));

        // WHEN, THEN
        mockMvc.perform(get("/login/google/callback")
                        .param("code", "codigo-123").param("state", state(sesion, "google")).session(sesion))
                .andExpect(redirectedUrl("/usuarios/" + id + "/tareas"));
        assertThat(sesion.getAttribute(ID_SESION)).isEqualTo(id);
    }

    @Test
    public void conGoogleHaceFaltaUnEmailVerificado() throws Exception {
        MockHttpSession sesion = iniciaLogin("google");
        servidor.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andRespond(withSuccess("{\"access_token\":\"token-google\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo("https://openidconnect.googleapis.com/v1/userinfo"))
                .andRespond(withSuccess("{\"sub\":\"1\",\"email\":\"ana@gmail.com\",\"email_verified\":false}",
                        MediaType.APPLICATION_JSON));

        mockMvc.perform(get("/login/google/callback")
                        .param("code", "codigo-123").param("state", state(sesion, "google")).session(sesion))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error", containsString("email verificado")));
        assertThat(usuarioService.findByEmail("ana@gmail.com")).isNull();
    }

    @Test
    public void unUsuarioSinPasswordNoEntraConPasswordYSeLeExplicaPorQue() throws Exception {
        usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Ana");

        mockMvc.perform(post("/login").param("eMail", "ana@gmail.com").param("password", "loquesea"))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(containsString("no tiene contraseña: entra con GitHub o Google")));
    }

    @Test
    public void laCuentaDeUnUsuarioDeGitHubSinPasswordPermiteCrearUna() throws Exception {
        // GIVEN
        Long id = usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Ana").getId();
        MockHttpSession sesion = new MockHttpSession();
        sesion.setAttribute(ID_SESION, id);

        // WHEN, THEN: la cuenta muestra el usuario de GitHub y el botón «Crear contraseña»
        mockMvc.perform(get("/cuenta").session(sesion))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(allOf(
                        containsString("@anagarcia"), containsString("https://github.com/anagarcia"),
                        containsString("Crear contraseña"))));

        // el formulario no pide la contraseña actual
        mockMvc.perform(get("/cuenta/contrasena").session(sesion))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content().string(allOf(
                        containsString("Crear contraseña"), not(containsString("name=\"passwordActual\"")))));

        // y al crearla ya se puede entrar con el correo
        mockMvc.perform(post("/cuenta/contrasena").session(sesion)
                        .param("passwordNueva", "nueva1234").param("passwordNuevaRepetida", "nueva1234"))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("mensaje", "Contraseña creada correctamente"));
        assertThat(usuarioService.login("ana@gmail.com", "nueva1234")).isEqualTo(UsuarioService.LoginStatus.LOGIN_OK);
    }
}
