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

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Vincular GitHub desde la cuenta, para sincronizar con permiso de escritura (aparte del login)
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class VincularGitHubWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TokensGitHub tokensGitHub;

    @Autowired
    private madstodolist.service.EquipoService equipoService;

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
        // Devuelve una URL con el state que recibe, para poder seguir el flujo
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
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        assertThat(destino).startsWith("https://github.test/");
        return UriComponentsBuilder.fromUriString(destino).build().getQueryParams().getFirst("state");
    }

    @Test
    public void laCuentaTieneElBotonVincularYVincularGuardaElToken() throws Exception {
        this.mockMvc.perform(get("/cuenta"))
                .andExpect(content().string(allOf(
                        containsString("Vincular GitHub"),
                        containsString("href=\"/cuenta/github/vincular\""))));

        MockHttpSession sesion = new MockHttpSession();
        String state = vincularYDevolverState(sesion);
        when(gitHubOAuth.obtenTokenVinculacion(eq("el-codigo"), anyString())).thenReturn(new TokenGitHub(
                "ana-gh", "gho_1", "ghr_1", LocalDateTime.now().plusHours(8), LocalDateTime.now().plusMonths(6)));

        this.mockMvc.perform(get("/login/github/callback").session(sesion)
                        .param("code", "el-codigo").param("state", state))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("mensaje", containsString("@ana-gh")));

        assertThat(tokensGitHub.token(ana)).contains("gho_1");
        this.mockMvc.perform(get("/cuenta"))
                .andExpect(content().string(allOf(
                        containsString("Sincronización con GitHub activa"),
                        containsString("action=\"/cuenta/github/desvincular\""))));
    }

    @Test
    public void conOtroStateNoSeVincula() throws Exception {
        MockHttpSession sesion = new MockHttpSession();
        vincularYDevolverState(sesion);

        this.mockMvc.perform(get("/login/github/callback").session(sesion)
                        .param("code", "el-codigo").param("state", "v.otro"))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("error", containsString("no es válid")));

        verify(gitHubOAuth, never()).obtenTokenVinculacion(anyString(), anyString());
        assertThat(tokensGitHub.estaVinculado(ana)).isFalse();
    }

    @Test
    public void siLaCuentaDeGitHubNoEsLaSuyaNoSeVincula() throws Exception {
        MockHttpSession sesion = new MockHttpSession();
        // Ana ya entra con la cuenta ana-gh
        tokensGitHub.guarda(ana, new TokenGitHub("ana-gh", "gho_1", null, null, null));
        tokensGitHub.borra(ana);
        String state = vincularYDevolverState(sesion);
        when(gitHubOAuth.obtenTokenVinculacion(anyString(), anyString()))
                .thenReturn(new TokenGitHub("otra-cuenta", "gho_2", null, null, null));

        this.mockMvc.perform(get("/login/github/callback").session(sesion)
                        .param("code", "el-codigo").param("state", state))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("error", containsString("@ana-gh")));
        assertThat(tokensGitHub.estaVinculado(ana)).isFalse();
    }

    @Test
    public void desvincularBorraElToken() throws Exception {
        tokensGitHub.guarda(ana, new TokenGitHub("ana-gh", "gho_1", null, null, null));

        this.mockMvc.perform(post("/cuenta/github/desvincular"))
                .andExpect(redirectedUrl("/cuenta"));

        assertThat(tokensGitHub.estaVinculado(ana)).isFalse();
    }

    @Test
    public void sinUsuarioLogeadoNoSePuedeVincular() throws Exception {
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        this.mockMvc.perform(get("/cuenta/github/vincular")).andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/cuenta/github/desvincular")).andExpect(status().isUnauthorized());
    }

    // Vincular desde una pestaña del equipo: al volver de GitHub se vuelve a ella (ver Volver)
    @Test
    public void alVincularDesdeUnEquipoSeVuelveAlEquipo() throws Exception {
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        String pestana = "/equipos/" + equipo + "/github";
        this.mockMvc.perform(get(pestana))
                .andExpect(content().string(containsString("href=\"/cuenta/github/vincular?volver=" + pestana + "\"")));

        // Bien vinculado: a la pestaña
        MockHttpSession sesion = new MockHttpSession();
        String state = vincularYDevolverState(sesion, pestana);
        when(gitHubOAuth.obtenTokenVinculacion(eq("el-codigo"), anyString()))
                .thenReturn(new TokenGitHub("ana-gh", "gho_1", null, null, null));
        this.mockMvc.perform(get("/login/github/callback").session(sesion)
                        .param("code", "el-codigo").param("state", state))
                .andExpect(redirectedUrl(pestana));

        // Si GitHub no lo autoriza, también se vuelve a la pestaña
        MockHttpSession otra = new MockHttpSession();
        String otroState = vincularYDevolverState(otra, pestana);
        this.mockMvc.perform(get("/login/github/callback").session(otra)
                        .param("error", "access_denied").param("state", otroState))
                .andExpect(redirectedUrl(pestana));

        // Un volver de fuera de la aplicación no vale: a la cuenta
        MockHttpSession fuera = new MockHttpSession();
        String stateFuera = vincularYDevolverState(fuera, "https://malo.com");
        this.mockMvc.perform(get("/login/github/callback").session(fuera)
                        .param("error", "access_denied").param("state", stateFuera))
                .andExpect(redirectedUrl("/cuenta"));
    }

    private String vincularYDevolverState(MockHttpSession sesion, String volver) throws Exception {
        String destino = this.mockMvc.perform(get("/cuenta/github/vincular").param("volver", volver).session(sesion))
                .andExpect(status().is3xxRedirection())
                .andReturn().getResponse().getRedirectedUrl();
        return UriComponentsBuilder.fromUriString(destino).build().getQueryParams().getFirst("state");
    }
}
