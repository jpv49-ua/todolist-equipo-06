package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.github.*;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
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

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Pestaña GitHub del equipo: conectar un repositorio, sincronizar, subir tareas y desconectar
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class GitHubEquipoWebTest {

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
    madstodolist.service.HitoService hitoService;

    @Autowired
    JdbcTemplate jdbc;

    @MockBean
    GitHubApi api;

    @MockBean
    GitHubOAuth gitHubOAuth;

    @MockBean
    ManagerUserSession managerUserSession;

    Long ana, eva, equipo;
    static final String REPO = "dueno/repo";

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

    @Test
    public void laPestanaGitHubPermiteConectarUnRepositorioDeLaLista() throws Exception {
        String url = "/equipos/" + equipo + "/github";
        this.mockMvc.perform(get("/equipos/" + equipo))
                .andExpect(content().string(containsString("href=\"" + url + "\"")));
        this.mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Sin conectar"),
                        containsString("<option value=\"" + REPO + "\""),
                        containsString("action=\"" + url + "/conectar\""))));

        this.mockMvc.perform(post(url + "/conectar").param("repo", REPO))
                .andExpect(redirectedUrl(url))
                .andExpect(flash().attribute("mensaje", containsString(REPO)));

        assertThat(equipoService.recuperarEquipo(equipo).getGithubRepo()).isEqualTo(REPO);
        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        containsString("https://github.com/" + REPO),
                        containsString("action=\"" + url + "/sincronizar\""),
                        containsString("href=\"" + url + "/desconectar\""))));
    }

    @Test
    public void unErrorAlConectarSeMuestra() throws Exception {
        when(api.repositorio(anyString(), eq("dueno/otro"))).thenReturn(new RepoGitHub("dueno/otro", true, false));

        this.mockMvc.perform(post("/equipos/" + equipo + "/github/conectar").param("repo", "dueno/otro"))
                .andExpect(redirectedUrl("/equipos/" + equipo + "/github"))
                .andExpect(flash().attribute("error", containsString("permiso de escritura")));
    }

    @Test
    public void lasTareasSincronizadasEnlazanASuIssueYLasDemasSePuedenSubir() throws Exception {
        Long soloApp = tareaService.nuevaTareaEquipo(equipo, (Long) null, "De antes", ana).getId();
        conectaConUnaIssue();

        this.mockMvc.perform(get("/equipos/" + equipo + "/estados"))
                .andExpect(content().string(containsString("href=\"https://github.com/" + REPO + "/issues/1\"")));
        this.mockMvc.perform(get("/equipos/" + equipo))
                .andExpect(content().string(allOf(
                        containsString("href=\"https://github.com/" + REPO + "/issues/1\""),
                        containsString("action=\"/equipos/" + equipo + "/github/subir/" + soloApp + "\""))));

        when(api.creaIssue(anyString(), eq(REPO), any())).thenReturn(new IssueGitHub(2, "De antes")
                .actualizada(LocalDateTime.now()));
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/subir/" + soloApp))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", containsString("#2")));
        assertThat(tareaService.findById(soloApp).getGithubIssue()).isEqualTo(2);
    }

    @Test
    public void alCambiarUnaTareaSincronizadaSeEnviaAGitHub() throws Exception {
        Long idTarea = conectaConUnaIssue();
        when(api.issue(anyString(), eq(REPO), eq(1))).thenReturn(new IssueGitHub(1, "Crear la API")
                .actualizada(LocalDateTime.now().minusHours(2)));
        when(api.actualizaIssue(anyString(), eq(REPO), eq(1), any())).thenReturn(new IssueGitHub(1, "Crear la API")
                .actualizada(LocalDateTime.now()));

        this.mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + idTarea + "/estado").param("estado", "DONE"))
                .andExpect(status().is3xxRedirection());

        verify(api).actualizaIssue(eq("tok-ana-gh"), eq(REPO), eq(1), any());
    }

    @Test
    public void sinGitHubVinculadoSeAvisaYNoSePuedenCambiarLasSincronizadas() throws Exception {
        Long soloApp = tareaService.nuevaTareaEquipo(equipo, (Long) null, "De antes", ana).getId();
        Long sincronizada = conectaConUnaIssue();
        when(managerUserSession.usuarioLogeado()).thenReturn(eva);

        this.mockMvc.perform(get("/equipos/" + equipo + "/estados"))
                .andExpect(content().string(allOf(
                        containsString("Vincula tu cuenta de GitHub"),
                        // al terminar de vincular se vuelve a esta pestaña (ver Volver)
                        containsString("href=\"/cuenta/github/vincular?volver=/equipos/" + equipo + "/estados\""))));

        this.mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + sincronizada + "/estado").param("estado", "DONE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("error", containsString("Vincula tu cuenta de GitHub")));
        assertThat(tareaService.findById(sincronizada).getEstado()).isEqualTo(EstadoTareaEnum.TODO);

        this.mockMvc.perform(post("/equipos/" + equipo + "/tareas/nueva").param("titulo", "Otra"))
                .andExpect(flash().attribute("error", containsString("Vincula tu cuenta de GitHub")));

        // Las que solo están en la app, sí
        this.mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + soloApp + "/estado").param("estado", "DONE"))
                .andExpect(flash().attribute("error", nullValue()));
        assertThat(tareaService.findById(soloApp).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void desconectarPideConfirmacionYBorraLasTareasSincronizadas() throws Exception {
        Long soloApp = tareaService.nuevaTareaEquipo(equipo, (Long) null, "De antes", ana).getId();
        conectaConUnaIssue();
        String url = "/equipos/" + equipo + "/github/desconectar";

        this.mockMvc.perform(get(url))
                .andExpect(content().string(allOf(
                        containsString("Se borrará 1 tarea"),
                        containsString("action=\"" + url + "\""))));

        this.mockMvc.perform(post(url))
                .andExpect(redirectedUrl("/equipos/" + equipo + "/github"));

        assertThat(equipoService.recuperarEquipo(equipo).getGithubRepo()).isNull();
        assertThat(tareaService.allTareasEquipo(equipo)).extracting("id").containsExactly(soloApp);
    }

    @Test
    public void sincronizarAhoraTraeLosCambios() throws Exception {
        Long idTarea = conectaConUnaIssue();
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(new IssueGitHub(1, "Cambiada en GitHub")
                .actualizada(LocalDateTime.now())));

        this.mockMvc.perform(post("/equipos/" + equipo + "/github/sincronizar"))
                .andExpect(redirectedUrl("/equipos/" + equipo + "/github"));

        assertThat(tareaService.findById(idTarea).getTitulo()).isEqualTo("Cambiada en GitHub");
    }

    @Test
    public void soloLosMiembrosVenLaPestanaGitHub() throws Exception {
        Long otro = usuario("otro@ua", "Otro", "otro-gh");
        when(managerUserSession.usuarioLogeado()).thenReturn(otro);

        this.mockMvc.perform(get("/equipos/" + equipo + "/github")).andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/conectar").param("repo", REPO))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void borrarUnaCategoriaOUnHitoDelEquipoBorraSuLabelOSuMilestone() throws Exception {
        when(api.labels(anyString(), eq(REPO))).thenReturn(List.of(new LabelGitHub("11", "backend", "0062cc")));
        when(api.milestones(anyString(), eq(REPO))).thenReturn(List.of(new MilestoneGitHub(1, "v1")
                .actualizado(LocalDateTime.now().minusHours(1))));
        conectaConUnaIssue();
        Long categoria = jdbc.queryForObject("SELECT id FROM categorias WHERE nombre = 'backend'", Long.class);
        Long hito = jdbc.queryForObject("SELECT id FROM hitos WHERE nombre = 'v1'", Long.class);

        this.mockMvc.perform(get("/equipos/" + equipo + "/hitos"))
                .andExpect(content().string(containsString("href=\"https://github.com/" + REPO + "/milestone/1\"")));

        this.mockMvc.perform(post("/categorias/" + categoria + "/borrar")).andExpect(status().is3xxRedirection());
        this.mockMvc.perform(post("/equipos/" + equipo + "/hitos/" + hito + "/borrar")).andExpect(status().is3xxRedirection());

        verify(api).borraLabel("tok-ana-gh", REPO, "backend");
        verify(api).borraMilestone("tok-ana-gh", REPO, 1);
    }

    @Test
    public void losHitosDeLaAppSePuedenSubirYSinGitHubVinculadoNoSeCambianLosDeGitHub() throws Exception {
        Long deAntes = hitoService.nuevoHito(equipo, "De antes", null, null).getId();
        when(api.milestones(anyString(), eq(REPO))).thenReturn(List.of(new MilestoneGitHub(1, "v1")
                .actualizado(LocalDateTime.now().minusHours(1))));
        conectaConUnaIssue();
        Long v1 = jdbc.queryForObject("SELECT id FROM hitos WHERE nombre = 'v1'", Long.class);

        this.mockMvc.perform(get("/equipos/" + equipo + "/hitos"))
                .andExpect(content().string(containsString("action=\"/equipos/" + equipo + "/github/subir-hito/" + deAntes + "\"")));
        when(api.creaMilestone(anyString(), eq(REPO), any())).thenReturn(new MilestoneGitHub(2, "De antes")
                .actualizado(LocalDateTime.now()));
        this.mockMvc.perform(post("/equipos/" + equipo + "/github/subir-hito/" + deAntes))
                .andExpect(flash().attribute("mensaje", containsString("#2")));

        when(managerUserSession.usuarioLogeado()).thenReturn(eva);
        this.mockMvc.perform(post("/equipos/" + equipo + "/hitos/" + v1 + "/cerrado").param("cerrado", "true"))
                .andExpect(flash().attribute("error", containsString("Vincula tu cuenta de GitHub")));
        assertThat(hitoService.findById(v1).isCerrado()).isFalse();
    }

    @Test
    public void lasTareasHechasAlMergearUnaPrLoDicenConUnEnlace() throws Exception {
        Long idTarea = conectaConUnaIssue();
        jdbc.update("UPDATE tareas SET estado = 'DONE', github_cerrada_por_pr = 91 WHERE id = ?", idTarea);

        this.mockMvc.perform(get("/equipos/" + equipo + "/estados"))
                .andExpect(content().string(allOf(
                        containsString("Hecha al mergear la"),
                        containsString("href=\"https://github.com/" + REPO + "/pull/91\""))));
        this.mockMvc.perform(get("/equipos/" + equipo + "?completadas=true"))
                .andExpect(content().string(containsString("href=\"https://github.com/" + REPO + "/pull/91\"")));
    }

    static final String URL_TABLERO = "https://github.com/users/dueno/projects/9";

    @Test
    public void laPestanaGitHubSugiereElTableroDelRepositorio() throws Exception {
        conectaConUnaIssue();
        when(api.proyectosDelRepo(anyString(), eq(REPO))).thenReturn(List.of(
                new ProyectoGitHub("P1", "Tablero del equipo", URL_TABLERO, List.of())));

        this.mockMvc.perform(get("/equipos/" + equipo + "/github"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Tablero del equipo"),
                        containsString("Usar este tablero"),
                        containsString("value=\"" + URL_TABLERO + "\""),
                        containsString("se cerrarán en GitHub"),
                        // El formulario para escribir otra dirección sigue
                        containsString("placeholder=\"https://github.com/users/dueño/projects/1\""))));
    }

    @Test
    public void siNoSePuedenLeerLosTablerosDelRepositorioLaPestanaFuncionaIgual() throws Exception {
        conectaConUnaIssue();
        when(api.proyectosDelRepo(anyString(), eq(REPO))).thenThrow(new GitHubApiException("GitHub no responde"));

        this.mockMvc.perform(get("/equipos/" + equipo + "/github"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("Usar este tablero")),
                        containsString("placeholder=\"https://github.com/users/dueño/projects/1\""))));
    }

    @Test
    public void conTableroPuestoNoSeSugiereNinguno() throws Exception {
        conectaConUnaIssue();
        jdbc.update("UPDATE equipos SET github_proyecto = ?, github_proyecto_id = 'P1' WHERE id = ?", URL_TABLERO, equipo);
        when(api.proyecto(anyString(), eq(URL_TABLERO))).thenReturn(
                new ProyectoGitHub("P1", "Tablero del equipo", URL_TABLERO, List.of()));

        this.mockMvc.perform(get("/equipos/" + equipo + "/github"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Usar este tablero"))));
        verify(api, never()).proyectosDelRepo(anyString(), anyString());
    }

    private Long conectaConUnaIssueAjena() {
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(new IssueGitHub(7, "Desplegar en Render")
                .autor("pepe-gh").assignees("pepe-gh").creada(LocalDateTime.now().minusDays(1))
                .actualizada(LocalDateTime.now().minusHours(1))));
        sincronizacion.conecta(equipo, REPO, ana);
        return tareaService.allTareasEquipo(equipo).stream().filter(t -> Integer.valueOf(7).equals(t.getGithubIssue()))
                .findFirst().map(TareaData::getId).orElseThrow();
    }

    @Test
    public void losAssigneesAjenosTienenSuColumnaEnElRepartoYSuFilaEnLaFichaDelEquipo() throws Exception {
        conectaConUnaIssueAjena();

        this.mockMvc.perform(get("/equipos/" + equipo + "/reparto"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-github-login=\"pepe-gh\""),
                        containsString("@pepe-gh"),
                        containsString("No está en el equipo"),
                        containsString("Desplegar en Render"))));
        this.mockMvc.perform(get("/equipos/" + equipo))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("href=\"https://github.com/pepe-gh\""),
                        containsString("No está en el equipo"),
                        containsString("Desplegar en Render"))));
    }

    @Test
    public void seQuitaUnAssigneeAjenoDesdeElRepartoYSePuedeDeshacer() throws Exception {
        Long idTarea = conectaConUnaIssueAjena();
        String url = "/equipos/" + equipo + "/tareas/" + idTarea + "/responsables";

        this.mockMvc.perform(post(url + "/quitar-github").param("githubLogin", "pepe-gh"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("mensaje", containsString("@pepe-gh")));
        assertThat(tareaService.findById(idTarea).getGithubAjenos()).isEmpty();
        assertThat(tareaService.findById(idTarea).isSinAsignar()).isTrue();

        this.mockMvc.perform(post(url).param("githubLogins", "pepe-gh"))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(idTarea).getGithubAjenos()).containsExactly("pepe-gh");
    }
}
