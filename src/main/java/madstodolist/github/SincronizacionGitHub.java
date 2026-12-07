package madstodolist.github;

import madstodolist.model.*;
import madstodolist.repository.CategoriaRepository;
import madstodolist.repository.EquipoRepository;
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
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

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
            LocalDateTime limite = ahora.minusDays(DIAS_CERRADAS);
            issues.stream()
                    .filter(i -> i.isAbierta() || (i.getCerradaEn() != null && i.getCerradaEn().isAfter(limite)))
                    .sorted(Comparator.comparingInt(IssueGitHub::getNumero))
                    .forEach(i -> importa(equipo, i));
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
            logger.info("Equipo {} desconectado de {}", idEquipo, equipo.getGithubRepo());
            equipo.setGithubRepo(null);
            equipo.setGithubSincronizadoEn(null);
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
        if (tarea.getEstado() == EstadoTareaEnum.IN_PROGRESS) {
            labels.add(LABEL_EN_PROGRESO);
        }
        labels.add(PREFIJO_PRIORIDAD + tarea.getPrioridad().getDescripcion().toLowerCase(Locale.ROOT));
        if (actual != null) {
            actual.getAssignees().stream()
                    .filter(a -> !loginsEquipo.contains(a.toLowerCase(Locale.ROOT)))
                    .forEach(assignees::add);
            actual.getLabels().stream()
                    .filter(l -> !categoriasEquipo.contains(l.toLowerCase(Locale.ROOT)) && !esLabelDeLaApp(l))
                    .forEach(labels::add);
        }
        boolean abierta = abierta(tarea.getEstado());
        return new DatosIssue(tarea.getTitulo(), tarea.getDescripcion() == null ? "" : tarea.getDescripcion(),
                abierta, abierta ? null : motivoCierre(tarea.getEstado()), assignees, labels);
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
                issues = api.issues(token, equipo.getGithubRepo(), desde);
            } catch (GitHubApiException e) {
                throw new SincronizacionGitHubException(e.getMessage());
            }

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
                        importa(equipo, issue);
                    }
                } else if (cambiadaEnGitHub(tarea, issue)
                        && (!tieneCambiosLocales(tarea) || segundos(issue.getActualizadaEn()).isAfter(tarea.getActualizadaEn()))) {
                    aplica(tarea, issue);
                    marcaSincronizada(tarea, issue);
                }
            }
            for (Tarea tarea : tareaRepository.findByEquipoIdOrderByIdAsc(idEquipo)) {
                envia(tarea, null, avisos);
            }
            equipo.setGithubSincronizadoEn(inicio);
            equipoRepository.save(equipo);
            return avisos;
        });
    }

    // Crea la tarea de una issue
    private void importa(Equipo equipo, IssueGitHub issue) {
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
        tareaRepository.save(tarea);
        marcaSincronizada(tarea, issue);
    }

    // Pasa a la tarea lo que tiene la issue
    private void aplica(Tarea tarea, IssueGitHub issue) {
        Equipo equipo = tarea.getEquipo();
        tarea.setTitulo(recorta(issue.getTitulo()));
        tarea.setDescripcion(issue.getCuerpo() == null || issue.getCuerpo().isEmpty() ? null : issue.getCuerpo());

        Set<String> labels = issue.getLabels().stream().map(l -> l.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        if (!issue.isAbierta()) {
            tarea.setEstado(SIN_HACER.equals(issue.getMotivoCierre()) ? EstadoTareaEnum.DESCARTADA : EstadoTareaEnum.DONE);
        } else {
            tarea.setEstado(labels.contains(LABEL_EN_PROGRESO) ? EstadoTareaEnum.IN_PROGRESS : EstadoTareaEnum.TODO);
        }
        tarea.setDestacada(labels.contains(LABEL_DESTACADA));
        PrioridadTareaEnum prioridad = PrioridadTareaEnum.MEDIA;
        for (PrioridadTareaEnum p : PrioridadTareaEnum.values()) {
            if (labels.contains(PREFIJO_PRIORIDAD + p.getDescripcion().toLowerCase(Locale.ROOT))) {
                prioridad = p;
            }
        }
        tarea.setPrioridad(prioridad);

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

        tarea.cambioDeGitHub(issue.getActualizadaEn() == null ? LocalDateTime.now() : segundos(issue.getActualizadaEn()));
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
                tarea.getPrioridad().name(),
                tarea.getResponsables().stream().map(Usuario::getGithubLogin).filter(Objects::nonNull)
                        .map(l -> l.toLowerCase(Locale.ROOT)).sorted().collect(Collectors.joining(",")),
                tarea.getCategorias().stream().map(c -> c.getNombre().toLowerCase(Locale.ROOT)).sorted()
                        .collect(Collectors.joining(",")));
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
