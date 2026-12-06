package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.oauth.CuentaExterna;
import madstodolist.oauth.OAuthException;
import madstodolist.oauth.ProveedorOAuth;
import madstodolist.oauth.ProveedoresOAuth;
import madstodolist.service.UsuarioService;
import madstodolist.service.UsuarioServiceException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

// Inicio de sesión con GitHub y Google (OAuth 2.0, flujo «authorization code»).
// Al terminar se inicia la sesión igual que con email y contraseña (ManagerUserSession).
// Si un proveedor no está configurado, sus rutas dan 404 y su botón no sale en el login.
@Controller
public class OAuthController {

    // Atributo de la sesión con el valor aleatorio (state) que se envía al proveedor y que
    // tiene que volver igual: así nadie puede colar en nuestra sesión un login ajeno (CSRF)
    static final String ATRIBUTO_STATE = "oauthState-";

    private static final SecureRandom ALEATORIO = new SecureRandom();

    @Autowired
    ProveedoresOAuth proveedoresOAuth;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    ManagerUserSession managerUserSession;

    // URL pública de la app, para la dirección de vuelta que se registra en GitHub y Google
    @Value("${app.url-base:http://localhost:8080}")
    String urlBase;

    @GetMapping("/login/{id}")
    public String iniciar(@PathVariable String id, HttpSession session) {
        ProveedorOAuth proveedor = proveedor(id);

        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        session.setAttribute(ATRIBUTO_STATE + id, state);

        return "redirect:" + proveedor.urlAutorizacion(redirectUri(id), state);
    }

    @GetMapping("/login/{id}/callback")
    public String volver(@PathVariable String id,
                         @RequestParam(required = false) String code,
                         @RequestParam(required = false) String state,
                         @RequestParam(required = false) String error,
                         HttpServletRequest request, RedirectAttributes flash) {
        ProveedorOAuth proveedor = proveedor(id);

        // El state solo vale una vez
        HttpSession session = request.getSession();
        String stateEsperado = (String) session.getAttribute(ATRIBUTO_STATE + id);
        session.removeAttribute(ATRIBUTO_STATE + id);

        if (error != null || code == null) {
            // p.ej. access_denied si el usuario pulsa «Cancelar» en GitHub o Google
            return volverAlLogin(flash, "No se ha iniciado sesión con " + proveedor.getNombre());
        }
        if (stateEsperado == null || state == null || !MessageDigest.isEqual(
                stateEsperado.getBytes(StandardCharsets.UTF_8), state.getBytes(StandardCharsets.UTF_8))) {
            return volverAlLogin(flash, "El inicio de sesión con " + proveedor.getNombre()
                    + " ha caducado o no es válido. Inténtalo de nuevo");
        }

        UsuarioData usuario;
        try {
            CuentaExterna cuenta = proveedor.obtenCuenta(code, redirectUri(id));
            usuario = usuarioService.loginExterno(proveedor.getProveedorLogin(),
                    cuenta.getGithubLogin(), cuenta.getEmail(), cuenta.getNombre());
        } catch (OAuthException | UsuarioServiceException e) {
            return volverAlLogin(flash, e.getMessage());
        }

        if (usuario.isBloqueado())
            return volverAlLogin(flash, "El usuario está bloqueado, contacta con el administrador");

        // Nuevo identificador de sesión al entrar, para que no se pueda reutilizar el de antes
        request.changeSessionId();
        managerUserSession.logearUsuario(usuario.getId());
        return LoginController.paginaInicial(usuario);
    }

    private ProveedorOAuth proveedor(String id) {
        return proveedoresOAuth.configurado(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "No se puede entrar con " + id));
    }

    private String redirectUri(String id) {
        return urlBase.replaceAll("/+$", "") + "/login/" + id + "/callback";
    }

    private String volverAlLogin(RedirectAttributes flash, String mensaje) {
        flash.addFlashAttribute("error", mensaje);
        return "redirect:/login";
    }
}
