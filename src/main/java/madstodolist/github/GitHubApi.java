package madstodolist.github;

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
}
