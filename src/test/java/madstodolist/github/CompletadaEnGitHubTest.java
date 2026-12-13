package madstodolist.github;

import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.notNull;
import static org.mockito.Mockito.when;

// La fecha de completado de una tarea que se cierra en GitHub es la de GitHub, no la de la
// sincronización (con la API de GitHub simulada, como en SincronizacionGitHubTest)
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Sql(scripts = "/clean-db.sql")
public class CompletadaEnGitHubTest {

    static final String REPO = "dueno/repo";
    // GitHub da las fechas en segundos
    static final LocalDateTime HACE_UNA_HORA = LocalDateTime.now().minusHours(1).withNano(0);
    static final LocalDateTime HACE_MEDIA_HORA = LocalDateTime.now().minusMinutes(30).withNano(0);

    @Autowired
    SincronizacionGitHub sincronizacion;

    @Autowired
    TokensGitHub tokensGitHub;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    TareaService tareaService;

    @Autowired
    JdbcTemplate jdbc;

    @MockBean
    GitHubApi api;

    @MockBean
    GitHubOAuth gitHubOAuth;

    Long ana, equipo;

    @BeforeEach
    void preparar() {
        when(gitHubOAuth.isConfigurado()).thenReturn(true);
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("123");
        ana = usuarioService.registrar(usuario).getId();
        jdbc.update("UPDATE usuarios SET github_login = ? WHERE id = ?", "ana-gh", ana);
        tokensGitHub.guarda(ana, new TokenGitHub("ana-gh", "tok-ana-gh", null, null, null));
        equipo = equipoService.crearEquipo("Desarrollo", ana).getId();
        when(api.repositorio(anyString(), eq(REPO))).thenReturn(new RepoGitHub(REPO, true, true));
    }

    private static IssueGitHub issue(int numero, String titulo) {
        return new IssueGitHub(numero, titulo).autor("ana-gh")
                .creada(HACE_UNA_HORA.minusDays(1)).actualizada(HACE_UNA_HORA);
    }

    private TareaData tareaDeIssue(int numero) {
        return tareaService.allTareasEquipo(equipo).stream()
                .filter(t -> Integer.valueOf(numero).equals(t.getGithubIssue()))
                .findFirst().orElse(null);
    }

    @Test
    public void unaIssueCerradaEnGitHubSeCompletaEnLaFechaDeGitHub() {
        // GIVEN un equipo conectado con una issue abierta
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(issue(1, "Crear la API")));
        sincronizacion.conecta(equipo, REPO, ana);
        assertThat(tareaDeIssue(1).getCompletadaEn()).isNull();

        // WHEN se cierra como completada en GitHub hace media hora y se sincroniza
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(
                issue(1, "Crear la API").cerrada("completed", HACE_MEDIA_HORA).actualizada(HACE_MEDIA_HORA)));
        sincronizacion.sincronizaEquipo(equipo);

        // THEN la tarea está hecha y se completó cuando se cerró en GitHub, no ahora
        TareaData tarea = tareaDeIssue(1);
        assertThat(tarea.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(tarea.getCompletadaEn()).isEqualTo(HACE_MEDIA_HORA);
    }

    @Test
    public void unaIssueQueYaEstabaCerradaSeImportaCompletadaEnSuFechaDeGitHub() {
        // GIVEN / WHEN se conecta un repositorio con una issue completada hace una hora
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(
                issue(2, "Hecha").cerrada("completed", HACE_UNA_HORA)));
        sincronizacion.conecta(equipo, REPO, ana);

        // THEN su tarea se completó en la fecha de GitHub
        TareaData tarea = tareaDeIssue(2);
        assertThat(tarea.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(tarea.getCompletadaEn()).isEqualTo(HACE_UNA_HORA);
    }
}
