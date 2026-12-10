package madstodolist.github;

import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.oauth.GitHubOAuth;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

// Tablero de GitHub Projects de un equipo conectado: el estado, las fechas y la prioridad de cada
// tarea son su columna y sus campos en el tablero (la API de GitHub, simulada)
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Sql(scripts = "/clean-db.sql")
public class TableroGitHubTest {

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
    static final String URL = "https://github.com/users/dueno/projects/9";
    static final LocalDateTime HACE_UNA_HORA = LocalDateTime.now().minusHours(1);

    // Campos del tablero
    static final ProyectoGitHub PROYECTO = new ProyectoGitHub("P1", "Tablero", URL, List.of(
            CampoGitHub.seleccion("ESTADO", "Status", Map.of("Backlog", "o-back", "Todo", "o-todo",
                    "In Progress", "o-prog", "Done", "o-done")),
            CampoGitHub.fecha("INICIO", "Start date"),
            CampoGitHub.fecha("FIN", "Target date"),
            CampoGitHub.fecha("OTRA", "Otra fecha"),
            CampoGitHub.seleccion("PRIORIDAD", "Priority", Map.of("P0", "o-p0", "P1", "o-p1", "P2", "o-p2"))));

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
        when(api.proyecto(anyString(), eq(URL))).thenReturn(PROYECTO);
        when(api.issue(anyString(), eq(REPO), anyInt())).thenAnswer(i -> issue(i.getArgument(2)));
        when(api.actualizaIssue(anyString(), eq(REPO), anyInt(), any())).thenAnswer(i ->
                issue(i.getArgument(2)).actualizada(LocalDateTime.now()));
        when(api.anadeAlProyecto(anyString(), eq("P1"), anyString())).thenAnswer(i -> "item-" + i.getArgument(2));
    }

    private static IssueGitHub issue(int numero) {
        return new IssueGitHub(numero, "Issue " + numero).nodo("I_" + numero)
                .creada(HACE_UNA_HORA).actualizada(HACE_UNA_HORA);
    }

    private Long conectaConTablero(IssueGitHub... issues) {
        when(api.issues(anyString(), eq(REPO), isNull())).thenReturn(List.of(issues));
        sincronizacion.conecta(equipo, REPO, ana);
        sincronizacion.ponTablero(equipo, URL, ana);
        return tareaDe(1) == null ? null : tareaDe(1).getId();
    }

    private TareaData tareaDe(int numero) {
        return tareaService.allTareasEquipo(equipo).stream()
                .filter(t -> Integer.valueOf(numero).equals(t.getGithubIssue())).findFirst().orElse(null);
    }

    private static TarjetaGitHub tarjeta(int numero, LocalDateTime actualizada) {
        return new TarjetaGitHub("item-I_" + numero, REPO, numero, actualizada);
    }

    @Test
    public void alPonerElTableroSeEmparejanSusCamposPorNombre() {
        conectaConTablero();

        TableroGitHub tablero = sincronizacion.tablero(equipo);
        assertThat(tablero.getUrl()).isEqualTo(URL);
        assertThat(tablero.getProyectoId()).isEqualTo("P1");
        assertThat(tablero.getCampoEstado()).isEqualTo("ESTADO");
        assertThat(tablero.getColumnaTodo()).isEqualTo("o-todo");
        assertThat(tablero.getColumnaProgreso()).isEqualTo("o-prog");
        assertThat(tablero.getColumnaHecha()).isEqualTo("o-done");
        assertThat(tablero.getCampoInicio()).isEqualTo("INICIO");
        assertThat(tablero.getCampoFin()).isEqualTo("FIN");
        assertThat(tablero.getCampoPrioridad()).isEqualTo("PRIORIDAD");
        assertThat(tablero.getPrioridadAlta()).isEqualTo("o-p0");
        assertThat(tablero.getPrioridadMedia()).isEqualTo("o-p1");
        assertThat(tablero.getPrioridadBaja()).isEqualTo("o-p2");
        assertThat(equipoService.recuperarEquipo(equipo).getGithubProyecto()).isEqualTo(URL);

        // Se pueden elegir otros campos
        tablero.setCampoInicio(null);
        tablero.setColumnaTodo("o-back");
        sincronizacion.eligeCampos(equipo, tablero, ana);
        assertThat(sincronizacion.tablero(equipo).getCampoInicio()).isNull();
        assertThat(sincronizacion.tablero(equipo).getColumnaTodo()).isEqualTo("o-back");
    }

    @Test
    public void elNombreDeUnaOpcionDePrioridadDiceQuePrioridadEs() {
        assertThat(SincronizacionGitHub.nombreOpcionPrioridad("P0")).isEqualTo("Alta (P0)");
        assertThat(SincronizacionGitHub.nombreOpcionPrioridad("P1")).isEqualTo("Media (P1)");
        assertThat(SincronizacionGitHub.nombreOpcionPrioridad("p2")).isEqualTo("Baja (p2)");
        assertThat(SincronizacionGitHub.nombreOpcionPrioridad("🔥 P0")).isEqualTo("Alta (🔥 P0)");
        assertThat(SincronizacionGitHub.nombreOpcionPrioridad("High")).isEqualTo("Alta (High)");
        // Si ya lo dice, o no es una prioridad conocida, se queda como está
        assertThat(SincronizacionGitHub.nombreOpcionPrioridad("Media")).isEqualTo("Media");
        assertThat(SincronizacionGitHub.nombreOpcionPrioridad("Urgente")).isEqualTo("Urgente");
    }

    @Test
    public void elTableroTieneQueSerUnaUrlDeGitHubProjectsYElEquipoEstarConectado() {
        assertThatThrownBy(() -> sincronizacion.ponTablero(equipo, URL, ana))
                .isInstanceOf(SincronizacionGitHubException.class).hasMessageContaining("repositorio");
        conectaConTablero();
        assertThatThrownBy(() -> sincronizacion.ponTablero(equipo, "https://github.com/dueno/repo", ana))
                .isInstanceOf(SincronizacionGitHubException.class).hasMessageContaining("projects");
    }

    @Test
    public void alEnviarSeMueveLaTarjetaYSeCambianSusCamposEnLugarDeLasLabels() {
        Long idTarea = conectaConTablero(issue(1));
        tareaService.cambiaEstadoTarea(idTarea, EstadoTareaEnum.IN_PROGRESS);
        tareaService.asignaPrioridad(idTarea, PrioridadTareaEnum.ALTA);
        tareaService.asignaFechas(idTarea, LocalDate.of(2026, 12, 1), null);

        List<String> avisos = sincronizacion.enviaCambios(equipo, ana);

        assertThat(avisos).isEmpty();
        verify(api).anadeAlProyecto("tok", "P1", "I_1");
        verify(api).cambiaOpcion("tok", "P1", "item-I_1", "ESTADO", "o-prog");
        verify(api).cambiaOpcion("tok", "P1", "item-I_1", "PRIORIDAD", "o-p0");
        verify(api).cambiaFecha("tok", "P1", "item-I_1", "INICIO", LocalDate.of(2026, 12, 1));
        verify(api).cambiaFecha("tok", "P1", "item-I_1", "FIN", null);
        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(eq("tok"), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().getLabels()).noneMatch(l -> l.equals("en progreso") || l.startsWith("prioridad"));

        // La tarjeta ya está en el tablero: no se vuelve a añadir
        tareaService.cambiaEstadoTarea(idTarea, EstadoTareaEnum.TODO);
        sincronizacion.enviaCambios(equipo, ana);
        verify(api, times(1)).anadeAlProyecto(anyString(), anyString(), anyString());
        verify(api).cambiaOpcion("tok", "P1", "item-I_1", "ESTADO", "o-todo");
    }

    @Test
    public void alSincronizarSeLeenLaColumnaLasFechasYLaPrioridadDeLasTarjetas() {
        Long idTarea = conectaConTablero(issue(1), issue(2));
        when(api.tarjetas(anyString(), eq("P1"))).thenReturn(List.of(
                tarjeta(1, LocalDateTime.now()).opcion("ESTADO", "o-prog").opcion("PRIORIDAD", "o-p2")
                        .fecha("INICIO", LocalDate.of(2026, 12, 1)).fecha("FIN", LocalDate.of(2026, 12, 20)),
                // La de otra issue sin columna: Por hacer; con una opción de prioridad desconocida, se queda la suya
                // (ninguna: la issue no tenía prioridad)
                tarjeta(2, LocalDateTime.now()).opcion("PRIORIDAD", "o-rara"),
                // De otro repositorio: se ignora
                new TarjetaGitHub("item-x", "otro/repo", 1, LocalDateTime.now()).opcion("ESTADO", "o-done")));

        sincronizacion.sincronizaEquipo(equipo);

        TareaData tarea = tareaService.findById(idTarea);
        assertThat(tarea.getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
        assertThat(tarea.getPrioridad()).isEqualTo(PrioridadTareaEnum.BAJA);
        assertThat(tarea.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tarea.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 20));
        assertThat(tareaDe(2).getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(tareaDe(2).getPrioridad()).isNull();
        // Ya tienen su tarjeta: no se añaden
        verify(api, never()).anadeAlProyecto(anyString(), anyString(), anyString());
    }

    @Test
    public void quitarLaPrioridadDeLaTarjetaDejaLaTareaSinPrioridad() {
        Long idTarea = conectaConTablero(issue(1));
        when(api.tarjetas(anyString(), eq("P1"))).thenReturn(List.of(
                tarjeta(1, LocalDateTime.now()).opcion("PRIORIDAD", "o-p2")));
        sincronizacion.sincronizaEquipo(equipo);
        assertThat(tareaService.findById(idTarea).getPrioridad()).isEqualTo(PrioridadTareaEnum.BAJA);

        // Después, en GitHub se le quita la prioridad a la tarjeta
        when(api.tarjetas(anyString(), eq("P1"))).thenReturn(List.of(tarjeta(1, LocalDateTime.now().plusMinutes(1))));
        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaService.findById(idTarea).getPrioridad()).isNull();
    }

    @Test
    public void unaTareaSinPrioridadVaciaLaPrioridadDeSuTarjetaEnLugarDePonerP1() {
        Long idTarea = conectaConTablero(issue(1));

        tareaService.modificaTarea(idTarea, "Otro título");
        List<String> avisos = sincronizacion.enviaCambios(equipo, ana);

        assertThat(avisos).isEmpty();
        verify(api).cambiaOpcion("tok", "P1", "item-I_1", "PRIORIDAD", null);
        verify(api, never()).cambiaOpcion(anyString(), anyString(), anyString(), eq("PRIORIDAD"), eq("o-p1"));
    }

    @Test
    public void moverLaTarjetaAHechaCierraLaIssue() {
        Long idTarea = conectaConTablero(issue(1));
        when(api.tarjetas(anyString(), eq("P1"))).thenReturn(List.of(
                tarjeta(1, LocalDateTime.now()).opcion("ESTADO", "o-done")));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaService.findById(idTarea).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(eq("tok"), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().getAbierta()).isFalse();
    }

    @Test
    public void siLaIssueEstaCerradaMandaLaIssueAunqueLaTarjetaDigaOtraCosa() {
        Long idTarea = conectaConTablero(issue(1).cerrada("completed", LocalDateTime.now().minusDays(1)));
        when(api.tarjetas(anyString(), eq("P1"))).thenReturn(List.of(
                tarjeta(1, LocalDateTime.now()).opcion("ESTADO", "o-prog")));

        sincronizacion.sincronizaEquipo(equipo);

        assertThat(tareaService.findById(idTarea).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        verify(api, never()).actualizaIssue(anyString(), anyString(), anyInt(), any());
    }

    @Test
    public void sinPermisoEnElTableroSeAvisaYLaIssueSeCambiaIgual() {
        Long idTarea = conectaConTablero(issue(1));
        when(api.anadeAlProyecto(anyString(), anyString(), anyString()))
                .thenThrow(new GitHubApiException("sin permiso"));

        tareaService.modificaTarea(idTarea, "Otro título");
        List<String> avisos = sincronizacion.enviaCambios(equipo, ana);

        assertThat(avisos).anyMatch(a -> a.contains("No se ha podido mover la tarjeta del tablero"));
        verify(api).actualizaIssue(eq("tok"), eq(REPO), eq(1), any());
        assertThat(tareaService.findById(idTarea).isGithubPendiente()).isFalse();
    }

    @Test
    public void alQuitarElTableroSeVuelveALasLabels() {
        Long idTarea = conectaConTablero(issue(1));
        sincronizacion.quitaTablero(equipo, ana);
        assertThat(equipoService.recuperarEquipo(equipo).getGithubProyecto()).isNull();

        tareaService.cambiaEstadoTarea(idTarea, EstadoTareaEnum.IN_PROGRESS);
        tareaService.asignaPrioridad(idTarea, PrioridadTareaEnum.MEDIA);
        sincronizacion.enviaCambios(equipo, ana);

        ArgumentCaptor<DatosIssue> datos = ArgumentCaptor.forClass(DatosIssue.class);
        verify(api).actualizaIssue(eq("tok"), eq(REPO), eq(1), datos.capture());
        assertThat(datos.getValue().getLabels()).contains("en progreso", "prioridad: media");
        verify(api, never()).cambiaOpcion(anyString(), anyString(), anyString(), anyString(), anyString());
    }
}
