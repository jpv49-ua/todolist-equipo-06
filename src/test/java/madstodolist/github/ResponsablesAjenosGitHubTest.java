package madstodolist.github;

import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.service.CategoriaService;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Assignees de GitHub que no son del equipo: la tarea los guarda y los muestra como @usuario
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Sql(scripts = "/clean-db.sql")
public class ResponsablesAjenosGitHubTest {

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

    static final String REPO = "dueno/repo";
    static final LocalDateTime HACE_UNA_HORA = LocalDateTime.now().minusHours(1);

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

    private void conectaCon(IssueGitHub... issues) {
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(issues));
        sincronizacion.conecta(equipo, REPO, ana);
    }

    @Test
    public void losAssigneesQueNoSonDelEquipoSeGuardanEnLaTarea() {
        conectaCon(issue(1, "Crear la API").assignees("ana-gh", "Pepe-gh"), issue(2, "Desplegar").assignees("pepe-gh"),
                issue(3, "Sin nadie"));

        assertThat(tareaDeIssue(1).getResponsableIds()).containsExactly(ana);
        assertThat(tareaDeIssue(1).getGithubAjenos()).containsExactly("Pepe-gh");
        // Asignada solo a alguien de fuera: no está sin asignar
        assertThat(tareaDeIssue(2).getResponsableIds()).isEmpty();
        assertThat(tareaDeIssue(2).getGithubAjenos()).containsExactly("pepe-gh");
        assertThat(tareaDeIssue(2).isSinAsignar()).isFalse();
        assertThat(tareaDeIssue(3).isSinAsignar()).isTrue();
    }

    @Test
    public void quitarEnLaAppAUnAssigneeAjenoLoQuitaEnGitHub() {
        conectaCon(issue(1, "Crear la API").assignees("ana-gh", "pepe-gh"));
        Long idTarea = tareaDeIssue(1).getId();
        when(api.issue(anyString(), eq(REPO), eq(1))).thenReturn(issue(1, "Crear la API").assignees("ana-gh", "pepe-gh"));
        when(api.actualizaIssue(anyString(), eq(REPO), eq(1), any())).thenReturn(issue(1, "Crear la API")
                .assignees("ana-gh").actualizada(LocalDateTime.now()));

        tareaService.quitaResponsableGitHub(idTarea, "pepe-gh");
        sincronizacion.enviaCambios(equipo, ana);

        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(eq("tok-ana-gh"), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().getAssignees()).containsExactly("ana-gh");
        assertThat(tareaDeIssue(1).getGithubAjenos()).isEmpty();
    }

    @Test
    public void siLosAnadenEnGitHubMientrasSeCambiaLaTareaNoSePierden() {
        conectaCon(issue(1, "Crear la API").assignees("ana-gh"));
        Long idTarea = tareaDeIssue(1).getId();
        // En GitHub alguien añade a pepe-gh, antes del cambio en la app
        when(api.issue(anyString(), eq(REPO), eq(1))).thenReturn(issue(1, "Crear la API").assignees("ana-gh", "pepe-gh")
                .actualizada(HACE_UNA_HORA.plusMinutes(10)));
        when(api.actualizaIssue(anyString(), eq(REPO), eq(1), any())).thenReturn(issue(1, "Crear la API REST")
                .actualizada(LocalDateTime.now()));

        tareaService.modificaTareaEquipo(idTarea, "Crear la API REST", List.of(ana));
        sincronizacion.enviaCambios(equipo, ana);

        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(anyString(), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().getAssignees()).containsExactlyInAnyOrder("ana-gh", "pepe-gh");
        assertThat(tareaDeIssue(1).getGithubAjenos()).containsExactly("pepe-gh");
    }

    @Test
    public void siSeHaceMiembroDelEquipoPasaASerResponsableSinCambiarNadaEnGitHub() {
        conectaCon(issue(1, "Desplegar").assignees("pepe-gh"));
        Long pepe = usuario("pepe@ua", "Pepe", "pepe-gh");
        equipoService.añadirUsuarioAEquipo(equipo, pepe);
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of());

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaDeIssue(1).getResponsableIds()).containsExactly(pepe);
        assertThat(tareaDeIssue(1).getGithubAjenos()).isEmpty();
        verify(api, never()).actualizaIssue(anyString(), anyString(), anyInt(), any());
    }

    @Test
    public void alDeshacerSeVuelvenAPonerLosAssigneesAjenos() {
        conectaCon(issue(1, "Crear la API").assignees("pepe-gh", "rosa-gh"));
        Long idTarea = tareaDeIssue(1).getId();

        tareaService.quitaResponsableGitHub(idTarea, "pepe-gh");
        assertThat(tareaDeIssue(1).getGithubAjenos()).containsExactly("rosa-gh");
        tareaService.ponResponsablesGitHub(idTarea, List.of("pepe-gh", "rosa-gh"));
        assertThat(tareaDeIssue(1).getGithubAjenos()).containsExactly("pepe-gh", "rosa-gh");
    }
}
