package madstodolist.github;

import java.time.LocalDateTime;

// Token de GitHub de un usuario para sincronizar, con su refresh token y cuándo caducan
// (null: no caduca). Con «Expire user access tokens» activado en la OAuth App, el token
// dura 8 horas y el refresh token 6 meses.
public class TokenGitHub {

    private final String login;
    private final String acceso;
    private final String refresh;
    private final LocalDateTime caduca;
    private final LocalDateTime refreshCaduca;

    public TokenGitHub(String login, String acceso, String refresh, LocalDateTime caduca, LocalDateTime refreshCaduca) {
        this.login = login;
        this.acceso = acceso;
        this.refresh = refresh;
        this.caduca = caduca;
        this.refreshCaduca = refreshCaduca;
    }

    // Usuario de GitHub del token (puede ser null en una renovación)
    public String getLogin() { return login; }

    public String getAcceso() { return acceso; }

    public String getRefresh() { return refresh; }

    public LocalDateTime getCaduca() { return caduca; }

    public LocalDateTime getRefreshCaduca() { return refreshCaduca; }

    // No se imprime el token en los logs
    @Override
    public String toString() {
        return "TokenGitHub{login=" + login + ", caduca=" + caduca + "}";
    }
}
