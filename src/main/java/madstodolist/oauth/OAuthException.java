package madstodolist.oauth;

// Error al hablar con GitHub o Google durante el inicio de sesión.
// El mensaje se muestra al usuario en la página de login.
public class OAuthException extends RuntimeException {

    public OAuthException(String mensaje) {
        super(mensaje);
    }

    public OAuthException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }
}
