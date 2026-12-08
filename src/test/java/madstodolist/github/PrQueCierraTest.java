package madstodolist.github;

import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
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
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Una tarea cuya issue se cierra al mergear una pull request guarda qué PR fue
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Sql(scripts = "/clean-db.sql")
public class PrQueCierraTest {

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

    static final String REPO = "dueno/repo";
    Long ana, equipo;

    @BeforeEach
    void preparar() {
        when(gitHubOAuth.isConfigurado()).thenReturn(true);
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setPassword("123");
        ana = usuarioService.registrar(usuario).getId();
        tokensGitHub.guarda(ana, new TokenGitHub("ana-gh", "tok", null, null, null));
        equipo = equipoService.crearEquipo("Desarrollo", ana).getId();
        when(api.repositorio(anyString(), eq(REPO))).thenReturn(new RepoGitHub(REPO, true, true));
    }

    private static IssueGitHub issue(int numero, LocalDateTime actualizada) {
        return new IssueGitHub(numero, "Issue " + numero).creada(actualizada.minusDays(1)).actualizada(actualizada);
    }

    private TareaData tareaDe(int numero) {
        return tareaService.allTareasEquipo(equipo).stream()
                .filter(t -> Integer.valueOf(numero).equals(t.getGithubIssue())).findFirst().orElse(null);
    }

    @Test
    public void alCerrarseUnaIssueAlMergearUnaPrSeApuntaLaPr() {
        LocalDateTime antes = LocalDateTime.now().minusHours(1);
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(issue(1, antes), issue(2, antes),
                issue(3, antes).cerrada("completed", antes)));
        when(api.prQueCerro(anyString(), eq(REPO), eq(3))).thenReturn(null);
        sincronizacion.conecta(equipo, REPO, ana);
        assertThat(tareaDe(3).getGithubCerradaPorPr()).isNull();

        LocalDateTime ahora = LocalDateTime.now().plusMinutes(1);
        when(api.prQueCerro(anyString(), eq(REPO), eq(1))).thenReturn(91);
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(
                issue(1, ahora).cerrada("completed", ahora),
                // Descartada: no se pregunta
                issue(2, ahora).cerrada("not_planned", ahora)));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaDe(1).getGithubCerradaPorPr()).isEqualTo(91);
        assertThat(tareaDe(2).getGithubCerradaPorPr()).isNull();
        verify(api, never()).prQueCerro(anyString(), anyString(), eq(2));

        // Si se reabre, deja de estar hecha por la PR
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(issue(1, ahora.plusMinutes(1))));
        sincronizacion.sincronizaEquipo(equipo);
        assertThat(tareaDe(1).getGithubCerradaPorPr()).isNull();
    }

    @Test
    public void siNoSePuedeSaberLaPrLaTareaSeCierraIgual() {
        LocalDateTime antes = LocalDateTime.now().minusHours(1);
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(issue(1, antes)));
        sincronizacion.conecta(equipo, REPO, ana);
        when(api.prQueCerro(anyString(), eq(REPO), eq(1))).thenThrow(new GitHubApiException("GitHub no responde"));
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(
                issue(1, LocalDateTime.now().plusMinutes(1)).cerrada("completed", LocalDateTime.now())));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaDe(1).getEstado().name()).isEqualTo("DONE");
        assertThat(tareaDe(1).getGithubCerradaPorPr()).isNull();
    }
}
