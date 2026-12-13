package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.github.*;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.service.EquipoService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Poner, configurar y quitar el tablero de GitHub Projects desde la pestaña GitHub del equipo
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TableroGitHubWebTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    TokensGitHub tokensGitHub;

    @Autowired
    SincronizacionGitHub sincronizacion;

    @Autowired
    JdbcTemplate jdbc;

    @MockBean
    GitHubApi api;

    @MockBean
    GitHubOAuth gitHubOAuth;

    @MockBean
    ManagerUserSession managerUserSession;

    static final String REPO = "dueno/repo";
    static final String URL = "https://github.com/users/dueno/projects/9";

    Long ana, equipo;

    @BeforeEach
    void preparar() {
        when(gitHubOAuth.isConfigurado()).thenReturn(true);
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setPassword("123");
        ana = usuarioService.registrar(usuario).getId();
        jdbc.update("UPDATE usuarios SET github_login = 'ana-gh' WHERE id = ?", ana);
        tokensGitHub.guarda(ana, new TokenGitHub("ana-gh", "tok", null, null, null));
        equipo = equipoService.crearEquipo("Desarrollo", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        when(api.repositorio(anyString(), eq(REPO))).thenReturn(new RepoGitHub(REPO, true, true));
        when(api.proyecto(anyString(), eq(URL))).thenReturn(new ProyectoGitHub("P1", "Tablero del equipo", URL, List.of(
                CampoGitHub.seleccion("ESTADO", "Status", Map.of("Backlog", "o-back", "Todo", "o-todo",
                        "In Progress", "o-prog", "Done", "o-done")),
                CampoGitHub.fecha("INICIO", "Start date"))));
        sincronizacion.conecta(equipo, REPO, ana);
    }

    @Test
    public void ponerElTableroYElegirSusColumnas() throws Exception {
        String url = "/equipos/" + equipo + "/github";
        this.mockMvc.perform(get(url))
                .andExpect(content().string(containsString("action=\"" + url + "/tablero\"")));

        // Vuelve a la sección del tablero, con el mensaje allí
        this.mockMvc.perform(post(url + "/tablero").param("url", URL))
                .andExpect(redirectedUrl(url + "#tablero"))
                .andExpect(flash().attribute("mensajeTablero", containsString("Tablero del equipo")));

        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        containsString("href=\"" + URL + "\""),
                        containsString("action=\"" + url + "/tablero/campos\""),
                        containsString("name=\"columnaProgreso\""),
                        containsString("In Progress"),
                        containsString("Start date"),
                        containsString("action=\"" + url + "/tablero/quitar\""))));

        this.mockMvc.perform(post(url + "/tablero/campos")
                        .param("campoEstado", "ESTADO").param("columnaTodo", "o-back")
                        .param("columnaProgreso", "o-prog").param("columnaHecha", "o-done")
                        .param("campoInicio", "").param("campoFin", "").param("campoPrioridad", ""))
                .andExpect(redirectedUrl(url + "#tablero"))
                .andExpect(flash().attribute("mensajeTablero", "Campos del tablero guardados"));
        assertThat(sincronizacion.tablero(equipo).getColumnaTodo()).isEqualTo("o-back");
        assertThat(sincronizacion.tablero(equipo).getCampoInicio()).isNull();

        this.mockMvc.perform(post(url + "/tablero/quitar"))
                .andExpect(redirectedUrl(url + "#tablero"))
                .andExpect(flash().attribute("mensajeTablero", containsString("Tablero quitado")));
        assertThat(equipoService.recuperarEquipo(equipo).getGithubProyecto()).isNull();
    }

    @Test
    public void lasOpcionesDePrioridadDicenQuePrioridadSon() throws Exception {
        // Tablero hecho con la plantilla de GitHub: su campo Priority tiene las opciones P0, P1 y P2
        when(api.proyecto(anyString(), eq(URL))).thenReturn(new ProyectoGitHub("P1", "Tablero del equipo", URL, List.of(
                CampoGitHub.seleccion("PRIORIDAD", "Priority", Map.of("P0", "o-p0", "P1", "o-p1", "P2", "o-p2")))));
        String url = "/equipos/" + equipo + "/github";
        this.mockMvc.perform(post(url + "/tablero").param("url", URL)).andExpect(redirectedUrl(url + "#tablero"));

        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        matchesPattern("(?s).*value=\"o-p0\"[^>]*>Alta \\(P0\\)<.*"),
                        matchesPattern("(?s).*value=\"o-p1\"[^>]*>Media \\(P1\\)<.*"),
                        matchesPattern("(?s).*value=\"o-p2\"[^>]*>Baja \\(P2\\)<.*"))));
    }

    @Test
    public void unaUrlQueNoEsUnTableroDaError() throws Exception {
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/tablero").param("url", "https://github.com/dueno/repo"))
                .andExpect(redirectedUrl("/equipos/" + equipo + "/github#tablero"))
                .andExpect(flash().attribute("errorTablero", containsString("projects")));
    }

    // Al guardar los campos, la confirmación sale junto al botón «Guardar», no arriba del todo
    @Test
    public void laConfirmacionDeGuardarSaleJuntoAlBoton() throws Exception {
        String url = "/equipos/" + equipo + "/github";
        this.mockMvc.perform(post(url + "/tablero").param("url", URL));

        String html = this.mockMvc.perform(get(url).flashAttr("mensajeTablero", "Campos guardados"))
                .andReturn().getResponse().getContentAsString();
        int seccion = html.indexOf("id=\"tablero\"");
        int guardar = html.indexOf(">Guardar</button>");
        int mensaje = html.indexOf("Campos guardados");
        assertThat(seccion).isPositive();
        assertThat(mensaje).isGreaterThan(guardar).isLessThan(html.indexOf("/tablero/quitar"));
        assertThat(html.substring(0, seccion)).doesNotContain("Campos guardados");

        // Y el error, también en la sección
        html = this.mockMvc.perform(get(url).flashAttr("errorTablero", "No se ha podido leer el tablero"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html.indexOf("No se ha podido leer el tablero")).isGreaterThan(html.indexOf("id=\"tablero\""));
    }
}
