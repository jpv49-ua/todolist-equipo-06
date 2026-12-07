package madstodolist.github;

// GitHub no responde, rechaza la petición o no encuentra lo que se pide
public class GitHubApiException extends RuntimeException {

    public GitHubApiException(String message) {
        super(message);
    }

    public GitHubApiException(String message, Throwable cause) {
        super(message, cause);
    }
}
