package madstodolist.github;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// Lo que la sincronización usa de la API de GitHub, siempre con el token de un usuario.
// Si GitHub no responde o rechaza la petición, GitHubApiException.
public interface GitHubApi {

    // El repositorio «dueño/nombre», con el permiso de escritura del usuario del token
    RepoGitHub repositorio(String token, String repo);

    // Los repositorios públicos del usuario (suyos, de sus organizaciones o en los que colabora)
    // en los que puede escribir, los últimos en los que se ha subido algo primero
    List<RepoGitHub> reposConEscritura(String token);

    // Las issues del repositorio (abiertas y cerradas, sin las pull requests), solo las que han
    // cambiado desde esa fecha (null: todas)
    List<IssueGitHub> issues(String token, String repo, LocalDateTime desde);

    IssueGitHub issue(String token, String repo, int numero);

    IssueGitHub creaIssue(String token, String repo, DatosIssue datos);

    IssueGitHub actualizaIssue(String token, String repo, int numero, DatosIssue datos);

    // --- Labels y milestones ---

    List<LabelGitHub> labels(String token, String repo);

    // Color en hexadecimal sin #
    LabelGitHub creaLabel(String token, String repo, String nombre, String color);

    void borraLabel(String token, String repo, String nombre);

    // Todos, abiertos y cerrados
    List<MilestoneGitHub> milestones(String token, String repo);

    MilestoneGitHub creaMilestone(String token, String repo, DatosMilestone datos);

    MilestoneGitHub actualizaMilestone(String token, String repo, int numero, DatosMilestone datos);

    void borraMilestone(String token, String repo, int numero);

    // Número de la pull request mergeada que cerró la issue la última vez (null si se cerró de otra forma)
    Integer prQueCerro(String token, String repo, int numero);

    // --- Tableros de GitHub Projects (API GraphQL) ---

    // Proyectos abiertos vinculados al repositorio (solo id, título y dirección)
    List<ProyectoGitHub> proyectosDelRepo(String token, String repo);

    // El tablero de esa dirección (https://github.com/users/<dueño>/projects/<n> o .../orgs/...),
    // con sus campos de selección y de fecha
    ProyectoGitHub proyecto(String token, String url);

    // Todas sus tarjetas de issues (no los borradores)
    List<TarjetaGitHub> tarjetas(String token, String proyectoId);

    // Añade la issue (por su node_id) al tablero, si no estaba, y devuelve su tarjeta
    String anadeAlProyecto(String token, String proyectoId, String issueNodo);

    // Elige una opción de un campo de selección de la tarjeta (null: lo vacía)
    void cambiaOpcion(String token, String proyectoId, String itemId, String campoId, String opcionId);

    // Pone una fecha en un campo de fecha de la tarjeta (null: lo vacía)
    void cambiaFecha(String token, String proyectoId, String itemId, String campoId, LocalDate fecha);
}
