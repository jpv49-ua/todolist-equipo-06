package madstodolist.oauth;

// Datos de la cuenta de GitHub o Google con la que ha entrado el usuario.
// githubLogin solo lo tiene GitHub; el email siempre está verificado por el proveedor.
public class CuentaExterna {

    private final String githubLogin;
    private final String email;
    private final String nombre;

    public CuentaExterna(String githubLogin, String email, String nombre) {
        this.githubLogin = githubLogin;
        this.email = email;
        this.nombre = nombre;
    }

    public String getGithubLogin() {
        return githubLogin;
    }

    public String getEmail() {
        return email;
    }

    public String getNombre() {
        return nombre;
    }
}
