package madstodolist.oauth;

import madstodolist.service.ExcepcionConCodigo;

// Error al hablar con GitHub o Google durante el inicio de sesión.
// El mensaje se muestra al usuario en la página de login, en su idioma si lleva código.
public class OAuthException extends ExcepcionConCodigo {

    public OAuthException(String mensaje) {
        super(mensaje);
    }

    public OAuthException(String mensaje, Throwable causa) {
        super(mensaje, causa);
    }

    public OAuthException(String codigo, Object[] argumentos) {
        super(codigo, argumentos);
    }

    public OAuthException(String codigo, Object[] argumentos, Throwable causa) {
        super(codigo, argumentos, causa);
    }
}
