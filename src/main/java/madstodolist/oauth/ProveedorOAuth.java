package madstodolist.oauth;

import madstodolist.service.UsuarioService.ProveedorLogin;

// Proveedor con el que se puede iniciar sesión mediante OAuth 2.0 (flujo «authorization code»):
//  1. La app redirige al usuario a urlAutorizacion(...).
//  2. El proveedor le pide permiso y vuelve a la app (redirectUri) con un código.
//  3. obtenCuenta(...) cambia el código por un token y lee con él la cuenta del usuario.
//     El token no se guarda.
public interface ProveedorOAuth {

    // Nombre en las URL: /login/{id} y /login/{id}/callback
    String getId();

    // Nombre que se muestra en el botón: «Entrar con {nombre}»
    String getNombre();

    ProveedorLogin getProveedorLogin();

    // Solo está activo si se han configurado su client id y su client secret
    boolean isConfigurado();

    String urlAutorizacion(String redirectUri, String state);

    CuentaExterna obtenCuenta(String codigo, String redirectUri);
}
