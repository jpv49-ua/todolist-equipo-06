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

// Sincronización de las tareas de un equipo con las issues de un repositorio de GitHub
// (la API de GitHub, simulada)
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Sql(scripts = "/clean-db.sql")
public class SincronizacionGitHubTest {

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
    JdbcTemplate jdbc;

    @MockBean
    GitHubApi api;

    @MockBean
    GitHubOAuth gitHubOAuth;

    Long ana, luis, eva, equipo;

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
        luis = usuario("luis@ua", "Luis", "luis-gh");
        eva = usuario("eva@ua", "Eva", null);
        EquipoData datos = equipoService.crearEquipo("Desarrollo", ana);
        equipo = datos.getId();
        equipoService.añadirUsuarioAEquipo(equipo, luis);
        equipoService.añadirUsuarioAEquipo(equipo, eva);
        when(api.repositorio(anyString(), eq(REPO))).thenReturn(new RepoGitHub(REPO, true, true));
    }

    private static IssueGitHub issue(int numero, String titulo) {
        return new IssueGitHub(numero, titulo).autor("luis-gh")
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

    private static Set<String> nombres(TareaData tarea) {
        return tarea.getCategorias().stream().map(c -> c.getNombre()).collect(Collectors.toSet());
    }

    @Test
    public void paraConectarHayQueSerMiembroTenerGitHubVinculadoYPermisoDeEscritura() {
        Long otro = usuario("otro@ua", "Otro", "otro-gh");
        assertThatThrownBy(() -> sincronizacion.conecta(equipo, REPO, otro))
                .isInstanceOf(SincronizacionGitHubException.class).hasMessageContaining("miembro");
        assertThatThrownBy(() -> sincronizacion.conecta(equipo, REPO, eva))
                .isInstanceOf(SincronizacionGitHubException.class).hasMessageContaining("Vincula");

        when(api.repositorio(anyString(), eq("dueno/solo-lectura"))).thenReturn(new RepoGitHub("dueno/solo-lectura", true, false));
        assertThatThrownBy(() -> sincronizacion.conecta(equipo, "dueno/solo-lectura", ana))
                .isInstanceOf(SincronizacionGitHubException.class).hasMessageContaining("permiso de escritura");

        when(api.repositorio(anyString(), eq("dueno/privado"))).thenReturn(new RepoGitHub("dueno/privado", false, true));
        assertThatThrownBy(() -> sincronizacion.conecta(equipo, "dueno/privado", ana))
                .isInstanceOf(SincronizacionGitHubException.class).hasMessageContaining("públicos");

        assertThatThrownBy(() -> sincronizacion.conecta(equipo, "esto no es un repo", ana))
                .isInstanceOf(SincronizacionGitHubException.class).hasMessageContaining("dueño/nombre");

        assertThat(equipoService.recuperarEquipo(equipo).getGithubRepo()).isNull();
    }

    @Test
    public void unRepositorioSoloPuedeEstarEnUnEquipo() {
        conectaCon();
        assertThat(equipoService.recuperarEquipo(equipo).getGithubRepo()).isEqualTo(REPO);

        Long otroEquipo = equipoService.crearEquipo("Otro", luis).getId();
        assertThatThrownBy(() -> sincronizacion.conecta(otroEquipo, "DUENO/REPO", luis))
                .isInstanceOf(SincronizacionGitHubException.class).hasMessageContaining("ya está conectado");
        // Y uno conectado no se vuelve a conectar sin desconectar antes
        assertThatThrownBy(() -> sincronizacion.conecta(equipo, REPO, ana))
                .isInstanceOf(SincronizacionGitHubException.class);
    }

    @Test
    public void alConectarSeImportanLasAbiertasYLasCerradasHaceMenosDe30Dias() {
        Long soloApp = tareaService.nuevaTareaEquipo(equipo, (Long) null, "Tarea de antes", ana).getId();
        LocalDateTime creada = LocalDateTime.of(2026, 1, 15, 10, 30);

        conectaCon(
                issue(1, "Crear la API").cuerpo("Con **Markdown**").autor("luis-gh").creada(creada)
                        .assignees("ana-gh", "ajeno").labels("backend", "destacada", "en progreso", "prioridad: alta"),
                issue(2, "Hecha hace poco").cerrada("completed", LocalDateTime.now().minusDays(5)),
                issue(3, "Hecha hace mucho").cerrada("completed", LocalDateTime.now().minusDays(40)),
                issue(4, "Descartada").cerrada("not_planned", LocalDateTime.now().minusDays(2)).autor("sin-cuenta"));

        List<TareaData> tareas = tareaService.allTareasEquipo(equipo);
        assertThat(tareas).hasSize(4);
        assertThat(tareaService.findById(soloApp).getGithubIssue()).isNull();

        TareaData primera = tareaDeIssue(1);
        assertThat(primera.getTitulo()).isEqualTo("Crear la API");
        assertThat(primera.getDescripcion()).isEqualTo("Con **Markdown**");
        assertThat(primera.getResponsableIds()).containsExactly(ana);
        assertThat(nombres(primera)).containsExactly("backend");
        assertThat(primera.isDestacada()).isTrue();
        assertThat(primera.getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
        assertThat(primera.getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
        assertThat(primera.getCreadaPorId()).isEqualTo(luis);
        assertThat(primera.getCreadaEn()).isEqualTo(creada);
        // La categoría nueva es del equipo
        assertThat(categoriaService.allCategoriasEquipo(equipo)).extracting("nombre").containsExactly("backend");

        assertThat(tareaDeIssue(2).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        // Sin label de prioridad: sin prioridad
        assertThat(tareaDeIssue(2).getPrioridad()).isNull();
        assertThat(tareaDeIssue(3)).isNull();
        assertThat(tareaDeIssue(4).getEstado()).isEqualTo(EstadoTareaEnum.DESCARTADA);
        assertThat(tareaDeIssue(4).getCreadaPorId()).isNull();
        assertThat(tareaDeIssue(4).getGithubAutor()).isEqualTo("sin-cuenta");

        // Lo importado no se vuelve a enviar
        assertThat(sincronizacion.enviaCambios(equipo, ana)).isEmpty();
        verify(api, never()).actualizaIssue(anyString(), anyString(), anyInt(), any());
        verify(api, never()).creaIssue(anyString(), anyString(), any());
    }

    @Test
    public void alSincronizarSeTraenLosCambiosYLasIssuesNuevas() {
        conectaCon(issue(1, "Crear la API"));
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(
                issue(1, "Crear la API REST").assignees("luis-gh").cerrada("completed", LocalDateTime.now())
                        .actualizada(LocalDateTime.now()),
                issue(5, "Nueva en GitHub"),
                // Cerrada sin hacer y que no estaba en la app: no se importa
                issue(6, "Descartada en GitHub").cerrada("not_planned", LocalDateTime.now())));

        sincronizacion.sincronizaEquipo(equipo);

        TareaData primera = tareaDeIssue(1);
        assertThat(primera.getTitulo()).isEqualTo("Crear la API REST");
        assertThat(primera.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(primera.getResponsableIds()).containsExactly(luis);
        assertThat(tareaDeIssue(5)).isNotNull();
        assertThat(tareaDeIssue(6)).isNull();
        assertThat(equipoService.recuperarEquipo(equipo).getGithubSincronizadoEn()).isNotNull();
    }

    @Test
    public void unaIssueCerradaSinHacerPasaADescartadaSinBorrarse() {
        conectaCon(issue(1, "Crear la API"));
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(
                issue(1, "Crear la API").cerrada("not_planned", LocalDateTime.now()).actualizada(LocalDateTime.now())));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaDeIssue(1).getEstado()).isEqualTo(EstadoTareaEnum.DESCARTADA);
    }

    @Test
    public void alEnviarSeMandanLosCamposConElTokenDeQuienCambiaYSeConservanLosAssigneesAjenos() {
        conectaCon(issue(1, "Crear la API").assignees("ana-gh", "ajeno").labels("backend", "prioridad: alta"));
        Long idTarea = tareaDeIssue(1).getId();
        when(api.issue(anyString(), eq(REPO), eq(1))).thenReturn(
                issue(1, "Crear la API").assignees("ana-gh", "ajeno").labels("backend", "prioridad: alta", "externa"));
        when(api.actualizaIssue(anyString(), eq(REPO), eq(1), any())).thenReturn(issue(1, "Crear la API REST")
                .actualizada(LocalDateTime.now()));

        tareaService.modificaTareaEquipo(idTarea, "Crear la API REST", List.of(luis));
        tareaService.cambiaEstadoTarea(idTarea, EstadoTareaEnum.IN_PROGRESS);
        tareaService.asignaDescripcion(idTarea, "Detalles");
        List<String> avisos = sincronizacion.enviaCambios(equipo, luis);

        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(eq("tok-luis-gh"), eq(REPO), eq(1), datos.capture());
        assertThat(avisos).isEmpty();
        assertThat(datos.getValue().getTitulo()).isEqualTo("Crear la API REST");
        assertThat(datos.getValue().getCuerpo()).isEqualTo("Detalles");
        assertThat(datos.getValue().getAbierta()).isTrue();
        assertThat(datos.getValue().getAssignees()).containsExactlyInAnyOrder("luis-gh", "ajeno");
        assertThat(datos.getValue().getLabels()).containsExactlyInAnyOrder("backend", "en progreso", "prioridad: alta", "externa");

        // Sin más cambios no se vuelve a enviar
        assertThat(sincronizacion.enviaCambios(equipo, luis)).isEmpty();
        verify(api, times(1)).actualizaIssue(anyString(), anyString(), anyInt(), any());
    }

    @Test
    public void unaIssueSinPrioridadSeQuedaSinPrioridadAlEnviarla() {
        conectaCon(issue(1, "Crear la API").labels("backend"));
        Long idTarea = tareaDeIssue(1).getId();
        assertThat(tareaDeIssue(1).getPrioridad()).isNull();
        when(api.issue(anyString(), eq(REPO), eq(1))).thenReturn(issue(1, "Crear la API").labels("backend"));
        when(api.actualizaIssue(anyString(), eq(REPO), eq(1), any())).thenReturn(issue(1, "Crear la API REST")
                .labels("backend").actualizada(LocalDateTime.now()));

        tareaService.modificaTarea(idTarea, "Crear la API REST");
        List<String> avisos = sincronizacion.enviaCambios(equipo, ana);

        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(anyString(), eq(REPO), eq(1), datos.capture());
        assertThat(avisos).isEmpty();
        assertThat(datos.getValue().getLabels()).containsExactly("backend");
        assertThat(tareaDeIssue(1).getPrioridad()).isNull();
    }

    @Test
    public void unaTareaHechaODescartadaCierraLaIssue() {
        conectaCon(issue(1, "Crear la API"), issue(2, "Otra"));
        when(api.issue(anyString(), eq(REPO), anyInt())).thenAnswer(i -> issue(i.getArgument(2), "x"));
        when(api.actualizaIssue(anyString(), eq(REPO), anyInt(), any())).thenAnswer(i ->
                issue(i.getArgument(2), "x").actualizada(LocalDateTime.now()));

        tareaService.cambiaEstadoTarea(tareaDeIssue(1).getId(), EstadoTareaEnum.DONE);
        tareaService.cambiaEstadoTarea(tareaDeIssue(2).getId(), EstadoTareaEnum.DESCARTADA);
        sincronizacion.enviaCambios(equipo, ana);

        ArgumentCaptor<DatosIssue> uno = ArgumentCaptor.forClass(DatosIssue.class);
        ArgumentCaptor<DatosIssue> dos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(anyString(), eq(REPO), eq(1), uno.capture());
        verify(api).actualizaIssue(anyString(), eq(REPO), eq(2), dos.capture());
        assertThat(uno.getValue().getAbierta()).isFalse();
        assertThat(uno.getValue().getMotivoCierre()).isEqualTo("completed");
        assertThat(dos.getValue().getAbierta()).isFalse();
        assertThat(dos.getValue().getMotivoCierre()).isEqualTo("not_planned");
    }

    @Test
    public void unaTareaNuevaDelEquipoConectadoCreaSuIssueYAvisaDeLosResponsablesSinGitHub() {
        conectaCon();
        when(api.creaIssue(anyString(), eq(REPO), any())).thenReturn(issue(7, "Nueva").actualizada(LocalDateTime.now()));

        Long idTarea = tareaService.nuevaTareaEquipo(equipo, List.of(ana, eva), "Nueva", ana).getId();
        List<String> avisos = sincronizacion.enviaCambios(equipo, ana);

        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).creaIssue(eq("tok-ana-gh"), eq(REPO), datos.capture());
        assertThat(datos.getValue().getTitulo()).isEqualTo("Nueva");
        assertThat(datos.getValue().getAssignees()).containsExactly("ana-gh");
        assertThat(tareaService.findById(idTarea).getGithubIssue()).isEqualTo(7);
        assertThat(avisos).anyMatch(a -> a.contains("Eva no tiene su GitHub vinculado"));
    }

    @Test
    public void siFallaElEnvioQuedaPendienteYSeReintentaConElTokenDeQuienLoCambio() {
        conectaCon();
        when(api.creaIssue(anyString(), eq(REPO), any()))
                .thenThrow(new GitHubApiException("GitHub no responde"))
                .thenReturn(issue(8, "Nueva").actualizada(LocalDateTime.now()));

        Long idTarea = tareaService.nuevaTareaEquipo(equipo, List.of(), "Nueva", luis).getId();
        assertThat(sincronizacion.enviaCambios(equipo, luis)).anyMatch(a -> a.contains("No se ha podido enviar"));
        assertThat(tareaService.findById(idTarea).isGithubPendiente()).isTrue();

        sincronizacion.sincronizaEquipo(equipo);

        verify(api, times(2)).creaIssue(eq("tok-luis-gh"), eq(REPO), any());
        assertThat(tareaService.findById(idTarea).getGithubIssue()).isEqualTo(8);
        assertThat(tareaService.findById(idTarea).isGithubPendiente()).isFalse();
    }

    @Test
    public void siLaTareaSeCambioEnLaAppDespuesQueEnGitHubGanaLaApp() {
        conectaCon(issue(1, "Crear la API"));
        Long idTarea = tareaDeIssue(1).getId();
        when(api.issue(anyString(), eq(REPO), eq(1))).thenThrow(new GitHubApiException("GitHub no responde"));
        tareaService.modificaTarea(idTarea, "Cambiada en la app");
        sincronizacion.enviaCambios(equipo, ana);
        assertThat(tareaService.findById(idTarea).isGithubPendiente()).isTrue();

        // En GitHub se cambió antes que en la app
        IssueGitHub remota = issue(1, "Cambiada en GitHub").actualizada(LocalDateTime.now().minusMinutes(30));
        reset(api);
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(remota));
        when(api.issue(anyString(), eq(REPO), eq(1))).thenReturn(remota);
        when(api.actualizaIssue(anyString(), eq(REPO), eq(1), any())).thenReturn(
                issue(1, "Cambiada en la app").actualizada(LocalDateTime.now()));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaService.findById(idTarea).getTitulo()).isEqualTo("Cambiada en la app");
        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(eq("tok-ana-gh"), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().getTitulo()).isEqualTo("Cambiada en la app");
        assertThat(tareaService.findById(idTarea).isGithubPendiente()).isFalse();
    }

    @Test
    public void siLaIssueSeCambioEnGitHubDespuesQueEnLaAppGanaGitHub() {
        conectaCon(issue(1, "Crear la API"));
        Long idTarea = tareaDeIssue(1).getId();
        when(api.issue(anyString(), eq(REPO), eq(1))).thenThrow(new GitHubApiException("GitHub no responde"));
        tareaService.modificaTarea(idTarea, "Cambiada en la app");
        sincronizacion.enviaCambios(equipo, ana);

        reset(api);
        when(api.issues(anyString(), eq(REPO), notNull())).thenReturn(List.of(
                issue(1, "Cambiada en GitHub").actualizada(LocalDateTime.now().plusMinutes(1))));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaService.findById(idTarea).getTitulo()).isEqualTo("Cambiada en GitHub");
        assertThat(tareaService.findById(idTarea).isGithubPendiente()).isFalse();
        verify(api, never()).actualizaIssue(anyString(), anyString(), anyInt(), any());
    }

    @Test
    public void borrarCierraLaIssueSinHacerYDeshacerLaReabre() {
        conectaCon(issue(1, "Crear la API"));
        Long idTarea = tareaDeIssue(1).getId();
        when(api.actualizaIssue(anyString(), eq(REPO), eq(1), any())).thenReturn(issue(1, "Crear la API")
                .actualizada(LocalDateTime.now()));

        TareaData copia = tareaService.borraTarea(idTarea);
        assertThat(copia.getGithubIssue()).isEqualTo(1);
        sincronizacion.cierraIssueBorrada(equipo, 1, ana);

        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(eq("tok-ana-gh"), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().getAbierta()).isFalse();
        assertThat(datos.getValue().getMotivoCierre()).isEqualTo("not_planned");

        when(api.issue(anyString(), eq(REPO), eq(1))).thenReturn(issue(1, "Crear la API")
                .cerrada("not_planned", LocalDateTime.now().minusSeconds(5)).actualizada(LocalDateTime.now().minusSeconds(5)));
        TareaData recuperada = tareaService.restauraTarea(copia);
        assertThat(recuperada.getGithubIssue()).isEqualTo(1);
        sincronizacion.enviaCambios(equipo, ana);

        verify(api, times(2)).actualizaIssue(eq("tok-ana-gh"), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().getAbierta()).isTrue();
    }

    @Test
    public void subirUnaTareaDeLaAppYDesconectar() {
        Long subida = tareaService.nuevaTareaEquipo(equipo, (Long) null, "Subir esta", ana).getId();
        Long soloApp = tareaService.nuevaTareaEquipo(equipo, (Long) null, "Esta se queda", ana).getId();
        conectaCon(issue(1, "Crear la API").labels("backend"));
        when(api.creaIssue(anyString(), eq(REPO), any())).thenReturn(issue(9, "Subir esta").actualizada(LocalDateTime.now()));

        sincronizacion.subeTarea(subida, luis);

        verify(api).creaIssue(eq("tok-luis-gh"), eq(REPO), any());
        assertThat(tareaService.findById(subida).getGithubIssue()).isEqualTo(9);
        assertThat(sincronizacion.tareasSincronizadas(equipo)).isEqualTo(2);

        sincronizacion.desconecta(equipo, luis);

        assertThat(tareaService.allTareasEquipo(equipo)).extracting("id").containsExactly(soloApp);
        assertThat(equipoService.recuperarEquipo(equipo).getGithubRepo()).isNull();
        // Las categorías se quedan
        assertThat(categoriaService.allCategoriasEquipo(equipo)).extracting("nombre").containsExactly("backend");
    }

    @Test
    public void sinGitHubVinculadoNoSePuedenCambiarLasTareasSincronizadas() {
        Long soloApp = tareaService.nuevaTareaEquipo(equipo, (Long) null, "De antes", ana).getId();
        conectaCon(issue(1, "Crear la API"));
        Long sincronizada = tareaDeIssue(1).getId();

        assertThat(sincronizacion.puedeCambiar(sincronizada, ana)).isTrue();
        assertThat(sincronizacion.puedeCambiar(sincronizada, eva)).isFalse();
        assertThat(sincronizacion.puedeCambiar(soloApp, eva)).isTrue();
        // Las tareas nuevas de un equipo conectado van a GitHub
        assertThat(sincronizacion.puedeCrear(equipo, eva)).isFalse();
        assertThat(sincronizacion.puedeCrear(equipo, ana)).isTrue();
    }
}
