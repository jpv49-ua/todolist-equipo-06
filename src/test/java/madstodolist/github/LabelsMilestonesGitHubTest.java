package madstodolist.github;

import madstodolist.dto.CategoriaData;
import madstodolist.dto.HitoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.service.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Categorías ↔ labels y hitos ↔ milestones de un equipo conectado a GitHub (la API, simulada)
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Sql(scripts = "/clean-db.sql")
public class LabelsMilestonesGitHubTest {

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
    CategoriaService categoriaService;

    @Autowired
    HitoService hitoService;

    @Autowired
    JdbcTemplate jdbc;

    @MockBean
    GitHubApi api;

    @MockBean
    GitHubOAuth gitHubOAuth;

    static final String REPO = "dueno/repo";
    static final LocalDateTime HACE_UNA_HORA = LocalDateTime.now().minusHours(1);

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
        when(api.repositorio(anyString(), eq(REPO))).thenReturn(new RepoGitHub(REPO, true, true));
        when(api.issue(anyString(), eq(REPO), anyInt())).thenAnswer(i -> issue(i.getArgument(2)));
        when(api.actualizaIssue(anyString(), eq(REPO), anyInt(), any())).thenAnswer(i ->
                issue(i.getArgument(2)).actualizada(LocalDateTime.now()));
    }

    private static IssueGitHub issue(int numero) {
        return new IssueGitHub(numero, "Issue " + numero).creada(HACE_UNA_HORA).actualizada(HACE_UNA_HORA);
    }

    private static MilestoneGitHub milestone(int numero, String titulo) {
        return new MilestoneGitHub(numero, titulo).actualizado(HACE_UNA_HORA);
    }

    private void conecta(List<LabelGitHub> labels, List<MilestoneGitHub> milestones, IssueGitHub... issues) {
        when(api.labels(anyString(), eq(REPO))).thenReturn(labels);
        when(api.milestones(anyString(), eq(REPO))).thenReturn(milestones);
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(issues));
        sincronizacion.conecta(equipo, REPO, ana);
    }

    private CategoriaData categoria(String nombre) {
        return categoriaService.allCategoriasEquipo(equipo).stream()
                .filter(c -> c.getNombre().equals(nombre)).findFirst().orElse(null);
    }

    private HitoData hito(String nombre) {
        return hitoService.hitosEquipo(equipo).stream()
                .filter(h -> h.getNombre().equals(nombre)).findFirst().orElse(null);
    }

    private TareaData tareaDe(int numero) {
        return tareaService.allTareasEquipo(equipo).stream()
                .filter(t -> Integer.valueOf(numero).equals(t.getGithubIssue())).findFirst().orElse(null);
    }

    @Test
    public void alConectarSeEmparejanLasLabelsYSeImportanLosMilestones() {
        categoriaService.nuevaCategoriaEquipo(equipo, "Backend", ColorCategoriaEnum.AZUL);
        Long soloApp = hitoService.nuevoHito(equipo, "De antes", null, null).getId();

        conecta(List.of(new LabelGitHub("11", "backend", "d73a4a"), new LabelGitHub("12", "bug", "d73a4a"),
                        new LabelGitHub("13", "destacada", "ffffff"), new LabelGitHub("14", "prioridad: alta", "ffffff")),
                List.of(milestone(1, "v1").descripcion("Primera").fechaLimite(LocalDate.of(2026, 12, 31)),
                        milestone(2, "v0").cerrado()),
                issue(1).labels("backend").milestone(1));

        // La que ya estaba se empareja sin cambiar su color; las demás se crean con el más parecido
        assertThat(categoriaService.allCategoriasEquipo(equipo)).extracting("nombre").containsExactlyInAnyOrder("Backend", "bug");
        assertThat(categoria("Backend").getColor()).isEqualTo(ColorCategoriaEnum.AZUL);
        assertThat(categoria("bug").getColor()).isEqualTo(ColorCategoriaEnum.ROJO);

        HitoData v1 = hito("v1");
        assertThat(v1.getDescripcion()).isEqualTo("Primera");
        assertThat(v1.getFechaLimite()).isEqualTo(LocalDate.of(2026, 12, 31));
        assertThat(v1.isCerrado()).isFalse();
        assertThat(hito("v0").isCerrado()).isTrue();
        assertThat(hitoService.findById(soloApp).getGithubMilestone()).isNull();
        assertThat(tareaDe(1).getHitoId()).isEqualTo(v1.getId());
        assertThat(tareaDe(1).getCategorias()).extracting("nombre").containsExactly("Backend");
    }

    @Test
    public void lasLabelsRenombradasRecoloreadasOBorradasEnGitHubSeTraen() {
        conecta(List.of(new LabelGitHub("11", "backend", "0062cc"), new LabelGitHub("12", "bug", "d73a4a"),
                new LabelGitHub("15", "docs", "0062cc")), List.of(), issue(1).labels("bug"));
        when(api.labels(anyString(), eq(REPO))).thenReturn(List.of(
                // Renombrada y de otro color
                new LabelGitHub("11", "api", "1e7e34"),
                // Un color un poco distinto, pero el más parecido sigue siendo el mismo
                new LabelGitHub("15", "docs", "0063cd")));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(categoriaService.allCategoriasEquipo(equipo)).extracting("nombre").containsExactlyInAnyOrder("api", "docs");
        assertThat(categoria("api").getColor()).isEqualTo(ColorCategoriaEnum.VERDE);
        assertThat(categoria("docs").getColor()).isEqualTo(ColorCategoriaEnum.AZUL);
        assertThat(tareaDe(1).getCategorias()).isEmpty();
    }

    @Test
    public void unaCategoriaNuevaCreaSuLabelLaPrimeraVezQueLaUsaUnaTareaSincronizada() {
        conecta(List.of(), List.of(), issue(1));
        Long frontend = categoriaService.nuevaCategoriaEquipo(equipo, "frontend", ColorCategoriaEnum.MORADO).getId();
        when(api.creaLabel(anyString(), eq(REPO), anyString(), anyString())).thenReturn(new LabelGitHub("20", "frontend", "6f42c1"));

        // Sin usarla, no
        sincronizacion.enviaCambios(equipo, ana);
        verify(api, never()).creaLabel(anyString(), anyString(), anyString(), anyString());

        tareaService.asignaCategorias(tareaDe(1).getId(), Set.of(frontend));
        sincronizacion.enviaCambios(equipo, ana);
        sincronizacion.enviaCambios(equipo, ana);

        verify(api, times(1)).creaLabel("tok", REPO, "frontend", "6f42c1");
    }

    @Test
    public void borrarUnaCategoriaBorraSuLabel() {
        conecta(List.of(new LabelGitHub("11", "backend", "0062cc")), List.of());

        assertThat(sincronizacion.borraLabel(equipo, "backend", ana)).isNull();

        verify(api).borraLabel("tok", REPO, "backend");
    }

    @Test
    public void losHitosNuevosOCambiadosEnLaAppCambianSuMilestone() {
        conecta(List.of(), List.of());
        when(api.creaMilestone(anyString(), eq(REPO), any())).thenReturn(milestone(3, "Beta").actualizado(LocalDateTime.now()));
        when(api.actualizaMilestone(anyString(), eq(REPO), eq(3), any())).thenReturn(milestone(3, "Beta 2")
                .actualizado(LocalDateTime.now()));

        Long beta = hitoService.nuevoHito(equipo, "Beta", "Probarla", LocalDate.of(2027, 1, 15)).getId();
        sincronizacion.enviaCambios(equipo, ana);

        ArgumentCaptor<DatosMilestone> datos = ArgumentCaptor.forClass(DatosMilestone.class);
        verify(api).creaMilestone(eq("tok"), eq(REPO), datos.capture());
        assertThat(datos.getValue().getTitulo()).isEqualTo("Beta");
        assertThat(datos.getValue().getDescripcion()).isEqualTo("Probarla");
        assertThat(datos.getValue().getFechaLimite()).isEqualTo(LocalDate.of(2027, 1, 15));
        assertThat(datos.getValue().isAbierto()).isTrue();
        assertThat(hitoService.findById(beta).getGithubMilestone()).isEqualTo(3);

        hitoService.modificaHito(beta, "Beta 2", null, null);
        hitoService.cambiaCerrado(beta, true);
        sincronizacion.enviaCambios(equipo, ana);
        sincronizacion.enviaCambios(equipo, ana);

        verify(api, times(1)).actualizaMilestone(eq("tok"), eq(REPO), eq(3), datos.capture());
        assertThat(datos.getValue().getTitulo()).isEqualTo("Beta 2");
        assertThat(datos.getValue().getFechaLimite()).isNull();
        assertThat(datos.getValue().isAbierto()).isFalse();
    }

    @Test
    public void losMilestonesCambiadosEnGitHubSeTraenYLosBorradosSeBorran() {
        conecta(List.of(), List.of(milestone(1, "v1"), milestone(2, "v0")), issue(1).milestone(2));
        when(api.milestones(anyString(), eq(REPO))).thenReturn(List.of(
                milestone(1, "Versión 1").cerrado().fechaLimite(LocalDate.of(2027, 2, 1)).actualizado(LocalDateTime.now()),
                milestone(4, "Nuevo")));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(hitoService.hitosEquipo(equipo)).extracting("nombre").containsExactlyInAnyOrder("Versión 1", "Nuevo");
        assertThat(hito("Versión 1").isCerrado()).isTrue();
        assertThat(hito("Versión 1").getFechaLimite()).isEqualTo(LocalDate.of(2027, 2, 1));
        // La tarea del hito borrado se queda sin hito
        assertThat(tareaDe(1).getHitoId()).isNull();
    }

    @Test
    public void elHitoDeUnaTareaEsElMilestoneDeSuIssue() {
        conecta(List.of(), List.of(milestone(1, "v1")), issue(1));
        Long v1 = hito("v1").getId();

        tareaService.asignaHito(tareaDe(1).getId(), v1);
        sincronizacion.enviaCambios(equipo, ana);

        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(eq("tok"), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().isConMilestone()).isTrue();
        assertThat(datos.getValue().getMilestone()).isEqualTo(1);

        // Y quitárselo en GitHub se lo quita en la app
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(issue(1).actualizada(LocalDateTime.now().plusMinutes(1))));
        sincronizacion.sincronizaEquipo(equipo);
        assertThat(tareaDe(1).getHitoId()).isNull();
    }

    @Test
    public void borrarUnHitoBorraSuMilestoneYSubirUnoDeLaAppLoCrea() {
        Long soloApp = hitoService.nuevoHito(equipo, "De antes", null, null).getId();
        conecta(List.of(), List.of(milestone(1, "v1")));
        when(api.creaMilestone(anyString(), eq(REPO), any())).thenReturn(milestone(5, "De antes").actualizado(LocalDateTime.now()));

        assertThat(sincronizacion.borraMilestone(equipo, 1, ana)).isNull();
        verify(api).borraMilestone("tok", REPO, 1);

        assertThat(sincronizacion.subeHito(soloApp, ana)).isEqualTo(5);
        assertThat(hitoService.findById(soloApp).getGithubMilestone()).isEqualTo(5);
    }

    @Test
    public void alDesconectarSeBorranLosHitosDeGitHubYLasCategoriasSeQuedan() {
        Long soloApp = hitoService.nuevoHito(equipo, "De antes", null, null).getId();
        conecta(List.of(new LabelGitHub("11", "backend", "0062cc")), List.of(milestone(1, "v1")));

        sincronizacion.desconecta(equipo, ana);

        assertThat(hitoService.hitosEquipo(equipo)).extracting("id").containsExactly(soloApp);
        assertThat(categoria("backend")).isNotNull();
    }
}
