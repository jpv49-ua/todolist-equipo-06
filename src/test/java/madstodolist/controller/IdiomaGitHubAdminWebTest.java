package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.github.*;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.service.EquipoService;
import madstodolist.service.ExcepcionConCodigo;
import madstodolist.service.HitoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import madstodolist.service.UsuarioServiceException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestTemplate;

import javax.servlet.http.Cookie;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Idiomas: la pestaña GitHub del equipo, desconectar, sus avisos, los errores de la vinculación y
// del login con GitHub, los textos de GitHub de los hitos y la administración de usuarios, en inglés
// con la cookie y en español sin ella. Mismo contexto de Spring que GitHubEquipoWebTest.
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaGitHubAdminWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");
    static final String REPO = "dueno/repo";
    static final String URL_TABLERO = "https://github.com/users/dueno/projects/9";

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    TareaService tareaService;

    @Autowired
    TokensGitHub tokensGitHub;

    @Autowired
    SincronizacionGitHub sincronizacion;

    @Autowired
    HitoService hitoService;

    @Autowired
    JdbcTemplate jdbc;

    @MockBean
    GitHubApi api;

    @MockBean
    GitHubOAuth gitHubOAuth;

    @MockBean
    ManagerUserSession managerUserSession;

    Long ana, eva, equipo;

    private Long usuario(String email, String nombre, String githubLogin) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        Long id = usuarioService.registrar(usuario).getId();
        if (githubLogin != null) {
            jdbc.update("UPDATE usuarios SET github_login = ? WHERE id = ?", githubLogin, id);
            tokensGitHub.guarda(id, new TokenGitHub(githubLogin, "tok-" + githubLogin, null, null, null));
        }
        return id;
    }

    @BeforeEach
    void preparar() {
        when(gitHubOAuth.isConfigurado()).thenReturn(true);
        ana = usuario("ana@ua", "Ana", "ana-gh");
        eva = usuario("eva@ua", "Eva", null);
        equipo = equipoService.crearEquipo("Desarrollo", ana).getId();
        equipoService.añadirUsuarioAEquipo(equipo, eva);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        when(api.repositorio(anyString(), eq(REPO))).thenReturn(new RepoGitHub(REPO, true, true));
        when(api.reposConEscritura(anyString())).thenReturn(List.of(new RepoGitHub(REPO, true, true)));
    }

    private Long conectaConUnaIssue() {
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(new IssueGitHub(1, "Crear la API")
                .autor("ana-gh").creada(LocalDateTime.now().minusDays(1)).actualizada(LocalDateTime.now().minusHours(1))));
        sincronizacion.conecta(equipo, REPO, ana);
        return tareaService.allTareasEquipo(equipo).stream().filter(t -> t.getGithubIssue() != null)
                .findFirst().map(TareaData::getId).orElseThrow();
    }

    // Pestaña GitHub

    @Test
    public void laPestanaGitHubSinConectarEnIngles() throws Exception {
        // GIVEN
        // El equipo no está conectado y Ana tiene su GitHub vinculado

        // WHEN, THEN
        // la pestaña sale en inglés, con el repositorio de la lista
        this.mockMvc.perform(get("/equipos/" + equipo + "/github").cookie(INGLES))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<title>Desarrollo · GitHub</title>"),
                        containsString("← Teams"),
                        containsString("Team Desarrollo"),
                        containsString("Not connected to GitHub"),
                        containsString("Connect the team to a public GitHub repository"),
                        containsString("Repository"),
                        containsString("placeholder=\"owner/name\""),
                        containsString(">Connect</button>"),
                        containsString("<option value=\"" + REPO + "\""),
                        not(containsString(">Sin conectar<")),
                        not(containsString("Repositorio")))));
    }

    @Test
    public void sinGitHubVinculadoLaPestanaPideVincularEnIngles() throws Exception {
        // GIVEN
        // Eva, sin GitHub vinculado
        when(managerUserSession.usuarioLogeado()).thenReturn(eva);

        // WHEN, THEN
        this.mockMvc.perform(get("/equipos/" + equipo + "/github").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("To connect it, <a href=\"/cuenta/github/vincular?volver="),
                        containsString("\">link your GitHub account</a>."),
                        not(containsString("Para conectarlo")))));
    }

    @Test
    public void conectarAvisaEnInglesYEnEspanyolComoAntes() throws Exception {
        // GIVEN
        // El repositorio tiene una issue
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(new IssueGitHub(1, "Crear la API")
                .autor("ana-gh").creada(LocalDateTime.now().minusDays(1)).actualizada(LocalDateTime.now().minusHours(1))));

        // WHEN, THEN
        // se conecta en inglés
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/conectar").param("repo", REPO).cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Team connected to dueno/repo: 1 task imported from its issues"));
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/desconectar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Team disconnected from GitHub"));
        // y en español sale lo de siempre
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/conectar").param("repo", REPO))
                .andExpect(flash().attribute("mensaje", "Equipo conectado a dueno/repo: 1 tareas importadas de sus issues"));
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/desconectar"))
                .andExpect(flash().attribute("mensaje", "Equipo desconectado de GitHub"));
    }

    @Test
    public void laPestanaConectadaYSincronizarEnIngles() throws Exception {
        // GIVEN
        // El equipo conectado con una issue y un tablero sugerido
        conectaConUnaIssue();
        when(api.proyectosDelRepo(anyString(), eq(REPO))).thenReturn(List.of(
                new ProyectoGitHub("P1", "Tablero del equipo", URL_TABLERO, List.of())));

        // WHEN, THEN
        this.mockMvc.perform(get("/equipos/" + equipo + "/github").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("Connected to GitHub"),
                        containsString("Connected to <a href=\"https://github.com/" + REPO + "\""),
                        containsString("1 synced task"),
                        containsString("Last sync: "),
                        containsString(">Sync now</button>"),
                        containsString(">Disconnect</a>"),
                        containsString("GitHub Projects board"),
                        containsString("This repository is in the project board"),
                        containsString(">Use this board</button>"),
                        containsString("Project board URL"),
                        containsString("placeholder=\"https://github.com/users/owner/projects/1\""),
                        containsString(">Set board</button>"),
                        not(containsString("Sincronizar ahora")),
                        not(containsString("Usar este tablero")),
                        not(containsString(">Tablero de GitHub Projects<")))));

        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of());
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/sincronizar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Synced with GitHub"));
    }

    @Test
    public void elTableroDeGitHubYSusCamposEnIngles() throws Exception {
        // GIVEN
        // El equipo con un tablero de GitHub Projects con campos de estado, prioridad y fecha
        conectaConUnaIssue();
        Map<String, String> estados = new LinkedHashMap<>();
        estados.put("Todo", "o1");
        estados.put("Doing", "o2");
        Map<String, String> prioridades = new LinkedHashMap<>();
        prioridades.put("P0", "p0");
        prioridades.put("High", "p1");
        ProyectoGitHub proyecto = new ProyectoGitHub("P1", "Tablero del equipo", URL_TABLERO, List.of(
                CampoGitHub.seleccion("E", "Status", estados),
                CampoGitHub.seleccion("P", "Priority", prioridades),
                CampoGitHub.fecha("F", "Start")));
        when(api.proyecto(anyString(), eq(URL_TABLERO))).thenReturn(proyecto);
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/tablero").param("url", URL_TABLERO).cookie(INGLES))
                .andExpect(flash().attribute("mensajeTablero",
                        "Project board “Tablero del equipo” set. Check which column and which fields match each thing"));
        jdbc.update("UPDATE equipos SET github_campo_estado_id = 'E', github_campo_prioridad_id = 'P' WHERE id = ?", equipo);

        // WHEN, THEN
        // la página sale en inglés, con las prioridades de las opciones en inglés
        this.mockMvc.perform(get("/equipos/" + equipo + "/github").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("Status field"),
                        containsString("Do not sync (“en progreso” label)"),
                        containsString(">To do</label>"),
                        containsString(">In progress</label>"),
                        containsString(">Done</label>"),
                        containsString(">Start date</label>"),
                        containsString(">End date</label>"),
                        containsString("Priority field"),
                        containsString("Do not sync (“prioridad: …” labels)"),
                        containsString(">High priority</label>"),
                        containsString(">High (P0)</option>"),
                        containsString(">High</option>"),
                        containsString(">Save</button>"),
                        containsString(">Remove the board</button>"),
                        not(containsString(">Alta")),
                        not(containsString("No sincronizar")))));
        // en español, las opciones como antes
        this.mockMvc.perform(get("/equipos/" + equipo + "/github"))
                .andExpect(content().string(allOf(
                        containsString(">Alta (P0)</option>"),
                        containsString(">Alta (High)</option>"),
                        containsString(">Prioridad Alta</label>"),
                        containsString(">Por hacer</label>"))));

        this.mockMvc.perform(post("/equipos/" + equipo + "/github/tablero/campos")
                        .param("campoEstado", "E").cookie(INGLES))
                .andExpect(flash().attribute("mensajeTablero", "Project board fields saved"));
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/tablero/quitar").cookie(INGLES))
                .andExpect(flash().attribute("mensajeTablero", "Project board removed: status and priority go back to labels"));
    }

    @Test
    public void desconectarEnIngles() throws Exception {
        // GIVEN
        // El equipo conectado con una tarea sincronizada
        conectaConUnaIssue();

        // WHEN, THEN
        this.mockMvc.perform(get("/equipos/" + equipo + "/github/desconectar").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Disconnect from GitHub"),
                        containsString("<h2>Disconnect from GitHub</h2>"),
                        containsString("Team Desarrollo will stop syncing with " + REPO + "."),
                        containsString("1 team task will be deleted"),
                        containsString(">Disconnect</button>"),
                        containsString(">Cancel</a>"),
                        not(containsString("Se borrará")))));
    }

    @Test
    public void subirTareasEHitosAvisaEnIngles() throws Exception {
        // GIVEN
        // Una tarea y un hito que solo están en la app, con el equipo conectado
        Long tarea = tareaService.nuevaTareaEquipo(equipo, (Long) null, "De antes", ana).getId();
        Long hito = hitoService.nuevoHito(equipo, "Entrega", null, null).getId();
        conectaConUnaIssue();
        when(api.creaIssue(anyString(), eq(REPO), any())).thenReturn(new IssueGitHub(2, "De antes")
                .actualizada(LocalDateTime.now()));
        when(api.creaMilestone(anyString(), eq(REPO), any())).thenReturn(new MilestoneGitHub(3, "Entrega")
                .actualizado(LocalDateTime.now()));

        // WHEN, THEN
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/subir/" + tarea).cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Task “De antes” pushed to GitHub as #2"));
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/subir-hito/" + hito).cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Milestone “Entrega” pushed to GitHub as milestone #3"));
    }

    @Test
    public void losTextosDeGitHubDeLosHitosEnIngles() throws Exception {
        // GIVEN
        // Un hito que viene de un milestone de GitHub y otro que solo está en la app
        hitoService.nuevoHito(equipo, "De antes", null, null);
        when(api.milestones(anyString(), eq(REPO))).thenReturn(List.of(new MilestoneGitHub(1, "v1")
                .actualizado(LocalDateTime.now().minusHours(1))));
        conectaConUnaIssue();

        // WHEN, THEN
        this.mockMvc.perform(get("/equipos/" + equipo + "/hitos").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString(">Milestone on GitHub</a>"),
                        containsString("title=\"Milestone on GitHub\""),
                        containsString(">Push to GitHub</button>"),
                        containsString("title=\"Create a milestone in " + REPO + " from this milestone\""),
                        containsString("data-confirmar=\"Delete the milestone? Its GitHub milestone will be deleted too"),
                        not(containsString("Milestone en GitHub")),
                        not(containsString("Subir a GitHub")))));
        // y en español, como antes
        this.mockMvc.perform(get("/equipos/" + equipo + "/hitos"))
                .andExpect(content().string(allOf(
                        containsString(">Milestone en GitHub</a>"),
                        containsString(">Subir a GitHub</button>"))));
    }

    // Avisos del interceptor de la sincronización

    @Test
    public void sinGitHubVinculadoElErrorDelInterceptorSaleEnIngles() throws Exception {
        // GIVEN
        // Eva, sin GitHub vinculado, y una tarea sincronizada
        Long sincronizada = conectaConUnaIssue();
        when(managerUserSession.usuarioLogeado()).thenReturn(eva);

        // WHEN, THEN
        this.mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + sincronizada + "/estado")
                        .param("estado", "DONE").cookie(INGLES))
                .andExpect(flash().attribute("error",
                        "Link your GitHub account in Account to change the tasks of this team, which is connected to GitHub"));
        this.mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + sincronizada + "/estado")
                        .param("estado", "DONE"))
                .andExpect(flash().attribute("error",
                        "Vincula tu cuenta de GitHub en Cuenta para cambiar las tareas de este equipo, que está conectado a GitHub"));
    }

    @Test
    public void siFallaElEnvioAGitHubElAvisoSaleEnIngles() throws Exception {
        // GIVEN
        // Una tarea sincronizada y GitHub falla de forma inesperada al leer su issue
        Long sincronizada = conectaConUnaIssue();
        when(api.issue(anyString(), eq(REPO), eq(1))).thenThrow(new IllegalStateException("boom"));

        // WHEN, THEN
        // el texto de la app se traduce; el motivo va tal cual
        this.mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + sincronizada + "/estado")
                        .param("estado", "DONE").cookie(INGLES))
                .andExpect(flash().attribute("avisoGitHub", "Could not send the changes to GitHub (boom)"));
        this.mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + sincronizada + "/estado")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(flash().attribute("avisoGitHub", "No se han podido enviar los cambios a GitHub (boom)"));
    }

    // Vincular GitHub y entrar con GitHub

    @Test
    public void elErrorAlVincularUnaCuentaDeOtroSaleEnIngles() throws Exception {
        // GIVEN
        // Eva autoriza en GitHub la cuenta de Ana
        when(managerUserSession.usuarioLogeado()).thenReturn(eva);
        when(gitHubOAuth.getId()).thenReturn("github");
        when(gitHubOAuth.urlVinculacion(anyString(), anyString())).thenReturn("https://github.com/login/oauth/authorize");
        when(gitHubOAuth.obtenTokenVinculacion(anyString(), anyString()))
                .thenReturn(new TokenGitHub("ana-gh", "tok-otro", null, null, null));
        MockHttpSession sesion = new MockHttpSession();
        this.mockMvc.perform(get("/cuenta/github/vincular").session(sesion)).andExpect(status().is3xxRedirection());
        String state = (String) sesion.getAttribute(OAuthController.ATRIBUTO_STATE_VINCULAR);

        // WHEN, THEN
        this.mockMvc.perform(get("/login/github/callback").param("code", "c").param("state", state)
                        .session(sesion).cookie(INGLES))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("error", "The GitHub account @ana-gh already belongs to another user"));
    }

    @Test
    public void elErrorDeGitHubAlEntrarSaleEnIngles() throws Exception {
        // GIVEN
        // GitHub (simulado) rechaza el código al entrar con GitHub
        RestTemplate restTemplate = new RestTemplate();
        MockRestServiceServer servidor = MockRestServiceServer.bindTo(restTemplate).build();
        servidor.expect(requestTo("https://github.com/login/oauth/access_token"))
                .andRespond(withSuccess("{\"error\":\"bad_verification_code\"}", MediaType.APPLICATION_JSON));
        GitHubOAuth gitHubSimulado = new GitHubOAuth(restTemplate, "id", "secreto");
        when(gitHubOAuth.getId()).thenReturn("github");
        when(gitHubOAuth.getNombre()).thenReturn("GitHub");
        when(gitHubOAuth.urlAutorizacion(anyString(), anyString())).thenReturn("https://github.com/login/oauth/authorize");
        when(gitHubOAuth.obtenCuenta(anyString(), anyString()))
                .thenAnswer(invocacion -> gitHubSimulado.obtenCuenta("c", "https://app/callback"));
        when(managerUserSession.usuarioLogeado()).thenReturn(null);
        MockHttpSession sesion = new MockHttpSession();
        this.mockMvc.perform(get("/login/github").session(sesion)).andExpect(status().is3xxRedirection());
        String state = (String) sesion.getAttribute(OAuthController.ATRIBUTO_STATE + "github");

        // WHEN, THEN
        this.mockMvc.perform(get("/login/github/callback").param("code", "c").param("state", state)
                        .session(sesion).cookie(INGLES))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attribute("error", "GitHub did not accept the sign-in (bad_verification_code)"));
    }

    // Administración de usuarios

    private Long administrador() {
        UsuarioData admin = new UsuarioData();
        admin.setEmail("admin@ua");
        admin.setNombre("Administrador");
        admin.setPassword("admin");
        admin.setAdmin(true);
        Long id = usuarioService.registrar(admin).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(id);
        return id;
    }

    @Test
    public void elListadoDeUsuariosEnIngles() throws Exception {
        // GIVEN
        // El administrador logeado y Eva bloqueada
        administrador();
        usuarioService.setBloqueoUsuario(eva, true);

        // WHEN, THEN
        this.mockMvc.perform(get("/registrados").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Registered users"),
                        containsString("<h2>Registered users</h2>"),
                        containsString("<th>Role</th>"),
                        containsString("<th>Status</th>"),
                        containsString("<th>Actions</th>"),
                        containsString(">Administrator</span>"),
                        containsString(">User</span>"),
                        containsString(">Blocked</span>"),
                        containsString(">Enabled</span>"),
                        containsString(">View details</a>"),
                        containsString(">Block</button>"),
                        containsString(">Enable</button>"),
                        not(containsString("Habilitar")),
                        not(containsString("Ver descripción")))));
    }

    @Test
    public void bloquearYHabilitarAvisanEnIngles() throws Exception {
        // GIVEN
        // El administrador logeado
        Long admin = administrador();

        // WHEN, THEN
        this.mockMvc.perform(post("/registrados/" + eva + "/bloquear").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "User eva@ua blocked successfully"));
        this.mockMvc.perform(post("/registrados/" + eva + "/habilitar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "User eva@ua enabled successfully"));
        this.mockMvc.perform(post("/registrados/" + admin + "/bloquear").cookie(INGLES))
                .andExpect(flash().attribute("error", "The administrator cannot be blocked"));
    }

    @Test
    public void bloquearAlAdministradorEnElServicioLlevaCodigo() {
        // GIVEN
        // El administrador
        Long admin = administrador();

        // WHEN
        UsuarioServiceException e = catchThrowableOfType(() -> usuarioService.setBloqueoUsuario(admin, true),
                UsuarioServiceException.class);

        // THEN
        // lleva su código y el texto en español de siempre
        assertThat(((ExcepcionConCodigo) e).getCodigo()).isEqualTo("usuario.error.bloquearAdministrador");
        assertThat(e.getMessage()).isEqualTo("No se puede bloquear al administrador");
    }

    @Test
    public void laDescripcionDeUsuarioEnIngles() throws Exception {
        // GIVEN
        // El administrador logeado
        administrador();

        // WHEN, THEN
        this.mockMvc.perform(get("/registrados/" + eva).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>User details"),
                        containsString(">User details</h2>"),
                        containsString("<th>Name</th>"),
                        containsString("<th>Date of birth</th>"),
                        containsString(">Back to the list</a>"),
                        not(containsString("Nombre")),
                        not(containsString("Volver al listado")))));
    }
}
