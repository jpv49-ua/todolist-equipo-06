package madstodolist.github;

import madstodolist.model.*;
import madstodolist.repository.CategoriaRepository;
import madstodolist.repository.EquipoRepository;
import madstodolist.repository.HitoRepository;
import madstodolist.repository.TareaRepository;
import madstodolist.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

// Sincronización de las tareas de un equipo con las issues de un repositorio público de GitHub,
// en los dos sentidos:
// - Cada cambio en la app se envía con el token de quien lo hace (enviaCambios), para que en
//   GitHub salga a su nombre. Si falla, la tarea queda pendiente y se reintenta.
// - Los cambios hechos en GitHub se traen al abrir el equipo, cada 5 minutos y con «Sincronizar
//   ahora» (sincronizaEquipo), con el token de cualquier miembro vinculado.
// - Si una tarea ha cambiado en los dos lados, gana el cambio más reciente.
//
// Correspondencia: título ↔ title, descripción ↔ body, responsables ↔ assignees (por usuario de
// GitHub), categorías ↔ labels, destacada ↔ label «destacada», prioridad ↔ label «prioridad: …»,
// En progreso ↔ abierta con label «en progreso», Hecha ↔ cerrada (completed) y Descartada ↔
// cerrada (not planned). Los assignees y labels que no son del equipo se conservan en GitHub.
@Service
public class SincronizacionGitHub {

    private static final Logger logger = LoggerFactory.getLogger(SincronizacionGitHub.class);

    static final String LABEL_DESTACADA = "destacada";
    static final String LABEL_EN_PROGRESO = "en progreso";
    static final String PREFIJO_PRIORIDAD = "prioridad: ";
    static final String COMPLETADA = "completed";
    static final String SIN_HACER = "not_planned";

    // Al conectar se importan las abiertas y las cerradas en estos últimos días
    static final int DIAS_CERRADAS = 30;
    // Al abrir el equipo solo se sincroniza si hace más de esto de la última vez
    static final int SEGUNDOS_ENTRE_SINCRONIZACIONES = 60;

    private static final Pattern NOMBRE_REPO = Pattern.compile("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+");
    private static final int MAX_TITULO = 255;

    @Autowired
    private EquipoRepository equipoRepository;
    @Autowired
    private TareaRepository tareaRepository;
    @Autowired
    private UsuarioRepository usuarioRepository;
    @Autowired
    private CategoriaRepository categoriaRepository;
    @Autowired
    private HitoRepository hitoRepository;
    @Autowired
    private TokensGitHub tokensGitHub;
    @Autowired
    private GitHubApi api;

    private final TransactionTemplate transaccion;

    // Un equipo no se sincroniza dos veces a la vez
    private final Map<Long, ReentrantLock> candados = new ConcurrentHashMap<>();

    public SincronizacionGitHub(PlatformTransactionManager transactionManager) {
        this.transaccion = new TransactionTemplate(transactionManager);
    }

    public boolean estaActivo() {
        return tokensGitHub.estaActivo();
    }

    // --- Permisos ---

    // Un usuario sin GitHub vinculado no puede cambiar las tareas sincronizadas (sí las que solo
    // están en la app)
    public boolean puedeCambiar(Long idTarea, Long idUsuario) {
        return transaccion.execute(s -> {
            Tarea tarea = tareaRepository.findById(idTarea).orElse(null);
            if (tarea == null || tarea.getEquipo() == null || tarea.getEquipo().getGithubRepo() == null
                    || tarea.getGithubIssue() == null) {
                return true;
            }
            return tokensGitHub.estaVinculado(idUsuario);
        });
    }

    // Ni crear tareas en un equipo conectado (cada una crea su issue)
    public boolean puedeCrear(Long idEquipo, Long idUsuario) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        return equipo == null || equipo.getGithubRepo() == null || tokensGitHub.estaVinculado(idUsuario);
    }

    // Número de la issue de la tarea (null: no está en GitHub)
    public Integer issueDeTarea(Long idTarea) {
        return tareaRepository.findById(idTarea).map(Tarea::getGithubIssue).orElse(null);
    }

    public boolean estaConectado(Long idEquipo) {
        return equipoRepository.findById(idEquipo).map(e -> e.getGithubRepo() != null).orElse(false);
    }

    // --- Conectar y desconectar ---

    // Repositorios públicos del usuario en los que puede escribir, para elegir uno al conectar
    public List<RepoGitHub> reposDelUsuario(Long idUsuario) {
        String token = tokensGitHub.token(idUsuario).orElseThrow(() ->
                new SincronizacionGitHubException("Vincula tu cuenta de GitHub en Cuenta para conectar el equipo"));
        try {
            return api.reposConEscritura(token);
        } catch (GitHubApiException e) {
            throw new SincronizacionGitHubException(e.getMessage());
        }
    }

    // Conecta el equipo al repositorio e importa sus issues abiertas y las cerradas hace menos de
    // 30 días. Hace falta ser miembro, tener GitHub vinculado y permiso de escritura en el
    // repositorio, que tiene que ser público y no estar ya en otro equipo.
    public void conecta(Long idEquipo, String repo, Long idUsuario) {
        String nombre = normaliza(repo);
        conCandado(idEquipo, () -> {
            Equipo equipo = equipo(idEquipo);
            Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
            if (usuario == null || !equipo.getUsuarios().contains(usuario)) {
                throw new SincronizacionGitHubException("Solo los miembros del equipo pueden conectarlo a GitHub");
            }
            if (equipo.getGithubRepo() != null) {
                throw new SincronizacionGitHubException("El equipo ya está conectado a " + equipo.getGithubRepo()
                        + ". Desconéctalo antes");
            }
            String token = tokensGitHub.token(idUsuario).orElseThrow(() ->
                    new SincronizacionGitHubException("Vincula tu cuenta de GitHub en Cuenta para conectar el equipo"));
            compruebaLibre(nombre);
            RepoGitHub datos;
            List<IssueGitHub> issues;
            try {
                datos = api.repositorio(token, nombre);
                if (datos == null) {
                    throw new SincronizacionGitHubException("GitHub no encuentra el repositorio " + nombre);
                }
                if (!datos.isPublico()) {
                    throw new SincronizacionGitHubException("Solo se pueden conectar repositorios públicos");
                }
                if (!datos.isPuedeEscribir()) {
                    throw new SincronizacionGitHubException("No tienes permiso de escritura en " + datos.getNombreCompleto());
                }
                compruebaLibre(datos.getNombreCompleto());
                issues = api.issues(token, datos.getNombreCompleto(), null);
            } catch (GitHubApiException e) {
                throw new SincronizacionGitHubException(e.getMessage());
            }

            LocalDateTime ahora = LocalDateTime.now();
            equipo.setGithubRepo(datos.getNombreCompleto());
            equipo.setGithubSincronizadoEn(ahora);
            // Antes que las issues, para que sus labels y milestones ya tengan su categoría y su hito
            try {
                leeLabels(equipo, token);
                leeMilestones(equipo, token);
            } catch (GitHubApiException e) {
                throw new SincronizacionGitHubException(e.getMessage());
            }
            LocalDateTime limite = ahora.minusDays(DIAS_CERRADAS);
            issues.stream()
                    .filter(i -> i.isAbierta() || (i.getCerradaEn() != null && i.getCerradaEn().isAfter(limite)))
                    .sorted(Comparator.comparingInt(IssueGitHub::getNumero))
                    .forEach(i -> importa(equipo, i, token));
            equipoRepository.save(equipo);
            logger.info("Equipo {} conectado a {} ({} issues)", idEquipo, datos.getNombreCompleto(), issues.size());
            return null;
        });
    }

    // «dueño/nombre», aunque se escriba la dirección del repositorio
    static String normaliza(String repo) {
        String nombre = repo == null ? "" : repo.trim()
                .replaceFirst("^https?://(www\\.)?github\\.com/", "")
                .replaceFirst("\\.git$", "")
                .replaceFirst("/+$", "");
        if (!NOMBRE_REPO.matcher(nombre).matches()) {
            throw new SincronizacionGitHubException("Escribe el repositorio como dueño/nombre, p.ej. jpv49-ua/todolist-equipo-06");
        }
        return nombre;
    }

    private void compruebaLibre(String nombre) {
        equipoRepository.findByGithubRepoIgnoreCase(nombre).ifPresent(otro -> {
            throw new SincronizacionGitHubException("El repositorio " + otro.getGithubRepo()
                    + " ya está conectado al equipo " + otro.getNombre());
        });
    }

    // Tareas que se borrarán al desconectar
    public int tareasSincronizadas(Long idEquipo) {
        return tareaRepository.findByEquipoIdAndGithubIssueIsNotNull(idEquipo).size();
    }

    // Desconecta el equipo: se borran las tareas que están en GitHub (en GitHub no se toca nada) y
    // se quedan las que solo estaban en la app y las categorías
    public void desconecta(Long idEquipo, Long idUsuario) {
        conCandado(idEquipo, () -> {
            Equipo equipo = equipo(idEquipo);
            if (usuarioRepository.findById(idUsuario).filter(equipo.getUsuarios()::contains).isEmpty()) {
                throw new SincronizacionGitHubException("Solo los miembros del equipo pueden desconectarlo de GitHub");
            }
            for (Tarea tarea : tareaRepository.findByEquipoIdOrderByIdAsc(idEquipo)) {
                if (tarea.getGithubIssue() != null) {
                    tareaRepository.delete(tarea);
                } else if (tarea.isGithubPendiente()) {
                    tarea.setGithubPendiente(false);
                    tarea.setGithubPendienteUsuario(null);
                }
            }
            for (Hito hito : hitoRepository.findByEquipoId(idEquipo)) {
                if (hito.getGithubMilestone() != null) {
                    tareaRepository.findByHitoId(hito.getId()).forEach(t -> t.setHito(null));
                    hitoRepository.delete(hito);
                } else {
                    hito.setGithubPendiente(false);
                }
            }
            for (Categoria categoria : categoriaRepository.findByEquipoIdOrderByNombreAsc(idEquipo)) {
                categoria.setGithubLabelId(null);
                categoria.setGithubLabelNombre(null);
                categoria.setGithubLabelColor(null);
            }
            logger.info("Equipo {} desconectado de {}", idEquipo, equipo.getGithubRepo());
            equipo.setGithubRepo(null);
            equipo.setGithubSincronizadoEn(null);
            equipo.setTableroGitHub(null);
            equipoRepository.save(equipo);
            return null;
        });
    }

    // --- Enviar cambios a GitHub ---

    // Envía las tareas del equipo que han cambiado en la app (y crea las issues de las nuevas),
    // con el token de quien las ha cambiado. Devuelve los avisos para el usuario.
    public List<String> enviaCambios(Long idEquipo, Long idUsuario) {
        return conCandado(idEquipo, () -> {
            List<String> avisos = new ArrayList<>();
            Equipo equipo = equipo(idEquipo);
            if (equipo.getGithubRepo() != null) {
                enviaHitos(equipo, idUsuario, avisos);
                creaLabelsUsadas(equipo, idUsuario, avisos);
                for (Tarea tarea : tareaRepository.findByEquipoIdOrderByIdAsc(idEquipo)) {
                    envia(tarea, idUsuario, avisos);
                }
            }
            return avisos;
        });
    }

    // «Subir a GitHub» una tarea que solo estaba en la app: crea su issue. Devuelve su número.
    public int subeTarea(Long idTarea, Long idUsuario) {
        Tarea buscada = tareaRepository.findById(idTarea)
                .orElseThrow(() -> new SincronizacionGitHubException("No existe la tarea " + idTarea));
        if (buscada.getEquipo() == null || buscada.getEquipo().getGithubRepo() == null) {
            throw new SincronizacionGitHubException("El equipo de la tarea no está conectado a GitHub");
        }
        return conCandado(buscada.getEquipo().getId(), () -> {
            Tarea tarea = tareaRepository.findById(idTarea).orElseThrow();
            if (tarea.getGithubIssue() != null) {
                return tarea.getGithubIssue();
            }
            Usuario usuario = usuarioRepository.findById(idUsuario).orElse(null);
            if (!tokensGitHub.estaVinculado(idUsuario)) {
                throw new SincronizacionGitHubException("Vincula tu cuenta de GitHub en Cuenta para subir tareas");
            }
            tarea.setGithubPendiente(true);
            tarea.setGithubPendienteUsuario(usuario);
            List<String> avisos = new ArrayList<>();
            envia(tarea, idUsuario, avisos);
            if (tarea.getGithubIssue() == null) {
                // Se queda solo en la app
                tarea.setGithubPendiente(false);
                tarea.setGithubPendienteUsuario(null);
                throw new SincronizacionGitHubException(String.join(". ", avisos));
            }
            return tarea.getGithubIssue();
        });
    }

    // Al borrar una tarea sincronizada, su issue se cierra como «not planned». Devuelve un aviso si
    // no se ha podido.
    public String cierraIssueBorrada(Long idEquipo, int numero, Long idUsuario) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null || equipo.getGithubRepo() == null) {
            return null;
        }
        String token = token(equipo, idUsuario, null);
        if (token == null) {
            return "No se ha podido cerrar la issue #" + numero + " en GitHub: nadie del equipo tiene GitHub vinculado";
        }
        try {
            api.actualizaIssue(token, equipo.getGithubRepo(), numero, DatosIssue.cierre(SIN_HACER));
            return null;
        } catch (GitHubApiException e) {
            logger.warn("No se ha podido cerrar la issue #{} de {}: {}", numero, equipo.getGithubRepo(), e.getMessage());
            return "No se ha podido cerrar la issue #" + numero + " en GitHub (" + e.getMessage() + ")";
        }
    }

    // Envía la tarea si tiene cambios sin enviar (o crea su issue si es nueva). Si la issue ha
    // cambiado en GitHub después que la tarea, gana GitHub. Si falla, la deja pendiente.
    private void envia(Tarea tarea, Long idUsuario, List<String> avisos) {
        if (tarea.getGithubIssue() == null && !tarea.isGithubPendiente()) {
            return;
        }
        if (tarea.getGithubIssue() != null && !tieneCambiosLocales(tarea)) {
            return;
        }
        Equipo equipo = tarea.getEquipo();
        String repo = equipo.getGithubRepo();
        Long idPendiente = tarea.getGithubPendienteUsuario() == null ? null : tarea.getGithubPendienteUsuario().getId();
        String token = token(equipo, idUsuario, idPendiente);
        Usuario autor = idUsuario != null ? usuarioRepository.findById(idUsuario).orElse(null)
                : tarea.getGithubPendienteUsuario();
        if (token == null) {
            marcaPendiente(tarea, autor);
            avisos.add("No se ha podido enviar «" + tarea.getTitulo() + "» a GitHub: nadie del equipo tiene GitHub vinculado");
            return;
        }
        try {
            IssueGitHub issue;
            if (tarea.getGithubIssue() == null) {
                issue = api.creaIssue(token, repo, datos(tarea, null));
                tarea.setGithubIssue(issue.getNumero());
                if (!abierta(tarea.getEstado())) {
                    issue = api.actualizaIssue(token, repo, issue.getNumero(), DatosIssue.cierre(motivoCierre(tarea.getEstado())));
                }
            } else {
                IssueGitHub actual = api.issue(token, repo, tarea.getGithubIssue());
                if (cambiadaEnGitHub(tarea, actual) && segundos(actual.getActualizadaEn()).isAfter(tarea.getActualizadaEn())) {
                    // Se cambió en GitHub después: gana GitHub
                    aplica(tarea, actual);
                    marcaSincronizada(tarea, actual);
                    return;
                }
                issue = api.actualizaIssue(token, repo, tarea.getGithubIssue(), datos(tarea, actual));
            }
            marcaSincronizada(tarea, issue);
            enviaTablero(tarea, issue, token, avisos);
            for (Usuario responsable : tarea.getResponsables()) {
                if (responsable.getGithubLogin() == null) {
                    avisos.add(nombre(responsable) + " no tiene su GitHub vinculado: es responsable de «"
                            + tarea.getTitulo() + "» solo en la app");
                }
            }
        } catch (GitHubApiException e) {
            logger.warn("No se ha podido enviar la tarea {} a {}: {}", tarea.getId(), repo, e.getMessage());
            marcaPendiente(tarea, autor);
            avisos.add("No se ha podido enviar «" + tarea.getTitulo() + "» a GitHub (" + e.getMessage()
                    + "). Se reintentará en la próxima sincronización");
        }
    }

    private void marcaPendiente(Tarea tarea, Usuario autor) {
        tarea.setGithubPendiente(true);
        if (autor != null) {
            tarea.setGithubPendienteUsuario(autor);
        }
        tareaRepository.save(tarea);
    }

    private void marcaSincronizada(Tarea tarea, IssueGitHub issue) {
        tarea.setGithubActualizadaEn(segundos(issue.getActualizadaEn()));
        tarea.setGithubHuella(huella(tarea));
        tarea.setGithubPendiente(false);
        tarea.setGithubPendienteUsuario(null);
        tareaRepository.save(tarea);
    }

    // Lo que se envía de la tarea. De la issue actual (si la hay) se conservan los assignees que no
    // son miembros del equipo y las labels que no son categorías del equipo ni de la app.
    private DatosIssue datos(Tarea tarea, IssueGitHub actual) {
        Equipo equipo = tarea.getEquipo();
        Set<String> loginsEquipo = equipo.getUsuarios().stream().map(Usuario::getGithubLogin)
                .filter(Objects::nonNull).map(l -> l.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        Set<String> categoriasEquipo = categoriaRepository.findByEquipoIdOrderByNombreAsc(equipo.getId()).stream()
                .map(c -> c.getNombre().toLowerCase(Locale.ROOT)).collect(Collectors.toSet());

        List<String> assignees = tarea.getResponsables().stream().map(Usuario::getGithubLogin)
                .filter(Objects::nonNull).sorted().collect(Collectors.toList());
        List<String> labels = tarea.getCategorias().stream().map(Categoria::getNombre).sorted()
                .collect(Collectors.toList());
        if (tarea.isDestacada()) {
            labels.add(LABEL_DESTACADA);
        }
        // Con tablero, el estado y la prioridad van en sus campos, no en labels
        TableroGitHub tablero = equipo.getTableroGitHub();
        if (tarea.getEstado() == EstadoTareaEnum.IN_PROGRESS && (tablero == null || tablero.getCampoEstado() == null)) {
            labels.add(LABEL_EN_PROGRESO);
        }
        if ((tablero == null || tablero.getCampoPrioridad() == null) && tarea.getPrioridad() != null) {
            labels.add(PREFIJO_PRIORIDAD + tarea.getPrioridad().getDescripcion().toLowerCase(Locale.ROOT));
        }
        // Los que no son del equipo: los de la tarea (se pueden quitar en la app) más los que se
        // hayan añadido en GitHub desde la última sincronización
        List<String> ajenos = tarea.getGithubAjenos();
        ajenos.removeIf(a -> loginsEquipo.contains(a.toLowerCase(Locale.ROOT)));
        if (actual != null && cambiadaEnGitHub(tarea, actual)) {
            actual.getAssignees().stream()
                    .filter(a -> !loginsEquipo.contains(a.toLowerCase(Locale.ROOT)))
                    .forEach(ajenos::add);
        }
        tarea.setGithubAjenos(ajenos);
        assignees.addAll(tarea.getGithubAjenos());
        if (actual != null) {
            actual.getLabels().stream()
                    .filter(l -> !categoriasEquipo.contains(l.toLowerCase(Locale.ROOT)) && !esLabelDeLaApp(l))
                    .forEach(labels::add);
        }
        boolean abierta = abierta(tarea.getEstado());
        DatosIssue datos = new DatosIssue(tarea.getTitulo(), tarea.getDescripcion() == null ? "" : tarea.getDescripcion(),
                abierta, abierta ? null : motivoCierre(tarea.getEstado()), assignees, labels);
        // El milestone de su hito; si su hito solo está en la app, el de GitHub no se toca
        if (tarea.getHito() == null) {
            datos.milestone(null);
        } else if (tarea.getHito().getGithubMilestone() != null) {
            datos.milestone(tarea.getHito().getGithubMilestone());
        }
        return datos;
    }

    private static boolean abierta(EstadoTareaEnum estado) {
        return estado != EstadoTareaEnum.DONE && estado != EstadoTareaEnum.DESCARTADA;
    }

    private static String motivoCierre(EstadoTareaEnum estado) {
        return estado == EstadoTareaEnum.DESCARTADA ? SIN_HACER : COMPLETADA;
    }

    static boolean esLabelDeLaApp(String label) {
        String l = label.toLowerCase(Locale.ROOT);
        return l.equals(LABEL_DESTACADA) || l.equals(LABEL_EN_PROGRESO) || l.startsWith(PREFIJO_PRIORIDAD);
    }

    // --- Traer cambios de GitHub ---

    // Sincroniza el equipo si hace más de un minuto de la última vez (al abrir sus páginas).
    // Si falla, solo se apunta en el log.
    public void sincronizaSiHaceFalta(Long idEquipo) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null || equipo.getGithubRepo() == null || !estaActivo()) {
            return;
        }
        LocalDateTime ultima = equipo.getGithubSincronizadoEn();
        if (ultima != null && ultima.isAfter(LocalDateTime.now().minusSeconds(SEGUNDOS_ENTRE_SINCRONIZACIONES))) {
            return;
        }
        try {
            sincronizaEquipo(idEquipo);
        } catch (RuntimeException e) {
            logger.warn("No se ha podido sincronizar el equipo {} con GitHub: {}", idEquipo, e.getMessage());
        }
    }

    // Cada 5 minutos, todos los equipos conectados
    @Scheduled(fixedDelayString = "${app.github.sincronizar-cada:PT5M}",
            initialDelayString = "${app.github.sincronizar-cada:PT5M}")
    public void sincronizaTodos() {
        if (!estaActivo()) {
            return;
        }
        for (Equipo equipo : equipoRepository.findByGithubRepoIsNotNull()) {
            try {
                sincronizaEquipo(equipo.getId());
            } catch (RuntimeException e) {
                logger.warn("No se ha podido sincronizar el equipo {} con GitHub: {}", equipo.getId(), e.getMessage());
            }
        }
    }

    // Trae las issues que han cambiado desde la última vez (y las nuevas) y reintenta los envíos
    // pendientes. Devuelve los avisos de los envíos que no se han podido hacer.
    public List<String> sincronizaEquipo(Long idEquipo) {
        return conCandado(idEquipo, () -> {
            List<String> avisos = new ArrayList<>();
            Equipo equipo = equipo(idEquipo);
            if (equipo.getGithubRepo() == null) {
                return avisos;
            }
            String token = token(equipo, null, null);
            if (token == null) {
                throw new SincronizacionGitHubException("Nadie del equipo tiene su GitHub vinculado");
            }
            LocalDateTime inicio = LocalDateTime.now();
            // Con un margen, por si el reloj de GitHub va un poco por detrás
            LocalDateTime desde = equipo.getGithubSincronizadoEn() == null ? null
                    : equipo.getGithubSincronizadoEn().minusMinutes(1);
            List<IssueGitHub> issues;
            try {
                leeLabels(equipo, token);
                leeMilestones(equipo, token);
                issues = api.issues(token, equipo.getGithubRepo(), desde);
            } catch (GitHubApiException e) {
                throw new SincronizacionGitHubException(e.getMessage());
            }

            reconoceMiembrosNuevos(equipo);
            Map<Integer, Tarea> porIssue = new HashMap<>();
            for (Tarea tarea : tareaRepository.findByEquipoIdAndGithubIssueIsNotNull(idEquipo)) {
                porIssue.put(tarea.getGithubIssue(), tarea);
            }
            LocalDateTime limite = inicio.minusDays(DIAS_CERRADAS);
            for (IssueGitHub issue : issues) {
                Tarea tarea = porIssue.get(issue.getNumero());
                if (tarea == null) {
                    // Una issue nueva (o que ha vuelto a cambiar): se importa salvo que esté
                    // cerrada sin hacer (p.ej., porque se borró su tarea) o hace tiempo
                    boolean importar = issue.isAbierta() || (!SIN_HACER.equals(issue.getMotivoCierre())
                            && issue.getCerradaEn() != null && issue.getCerradaEn().isAfter(limite));
                    if (importar) {
                        importa(equipo, issue, token);
                    }
                } else if (cambiadaEnGitHub(tarea, issue)
                        && (!tieneCambiosLocales(tarea) || segundos(issue.getActualizadaEn()).isAfter(tarea.getActualizadaEn()))) {
                    aplica(tarea, issue);
                    apuntaPr(tarea, issue, equipo, token);
                    marcaSincronizada(tarea, issue);
                }
            }
            if (equipo.getTableroGitHub() != null) {
                leeTablero(equipo, token, avisos);
            }
            enviaHitos(equipo, null, avisos);
            creaLabelsUsadas(equipo, null, avisos);
            for (Tarea tarea : tareaRepository.findByEquipoIdOrderByIdAsc(idEquipo)) {
                envia(tarea, null, avisos);
            }
            equipo.setGithubSincronizadoEn(inicio);
            equipoRepository.save(equipo);
            return avisos;
        });
    }

    // Crea la tarea de una issue
    private void importa(Equipo equipo, IssueGitHub issue, String token) {
        Tarea tarea = new Tarea(equipo, recorta(issue.getTitulo()));
        tarea.setGithubIssue(issue.getNumero());
        tarea.setGithubAutor(issue.getAutor());
        if (issue.getAutor() != null) {
            usuarioRepository.findByGithubLoginIgnoreCase(issue.getAutor()).ifPresent(tarea::setCreadaPor);
        }
        if (issue.getCreadaEn() != null) {
            tarea.setCreadaEn(segundos(issue.getCreadaEn()));
        }
        tarea.setPosicion(tareaRepository.findByEquipoIdOrderByIdAsc(equipo.getId()).stream()
                .map(Tarea::getPosicion).filter(Objects::nonNull).max(Integer::compare).orElse(0) + 1);
        aplica(tarea, issue);
        apuntaPr(tarea, issue, equipo, token);
        tareaRepository.save(tarea);
        marcaSincronizada(tarea, issue);
    }

    // Si la issue se ha cerrado como hecha, qué pull request mergeada la cerró (si se puede saber)
    private void apuntaPr(Tarea tarea, IssueGitHub issue, Equipo equipo, String token) {
        if (issue.isAbierta() || SIN_HACER.equals(issue.getMotivoCierre())) {
            tarea.setGithubCerradaPorPr(null);
            return;
        }
        if (tarea.getGithubCerradaPorPr() != null) {
            return;
        }
        try {
            tarea.setGithubCerradaPorPr(api.prQueCerro(token, equipo.getGithubRepo(), issue.getNumero()));
        } catch (GitHubApiException e) {
            logger.warn("No se ha podido saber qué cerró la issue #{} de {}: {}", issue.getNumero(),
                    equipo.getGithubRepo(), e.getMessage());
        }
    }

    // Pasa a la tarea lo que tiene la issue
    private void aplica(Tarea tarea, IssueGitHub issue) {
        Equipo equipo = tarea.getEquipo();
        tarea.setTitulo(recorta(issue.getTitulo()));
        tarea.setDescripcion(issue.getCuerpo() == null || issue.getCuerpo().isEmpty() ? null : issue.getCuerpo());

        Set<String> labels = issue.getLabels().stream().map(l -> l.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        TableroGitHub tablero = equipo.getTableroGitHub();
        if (!issue.isAbierta()) {
            tarea.setEstado(SIN_HACER.equals(issue.getMotivoCierre()) ? EstadoTareaEnum.DESCARTADA : EstadoTareaEnum.DONE);
        } else if (tablero != null && tablero.getCampoEstado() != null) {
            // Con tablero manda su columna; una issue reabierta vuelve a Por hacer hasta leer la tarjeta
            if (!abierta(tarea.getEstado())) {
                tarea.setEstado(EstadoTareaEnum.TODO);
            }
        } else {
            tarea.setEstado(labels.contains(LABEL_EN_PROGRESO) ? EstadoTareaEnum.IN_PROGRESS : EstadoTareaEnum.TODO);
        }
        tarea.setDestacada(labels.contains(LABEL_DESTACADA));
        if (tablero == null || tablero.getCampoPrioridad() == null) {
            // Sin label de prioridad, la tarea se queda sin prioridad
            PrioridadTareaEnum prioridad = null;
            for (PrioridadTareaEnum p : PrioridadTareaEnum.values()) {
                if (labels.contains(PREFIJO_PRIORIDAD + p.getDescripcion().toLowerCase(Locale.ROOT))) {
                    prioridad = p;
                }
            }
            tarea.setPrioridad(prioridad);
        }

        // Responsables: los miembros que son assignees, más los que no tienen GitHub (no pueden estar allí)
        Set<String> assignees = issue.getAssignees().stream().map(a -> a.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        Set<Usuario> responsables = new HashSet<>();
        for (Usuario miembro : equipo.getUsuarios()) {
            String login = miembro.getGithubLogin();
            if (login != null ? assignees.contains(login.toLowerCase(Locale.ROOT)) : tarea.getResponsables().contains(miembro)) {
                responsables.add(miembro);
            }
        }
        tarea.getResponsables().clear();
        tarea.getResponsables().addAll(responsables);
        // Los assignees que no son del equipo se guardan aparte, como @usuario
        Set<String> loginsEquipo = equipo.getUsuarios().stream().map(Usuario::getGithubLogin).filter(Objects::nonNull)
                .map(l -> l.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        tarea.setGithubAjenos(issue.getAssignees().stream()
                .filter(a -> !loginsEquipo.contains(a.toLowerCase(Locale.ROOT))).collect(Collectors.toList()));

        // Categorías: una por label (las que no existen en el equipo, se crean)
        List<Categoria> delEquipo = categoriaRepository.findByEquipoIdOrderByNombreAsc(equipo.getId());
        Set<Categoria> categorias = new HashSet<>();
        for (String label : issue.getLabels()) {
            if (esLabelDeLaApp(label)) {
                continue;
            }
            Categoria categoria = delEquipo.stream().filter(c -> c.getNombre().equalsIgnoreCase(label)).findFirst()
                    .orElseGet(() -> {
                        Categoria nueva = categoriaRepository.save(new Categoria(equipo, label));
                        delEquipo.add(nueva);
                        return nueva;
                    });
            categorias.add(categoria);
        }
        tarea.getCategorias().clear();
        tarea.getCategorias().addAll(categorias);

        // Hito: el del milestone (si su hito solo está en la app y la issue no tiene milestone, se queda)
        if (issue.getMilestone() != null) {
            tarea.setHito(hitoRepository.findByEquipoId(equipo.getId()).stream()
                    .filter(h -> issue.getMilestone().equals(h.getGithubMilestone())).findFirst().orElse(null));
        } else if (tarea.getHito() != null && tarea.getHito().getGithubMilestone() != null) {
            tarea.setHito(null);
        }

        tarea.cambioDeGitHub(issue.getActualizadaEn() == null ? LocalDateTime.now() : segundos(issue.getActualizadaEn()));
    }

    // Los assignees de GitHub que no eran del equipo y ya son miembros (con su GitHub en la app)
    // pasan a ser responsables de la tarea. En GitHub no cambia nada, y la huella tampoco.
    private void reconoceMiembrosNuevos(Equipo equipo) {
        Map<String, Usuario> porLogin = new HashMap<>();
        for (Usuario miembro : equipo.getUsuarios()) {
            if (miembro.getGithubLogin() != null) {
                porLogin.put(miembro.getGithubLogin().toLowerCase(Locale.ROOT), miembro);
            }
        }
        for (Tarea tarea : tareaRepository.findByEquipoIdAndGithubIssueIsNotNull(equipo.getId())) {
            List<String> ajenos = tarea.getGithubAjenos();
            boolean alDia = !tieneCambiosLocales(tarea);
            boolean cambiada = ajenos.removeIf(login -> {
                Usuario miembro = porLogin.get(login.toLowerCase(Locale.ROOT));
                if (miembro != null) {
                    tarea.getResponsables().add(miembro);
                }
                return miembro != null;
            });
            if (cambiada) {
                tarea.setGithubAjenos(ajenos);
                if (alDia) {
                    tarea.setGithubHuella(huella(tarea));
                }
                tareaRepository.save(tarea);
            }
        }
    }

    // --- Labels ↔ categorías ---

    // Color de la paleta más parecido a uno de GitHub (hexadecimal sin #)
    static ColorCategoriaEnum colorMasParecido(String hex) {
        int[] rgb = rgb(hex);
        ColorCategoriaEnum mejor = ColorCategoriaEnum.GRIS;
        long menor = Long.MAX_VALUE;
        for (ColorCategoriaEnum color : ColorCategoriaEnum.values()) {
            int[] otro = rgb(color.getHex());
            long distancia = 0;
            for (int i = 0; i < 3; i++) {
                distancia += (long) (rgb[i] - otro[i]) * (rgb[i] - otro[i]);
            }
            if (distancia < menor) {
                menor = distancia;
                mejor = color;
            }
        }
        return mejor;
    }

    private static int[] rgb(String hex) {
        String h = hex == null ? "" : hex.replace("#", "").trim();
        if (!h.matches("[0-9a-fA-F]{6}")) {
            return new int[]{128, 128, 128};
        }
        return new int[]{Integer.parseInt(h.substring(0, 2), 16), Integer.parseInt(h.substring(2, 4), 16),
                Integer.parseInt(h.substring(4, 6), 16)};
    }

    // Hace un cambio en las categorías o los hitos sin que las tareas que estaban al día parezcan
    // cambiadas (lo mismo ha pasado ya en GitHub)
    private void conservandoHuellas(Equipo equipo, Runnable cambio) {
        List<Tarea> alDia = tareaRepository.findByEquipoIdAndGithubIssueIsNotNull(equipo.getId()).stream()
                .filter(t -> !tieneCambiosLocales(t)).collect(Collectors.toList());
        cambio.run();
        for (Tarea tarea : alDia) {
            tarea.setGithubHuella(huella(tarea));
            tareaRepository.save(tarea);
        }
    }

    // Trae las labels del repositorio: empareja por nombre las categorías que aún no tienen label,
    // crea una categoría por cada label nueva y trae los cambios de nombre y de color y los borrados
    private void leeLabels(Equipo equipo, String token) {
        List<LabelGitHub> labels = new ArrayList<>(api.labels(token, equipo.getGithubRepo()));
        labels.removeIf(l -> esLabelDeLaApp(l.getNombre()));
        Map<String, LabelGitHub> porId = new HashMap<>();
        labels.forEach(l -> porId.put(l.getId(), l));
        conservandoHuellas(equipo, () -> {
            List<Categoria> categorias = categoriaRepository.findByEquipoIdOrderByNombreAsc(equipo.getId());
            Set<String> usadas = new HashSet<>();
            for (Categoria categoria : categorias) {
                if (categoria.getGithubLabelId() == null) {
                    continue;
                }
                LabelGitHub label = porId.get(categoria.getGithubLabelId());
                if (label == null) {
                    // Borrada en GitHub
                    tareaRepository.findByCategoriasId(categoria.getId()).forEach(t -> t.getCategorias().remove(categoria));
                    categoriaRepository.delete(categoria);
                    continue;
                }
                usadas.add(label.getId());
                if (!label.getNombre().equals(categoria.getGithubLabelNombre())) {
                    boolean repetido = categorias.stream().anyMatch(c -> c != categoria
                            && c.getNombre().equalsIgnoreCase(label.getNombre()));
                    if (!repetido) {
                        categoria.setNombre(label.getNombre());
                    }
                    categoria.setGithubLabelNombre(label.getNombre());
                }
                ColorCategoriaEnum color = colorMasParecido(label.getColor());
                if (color != categoria.getGithubLabelColor()) {
                    categoria.setColor(color);
                    categoria.setGithubLabelColor(color);
                }
                categoriaRepository.save(categoria);
            }
            for (LabelGitHub label : labels) {
                if (usadas.contains(label.getId())) {
                    continue;
                }
                Categoria categoria = categorias.stream()
                        .filter(c -> c.getGithubLabelId() == null && c.getNombre().equalsIgnoreCase(label.getNombre()))
                        .findFirst().orElseGet(() -> {
                            Categoria nueva = new Categoria(equipo, label.getNombre());
                            nueva.setColor(colorMasParecido(label.getColor()));
                            return nueva;
                        });
                categoria.setGithubLabelId(label.getId());
                categoria.setGithubLabelNombre(label.getNombre());
                categoria.setGithubLabelColor(colorMasParecido(label.getColor()));
                categoriaRepository.save(categoria);
            }
        });
    }

    // Crea la label de las categorías del equipo que aún no tienen y que ya usa alguna tarea sincronizada
    private void creaLabelsUsadas(Equipo equipo, Long idUsuario, List<String> avisos) {
        List<Categoria> sinLabel = categoriaRepository.findByEquipoIdOrderByNombreAsc(equipo.getId()).stream()
                .filter(c -> c.getGithubLabelId() == null)
                .filter(c -> tareaRepository.findByCategoriasId(c.getId()).stream()
                        .anyMatch(t -> t.getGithubIssue() != null || t.isGithubPendiente()))
                .collect(Collectors.toList());
        if (sinLabel.isEmpty()) {
            return;
        }
        String token = token(equipo, idUsuario, null);
        if (token == null) {
            return;
        }
        for (Categoria categoria : sinLabel) {
            try {
                LabelGitHub label = api.creaLabel(token, equipo.getGithubRepo(), categoria.getNombre(),
                        categoria.getColor().getHex().replace("#", ""));
                if (label == null) {
                    continue;
                }
                categoria.setGithubLabelId(label.getId());
                categoria.setGithubLabelNombre(label.getNombre());
                categoria.setGithubLabelColor(categoria.getColor());
                categoriaRepository.save(categoria);
            } catch (GitHubApiException e) {
                // P.ej., ya existe: se emparejará en la próxima sincronización
                logger.warn("No se ha podido crear la label {} en {}: {}", categoria.getNombre(), equipo.getGithubRepo(),
                        e.getMessage());
            }
        }
    }

    // El equipo conectado de una categoría con label y el nombre de la label (null si no tiene)
    public Object[] labelDeCategoria(Long idCategoria) {
        return transaccion.execute(s -> categoriaRepository.findById(idCategoria)
                .filter(c -> c.getEquipo() != null && c.getEquipo().getGithubRepo() != null && c.getGithubLabelId() != null)
                .map(c -> new Object[]{c.getEquipo().getId(), c.getGithubLabelNombre()})
                .orElse(null));
    }

    // Al borrar una categoría del equipo se borra su label en GitHub. Devuelve un aviso si no se ha podido.
    public String borraLabel(Long idEquipo, String nombre, Long idUsuario) {
        return conGitHub(idEquipo, idUsuario, "la label «" + nombre + "»",
                (token, repo) -> api.borraLabel(token, repo, nombre));
    }

    // --- Milestones ↔ hitos ---

    static String huellaHito(Hito hito) {
        return String.join("\n", hito.getNombre(), Objects.toString(hito.getDescripcion(), ""),
                Objects.toString(hito.getFechaLimite(), ""), String.valueOf(hito.isCerrado()));
    }

    private void marcaSincronizado(Hito hito, MilestoneGitHub milestone) {
        hito.setGithubMilestone(milestone.getNumero());
        hito.setGithubActualizadoEn(segundos(milestone.getActualizadoEn()));
        hito.setGithubHuella(huellaHito(hito));
        hito.setGithubPendiente(false);
        hitoRepository.save(hito);
    }

    private static void aplica(Hito hito, MilestoneGitHub milestone) {
        hito.setNombre(milestone.getTitulo() == null || milestone.getTitulo().isBlank() ? "(sin título)" : milestone.getTitulo());
        hito.setDescripcion(milestone.getDescripcion() == null || milestone.getDescripcion().isBlank() ? null
                : milestone.getDescripcion());
        hito.setFechaLimite(milestone.getFechaLimite());
        hito.setCerrado(!milestone.isAbierto());
        hito.cambioDeGitHub(milestone.getActualizadoEn() == null ? LocalDateTime.now() : segundos(milestone.getActualizadoEn()));
    }

    // Trae los milestones: los nuevos crean su hito, los cambiados cambian el suyo (si es más
    // reciente que sus cambios sin enviar) y los borrados borran su hito
    private void leeMilestones(Equipo equipo, String token) {
        List<MilestoneGitHub> milestones = api.milestones(token, equipo.getGithubRepo());
        Map<Integer, MilestoneGitHub> porNumero = new HashMap<>();
        milestones.forEach(m -> porNumero.put(m.getNumero(), m));
        conservandoHuellas(equipo, () -> {
            Set<Integer> vistos = new HashSet<>();
            for (Hito hito : hitoRepository.findByEquipoId(equipo.getId())) {
                if (hito.getGithubMilestone() == null) {
                    continue;
                }
                MilestoneGitHub milestone = porNumero.get(hito.getGithubMilestone());
                if (milestone == null) {
                    tareaRepository.findByHitoId(hito.getId()).forEach(t -> t.setHito(null));
                    hitoRepository.delete(hito);
                    continue;
                }
                vistos.add(milestone.getNumero());
                LocalDateTime cuando = segundos(milestone.getActualizadoEn());
                boolean cambiado = cuando == null || hito.getGithubActualizadoEn() == null
                        || cuando.isAfter(hito.getGithubActualizadoEn());
                boolean cambiosLocales = hito.isGithubPendiente() || !huellaHito(hito).equals(hito.getGithubHuella());
                if (cambiado && (!cambiosLocales || (cuando != null && cuando.isAfter(hito.getActualizadoEn())))) {
                    aplica(hito, milestone);
                    marcaSincronizado(hito, milestone);
                }
            }
            for (MilestoneGitHub milestone : milestones) {
                if (!vistos.contains(milestone.getNumero())) {
                    Hito hito = new Hito(equipo, "");
                    aplica(hito, milestone);
                    marcaSincronizado(hito, milestone);
                }
            }
        });
    }

    // Crea o cambia los milestones de los hitos nuevos o cambiados en la app
    private void enviaHitos(Equipo equipo, Long idUsuario, List<String> avisos) {
        for (Hito hito : hitoRepository.findByEquipoId(equipo.getId())) {
            boolean nuevo = hito.getGithubMilestone() == null;
            if (nuevo ? !hito.isGithubPendiente()
                    : !hito.isGithubPendiente() && huellaHito(hito).equals(hito.getGithubHuella())) {
                continue;
            }
            String token = token(equipo, idUsuario, null);
            DatosMilestone datos = new DatosMilestone(hito.getNombre(), hito.getDescripcion(), hito.getFechaLimite(),
                    !hito.isCerrado());
            try {
                if (token == null) {
                    throw new GitHubApiException("nadie del equipo tiene GitHub vinculado");
                }
                MilestoneGitHub milestone = nuevo ? api.creaMilestone(token, equipo.getGithubRepo(), datos)
                        : api.actualizaMilestone(token, equipo.getGithubRepo(), hito.getGithubMilestone(), datos);
                marcaSincronizado(hito, milestone);
            } catch (GitHubApiException e) {
                hito.setGithubPendiente(true);
                hitoRepository.save(hito);
                avisos.add("No se ha podido enviar el hito «" + hito.getNombre() + "» a GitHub (" + e.getMessage()
                        + "). Se reintentará en la próxima sincronización");
            }
        }
    }

    // «Subir a GitHub» un hito que solo estaba en la app. Devuelve el número de su milestone.
    public int subeHito(Long idHito, Long idUsuario) {
        Hito buscado = hitoRepository.findById(idHito)
                .orElseThrow(() -> new SincronizacionGitHubException("No existe el hito " + idHito));
        Long idEquipo = buscado.getEquipo().getId();
        return conCandado(idEquipo, () -> {
            Hito hito = hitoRepository.findById(idHito).orElseThrow();
            Equipo equipo = hito.getEquipo();
            if (equipo.getGithubRepo() == null) {
                throw new SincronizacionGitHubException("El equipo del hito no está conectado a GitHub");
            }
            if (hito.getGithubMilestone() != null) {
                return hito.getGithubMilestone();
            }
            if (!tokensGitHub.estaVinculado(idUsuario)) {
                throw new SincronizacionGitHubException("Vincula tu cuenta de GitHub en Cuenta para subir hitos");
            }
            hito.setGithubPendiente(true);
            List<String> avisos = new ArrayList<>();
            enviaHitos(equipo, idUsuario, avisos);
            if (hito.getGithubMilestone() == null) {
                throw new SincronizacionGitHubException(String.join(". ", avisos));
            }
            return hito.getGithubMilestone();
        });
    }

    // Número del milestone del hito (null si no tiene)
    public Integer milestoneDeHito(Long idHito) {
        return hitoRepository.findById(idHito).map(Hito::getGithubMilestone).orElse(null);
    }

    // Al borrar un hito se borra su milestone en GitHub. Devuelve un aviso si no se ha podido.
    public String borraMilestone(Long idEquipo, int numero, Long idUsuario) {
        return conGitHub(idEquipo, idUsuario, "el milestone #" + numero,
                (token, repo) -> api.borraMilestone(token, repo, numero));
    }

    private interface LlamadaGitHub {
        void llama(String token, String repo);
    }

    private String conGitHub(Long idEquipo, Long idUsuario, String que, LlamadaGitHub llamada) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null || equipo.getGithubRepo() == null) {
            return null;
        }
        String token = transaccion.execute(s -> token(equipoRepository.findById(idEquipo).orElseThrow(), idUsuario, null));
        if (token == null) {
            return "No se ha podido borrar " + que + " en GitHub: nadie del equipo tiene GitHub vinculado";
        }
        try {
            llamada.llama(token, equipo.getGithubRepo());
            return null;
        } catch (GitHubApiException e) {
            logger.warn("No se ha podido borrar {} de {}: {}", que, equipo.getGithubRepo(), e.getMessage());
            return "No se ha podido borrar " + que + " en GitHub (" + e.getMessage() + ")";
        }
    }

    // --- Tablero de GitHub Projects ---

    private static final Pattern URL_TABLERO =
            Pattern.compile("^https://github\\.com/(users|orgs)/[^/]+/projects/\\d+(/.*)?$");

    // El tablero del equipo y sus campos (una copia; null si no tiene)
    public TableroGitHub tablero(Long idEquipo) {
        TableroGitHub tablero = equipoRepository.findById(idEquipo).map(Equipo::getTableroGitHub).orElse(null);
        return tablero == null ? null : tablero.copia();
    }

    // Tableros vinculados al repositorio de un equipo conectado sin tablero, para sugerirlos.
    // Vacío si no hay o no se pueden leer: es solo una sugerencia.
    public List<ProyectoGitHub> tablerosSugeridos(Long idEquipo, Long idUsuario) {
        Equipo equipo = equipoRepository.findById(idEquipo).orElse(null);
        if (equipo == null || equipo.getGithubRepo() == null || equipo.getTableroGitHub() != null) {
            return new ArrayList<>();
        }
        try {
            String token = tokensGitHub.token(idUsuario).orElse(null);
            return token == null ? new ArrayList<>() : api.proyectosDelRepo(token, equipo.getGithubRepo());
        } catch (GitHubApiException | TokensGitHubException e) {
            logger.warn("No se han podido leer los tableros de {}: {}", equipo.getGithubRepo(), e.getMessage());
            return new ArrayList<>();
        }
    }

    // El tablero tal como está en GitHub, con todos sus campos, para elegir cuáles se sincronizan
    public ProyectoGitHub proyectoDelEquipo(Long idEquipo, Long idUsuario) {
        TableroGitHub tablero = tablero(idEquipo);
        if (tablero == null) {
            return null;
        }
        String token = transaccion.execute(s -> token(equipo(idEquipo), idUsuario, null));
        if (token == null) {
            throw new SincronizacionGitHubException("Nadie del equipo tiene su GitHub vinculado");
        }
        try {
            return api.proyecto(token, tablero.getUrl());
        } catch (GitHubApiException e) {
            throw new SincronizacionGitHubException(e.getMessage());
        }
    }

    // Pone el tablero de esa dirección y empareja sus campos por nombre (Status con sus columnas
    // Todo / In Progress / Done, Start date, Target date, Priority con High / Medium / Low...)
    public ProyectoGitHub ponTablero(Long idEquipo, String url, Long idUsuario) {
        return conCandado(idEquipo, () -> {
            Equipo equipo = equipoDelMiembro(idEquipo, idUsuario);
            if (equipo.getGithubRepo() == null) {
                throw new SincronizacionGitHubException("Conecta antes el equipo a un repositorio de GitHub");
            }
            String direccion = url == null ? "" : url.trim();
            if (!URL_TABLERO.matcher(direccion).matches()) {
                throw new SincronizacionGitHubException("La dirección tiene que ser la de un tablero de GitHub Projects: "
                        + "https://github.com/users/<dueño>/projects/<n> o https://github.com/orgs/<organización>/projects/<n>");
            }
            String token = tokensGitHub.token(idUsuario).orElseThrow(() ->
                    new SincronizacionGitHubException("Vincula tu cuenta de GitHub en Cuenta para poner el tablero"));
            ProyectoGitHub proyecto;
            try {
                proyecto = api.proyecto(token, direccion);
            } catch (GitHubApiException e) {
                throw new SincronizacionGitHubException(e.getMessage());
            }
            TableroGitHub tablero = empareja(proyecto);
            tablero.setUrl(direccion.replaceFirst("/views/.*$", ""));
            cambiaTablero(equipo, tablero);
            return proyecto;
        });
    }

    // Guarda qué campo y qué opción corresponden a cada cosa (el tablero sigue siendo el mismo)
    public void eligeCampos(Long idEquipo, TableroGitHub campos, Long idUsuario) {
        conCandado(idEquipo, () -> {
            Equipo equipo = equipoDelMiembro(idEquipo, idUsuario);
            TableroGitHub actual = equipo.getTableroGitHub();
            if (actual == null) {
                throw new SincronizacionGitHubException("El equipo no tiene tablero");
            }
            TableroGitHub nuevo = campos.copia();
            nuevo.setUrl(actual.getUrl());
            nuevo.setProyectoId(actual.getProyectoId());
            cambiaTablero(equipo, nuevo);
            return null;
        });
    }

    // Quita el tablero: el estado y la prioridad vuelven a ir en labels
    public void quitaTablero(Long idEquipo, Long idUsuario) {
        conCandado(idEquipo, () -> {
            cambiaTablero(equipoDelMiembro(idEquipo, idUsuario), null);
            return null;
        });
    }

    private Equipo equipoDelMiembro(Long idEquipo, Long idUsuario) {
        Equipo equipo = equipo(idEquipo);
        if (usuarioRepository.findById(idUsuario).filter(equipo.getUsuarios()::contains).isEmpty()) {
            throw new SincronizacionGitHubException("Solo los miembros del equipo pueden cambiar su tablero");
        }
        return equipo;
    }

    // Cambia el tablero sin que las tareas que estaban al día parezcan cambiadas (la huella
    // depende de él), y si es otro tablero, olvida sus tarjetas
    private void cambiaTablero(Equipo equipo, TableroGitHub nuevo) {
        List<Tarea> tareas = tareaRepository.findByEquipoIdAndGithubIssueIsNotNull(equipo.getId());
        List<Tarea> alDia = tareas.stream().filter(t -> !tieneCambiosLocales(t)).collect(Collectors.toList());
        TableroGitHub anterior = equipo.getTableroGitHub();
        boolean otroProyecto = anterior == null || nuevo == null
                || !Objects.equals(anterior.getProyectoId(), nuevo.getProyectoId());
        equipo.setTableroGitHub(nuevo);
        equipoRepository.save(equipo);
        for (Tarea tarea : tareas) {
            if (alDia.contains(tarea)) {
                tarea.setGithubHuella(huella(tarea));
            }
            if (otroProyecto) {
                tarea.setGithubItemId(null);
                tarea.setGithubTableroActualizadaEn(null);
            }
            tareaRepository.save(tarea);
        }
    }

    // Empareja los campos del tablero por su nombre
    static TableroGitHub empareja(ProyectoGitHub proyecto) {
        TableroGitHub tablero = new TableroGitHub();
        tablero.setProyectoId(proyecto.getId());
        CampoGitHub estado = porNombre(proyecto.getCamposSeleccion(), "status", "estado");
        if (estado != null) {
            tablero.setCampoEstado(estado.getId());
            tablero.setColumnaTodo(opcion(estado, "todo", "to do", "por hacer"));
            tablero.setColumnaProgreso(opcion(estado, "in progress", "en progreso", "doing"));
            tablero.setColumnaHecha(opcion(estado, "done", "hecha", "hecho", "completado"));
        }
        CampoGitHub inicio = porNombre(proyecto.getCamposFecha(), "start date", "start", "inicio", "fecha de inicio");
        CampoGitHub fin = porNombre(proyecto.getCamposFecha(), "target date", "end date", "due date", "end", "fin",
                "fecha de fin");
        tablero.setCampoInicio(inicio == null ? null : inicio.getId());
        tablero.setCampoFin(fin == null ? null : fin.getId());
        CampoGitHub prioridad = porNombre(proyecto.getCamposSeleccion(), "priority", "prioridad");
        if (prioridad != null) {
            tablero.setCampoPrioridad(prioridad.getId());
            tablero.setPrioridadAlta(opcion(prioridad, NOMBRES_PRIORIDAD.get(PrioridadTareaEnum.ALTA)));
            tablero.setPrioridadMedia(opcion(prioridad, NOMBRES_PRIORIDAD.get(PrioridadTareaEnum.MEDIA)));
            tablero.setPrioridadBaja(opcion(prioridad, NOMBRES_PRIORIDAD.get(PrioridadTareaEnum.BAJA)));
        }
        return tablero;
    }

    private static CampoGitHub porNombre(List<CampoGitHub> campos, String... nombres) {
        for (String nombre : nombres) {
            for (CampoGitHub campo : campos) {
                if (campo.getNombre().trim().equalsIgnoreCase(nombre)) {
                    return campo;
                }
            }
        }
        return null;
    }

    // Nombre con el que se muestra una opción del campo de la prioridad: dice a qué prioridad
    // corresponde («P0» → «Alta (P0)»)
    public static String nombreOpcionPrioridad(String nombre) {
        String limpio = limpia(nombre);
        for (PrioridadTareaEnum prioridad : PrioridadTareaEnum.values()) {
            if (NOMBRES_PRIORIDAD.get(prioridad).stream().anyMatch(limpio::equalsIgnoreCase)) {
                return limpio.equalsIgnoreCase(prioridad.getDescripcion())
                        ? nombre : prioridad.getDescripcion() + " (" + nombre + ")";
            }
        }
        return nombre;
    }

    // Nombres de las opciones del campo de la prioridad que corresponden a cada prioridad
    private static final Map<PrioridadTareaEnum, List<String>> NOMBRES_PRIORIDAD = Map.of(
            PrioridadTareaEnum.ALTA, List.of("high", "alta", "p0"),
            PrioridadTareaEnum.MEDIA, List.of("medium", "media", "p1"),
            PrioridadTareaEnum.BAJA, List.of("low", "baja", "p2"));

    // Id de la opción con alguno de esos nombres (sin mayúsculas ni emojis delante)
    private static String opcion(CampoGitHub campo, String... nombres) {
        return opcion(campo, List.of(nombres));
    }

    private static String opcion(CampoGitHub campo, List<String> nombres) {
        for (String nombre : nombres) {
            for (Map.Entry<String, String> opcion : campo.getOpciones().entrySet()) {
                if (limpia(opcion.getKey()).equalsIgnoreCase(nombre)) {
                    return opcion.getValue();
                }
            }
        }
        return null;
    }

    // Nombre de una opción sin los emojis o símbolos que lleve delante («🔥 P0» → «P0»)
    private static String limpia(String nombre) {
        return nombre.replaceAll("^[^\\p{L}\\p{N}]+", "").trim();
    }

    // Lleva al tablero la columna, las fechas y la prioridad de la tarea (añadiéndola si no
    // estaba). Si no se puede (p.ej., sin permiso en el tablero), solo avisa: la issue ya ha cambiado.
    private void enviaTablero(Tarea tarea, IssueGitHub issue, String token, List<String> avisos) {
        TableroGitHub tablero = tarea.getEquipo().getTableroGitHub();
        if (tablero == null) {
            return;
        }
        String proyecto = tablero.getProyectoId();
        try {
            if (tarea.getGithubItemId() == null) {
                if (issue.getNodo() == null) {
                    return;
                }
                tarea.setGithubItemId(api.anadeAlProyecto(token, proyecto, issue.getNodo()));
            }
            String item = tarea.getGithubItemId();
            String columna = columna(tablero, tarea.getEstado());
            if (tablero.getCampoEstado() != null && columna != null) {
                api.cambiaOpcion(token, proyecto, item, tablero.getCampoEstado(), columna);
            }
            if (tablero.getCampoInicio() != null) {
                api.cambiaFecha(token, proyecto, item, tablero.getCampoInicio(), tarea.getFechaInicio());
            }
            if (tablero.getCampoFin() != null) {
                api.cambiaFecha(token, proyecto, item, tablero.getCampoFin(), tarea.getFechaFin());
            }
            // Sin prioridad se vacía el campo. Si el tablero no tiene la opción de su prioridad, no se toca
            String prioridad = opcionPrioridad(tablero, tarea.getPrioridad());
            if (tablero.getCampoPrioridad() != null && (prioridad != null || tarea.getPrioridad() == null)) {
                api.cambiaOpcion(token, proyecto, item, tablero.getCampoPrioridad(), prioridad);
            }
            tarea.setGithubTableroActualizadaEn(LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS));
        } catch (GitHubApiException e) {
            logger.warn("No se ha podido mover la tarjeta de la tarea {}: {}", tarea.getId(), e.getMessage());
            avisos.add("No se ha podido mover la tarjeta del tablero de «" + tarea.getTitulo() + "» ("
                    + e.getMessage() + "). La issue sí ha cambiado");
        }
        tareaRepository.save(tarea);
    }

    private static String columna(TableroGitHub tablero, EstadoTareaEnum estado) {
        switch (estado) {
            case IN_PROGRESS: return tablero.getColumnaProgreso();
            case DONE:
            case DESCARTADA: return tablero.getColumnaHecha();
            default: return tablero.getColumnaTodo();
        }
    }

    private static String opcionPrioridad(TableroGitHub tablero, PrioridadTareaEnum prioridad) {
        if (prioridad == null) {
            return null;
        }
        switch (prioridad) {
            case ALTA: return tablero.getPrioridadAlta();
            case BAJA: return tablero.getPrioridadBaja();
            default: return tablero.getPrioridadMedia();
        }
    }

    // Lee las tarjetas del tablero y pasa a las tareas su columna, sus fechas y su prioridad si
    // han cambiado (y la tarjeta es más reciente que los cambios sin enviar de la tarea). Si la
    // issue está cerrada, manda la issue.
    private void leeTablero(Equipo equipo, String token, List<String> avisos) {
        TableroGitHub tablero = equipo.getTableroGitHub();
        List<TarjetaGitHub> tarjetas;
        try {
            tarjetas = api.tarjetas(token, tablero.getProyectoId());
        } catch (GitHubApiException e) {
            avisos.add("No se ha podido leer el tablero de GitHub (" + e.getMessage() + ")");
            return;
        }
        Map<Integer, Tarea> porIssue = new HashMap<>();
        for (Tarea tarea : tareaRepository.findByEquipoIdAndGithubIssueIsNotNull(equipo.getId())) {
            porIssue.put(tarea.getGithubIssue(), tarea);
        }
        for (TarjetaGitHub tarjeta : tarjetas) {
            Tarea tarea = porIssue.get(tarjeta.getNumero());
            if (tarea == null || !equipo.getGithubRepo().equalsIgnoreCase(tarjeta.getRepo())) {
                continue;
            }
            if (tarea.getGithubItemId() == null) {
                tarea.setGithubItemId(tarjeta.getItemId());
            }
            LocalDateTime cuando = segundos(tarjeta.getActualizadaEn());
            boolean cambiada = cuando == null || tarea.getGithubTableroActualizadaEn() == null
                    || cuando.isAfter(tarea.getGithubTableroActualizadaEn());
            boolean cambiosLocales = tieneCambiosLocales(tarea);
            if (cambiada && (!cambiosLocales || (cuando != null && cuando.isAfter(tarea.getActualizadaEn())))) {
                aplicaTarjeta(tarea, tarjeta, tablero, cambiosLocales);
                tarea.setGithubTableroActualizadaEn(cuando);
                tarea.cambioDeGitHub(cuando == null ? LocalDateTime.now() : cuando);
            }
            tareaRepository.save(tarea);
        }
    }

    private static void aplicaTarjeta(Tarea tarea, TarjetaGitHub tarjeta, TableroGitHub tablero, boolean cambiosLocales) {
        // Una tarea descartada, o hecha con la issue cerrada (sin cambios locales), se queda así
        boolean issueCerrada = !cambiosLocales && tarea.getEstado() == EstadoTareaEnum.DONE;
        if (tablero.getCampoEstado() != null && tarea.getEstado() != EstadoTareaEnum.DESCARTADA && !issueCerrada) {
            String opcion = tarjeta.getOpcion(tablero.getCampoEstado());
            EstadoTareaEnum estado = EstadoTareaEnum.TODO;
            if (opcion != null && opcion.equals(tablero.getColumnaProgreso())) {
                estado = EstadoTareaEnum.IN_PROGRESS;
            } else if (opcion != null && opcion.equals(tablero.getColumnaHecha())) {
                estado = EstadoTareaEnum.DONE;
            }
            tarea.setEstado(estado);
        }
        // Las fechas se guardan aunque el fin quede antes del inicio, para no perder el cambio
        if (tablero.getCampoInicio() != null) {
            tarea.setFechaInicio(tarjeta.getFecha(tablero.getCampoInicio()));
        }
        if (tablero.getCampoFin() != null) {
            tarea.setFechaFin(tarjeta.getFecha(tablero.getCampoFin()));
        }
        if (tablero.getCampoPrioridad() != null) {
            // Una tarjeta sin prioridad deja la tarea sin ella; con una opción desconocida se queda la suya
            String opcion = tarjeta.getOpcion(tablero.getCampoPrioridad());
            if (opcion == null) {
                tarea.setPrioridad(null);
            }
            for (PrioridadTareaEnum prioridad : PrioridadTareaEnum.values()) {
                if (opcion != null && opcion.equals(opcionPrioridad(tablero, prioridad))) {
                    tarea.setPrioridad(prioridad);
                }
            }
        }
    }

    private static String fechasDeLaHuella(Tarea tarea) {
        TableroGitHub tablero = tarea.getEquipo() == null ? null : tarea.getEquipo().getTableroGitHub();
        if (tablero == null || (tablero.getCampoInicio() == null && tablero.getCampoFin() == null)) {
            return "";
        }
        return Objects.toString(tarea.getFechaInicio(), "") + ".." + Objects.toString(tarea.getFechaFin(), "");
    }

    // --- Utilidades ---

    private boolean cambiadaEnGitHub(Tarea tarea, IssueGitHub issue) {
        return tarea.getGithubActualizadaEn() == null || issue.getActualizadaEn() == null
                || segundos(issue.getActualizadaEn()).isAfter(tarea.getGithubActualizadaEn());
    }

    private boolean tieneCambiosLocales(Tarea tarea) {
        return tarea.isGithubPendiente() || !huella(tarea).equals(tarea.getGithubHuella());
    }

    // Resumen de lo que se sincroniza de la tarea
    static String huella(Tarea tarea) {
        String texto = String.join("\n",
                tarea.getTitulo(),
                tarea.getDescripcion() == null ? "" : tarea.getDescripcion(),
                tarea.getEstado().name(),
                String.valueOf(tarea.isDestacada()),
                String.valueOf(tarea.getPrioridad()),
                // Todos sus assignees: los responsables del equipo y los que solo están en GitHub
                Stream.concat(tarea.getResponsables().stream().map(Usuario::getGithubLogin).filter(Objects::nonNull),
                                tarea.getGithubAjenos().stream())
                        .map(l -> l.toLowerCase(Locale.ROOT)).distinct().sorted().collect(Collectors.joining(",")),
                tarea.getCategorias().stream().map(c -> c.getNombre().toLowerCase(Locale.ROOT)).sorted()
                        .collect(Collectors.joining(",")),
                fechasDeLaHuella(tarea),
                tarea.getHito() == null || tarea.getHito().getGithubMilestone() == null ? ""
                        : String.valueOf(tarea.getHito().getGithubMilestone()));
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : hash) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    // GitHub guarda las fechas con segundos
    private static LocalDateTime segundos(LocalDateTime fecha) {
        return fecha == null ? null : fecha.truncatedTo(ChronoUnit.SECONDS);
    }

    private static String recorta(String titulo) {
        if (titulo == null || titulo.isBlank()) {
            return "(sin título)";
        }
        return titulo.length() > MAX_TITULO ? titulo.substring(0, MAX_TITULO) : titulo;
    }

    private static String nombre(Usuario usuario) {
        return usuario.getNombre() != null && !usuario.getNombre().isBlank() ? usuario.getNombre() : usuario.getEmail();
    }

    private Equipo equipo(Long idEquipo) {
        return equipoRepository.findById(idEquipo)
                .orElseThrow(() -> new SincronizacionGitHubException("No existe el equipo " + idEquipo));
    }

    // Token con el que hablar con GitHub: el de quien hace el cambio, si no el de quien dejó el
    // cambio pendiente y si no, el de cualquier miembro vinculado. null si no hay ninguno.
    private String token(Equipo equipo, Long idUsuario, Long idPendiente) {
        for (Long id : Arrays.asList(idUsuario, idPendiente)) {
            if (id != null) {
                Optional<String> token = tokensGitHub.token(id);
                if (token.isPresent()) {
                    return token.get();
                }
            }
        }
        for (Usuario miembro : equipo.getUsuarios().stream()
                .sorted(Comparator.comparing(Usuario::getId)).collect(Collectors.toList())) {
            Optional<String> token = tokensGitHub.token(miembro.getId());
            if (token.isPresent()) {
                return token.get();
            }
        }
        return null;
    }

    // Lo hace en una transacción, sin que se sincronice a la vez el mismo equipo
    private <T> T conCandado(Long idEquipo, Supplier<T> trabajo) {
        ReentrantLock candado = candados.computeIfAbsent(idEquipo, k -> new ReentrantLock());
        try {
            if (!candado.tryLock(30, TimeUnit.SECONDS)) {
                throw new SincronizacionGitHubException("El equipo se está sincronizando con GitHub. Inténtalo de nuevo");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new SincronizacionGitHubException("Sincronización interrumpida");
        }
        try {
            return transaccion.execute(s -> trabajo.get());
        } finally {
            candado.unlock();
        }
    }
}
