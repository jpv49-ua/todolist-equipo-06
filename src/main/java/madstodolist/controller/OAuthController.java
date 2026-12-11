package madstodolist.controller;

import org.springframework.web.bind.annotation.PostMapping;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.github.TokensGitHubException;
import madstodolist.github.TokensGitHub;
import madstodolist.github.TokenGitHub;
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

    @Autowired
    GitHubOAuth gitHubOAuth;

    @Autowired
    TokensGitHub tokensGitHub;

    // La vinculación con GitHub para sincronizar vuelve por el mismo callback que el login;
    // se distingue porque su state empieza por este prefijo
    static final String PREFIJO_VINCULAR = "v.";
    static final String ATRIBUTO_STATE_VINCULAR = ATRIBUTO_STATE + "github-vincular";
    // Adónde volver al terminar de vincular: la página desde la que se pidió (ver Volver)
    static final String ATRIBUTO_VOLVER_VINCULAR = ATRIBUTO_STATE + "github-vincular-volver";

    // URL pública de la app, para la dirección de vuelta que se registra en GitHub y Google
    @Value("${app.url-base:http://localhost:8080}")
    String urlBase;

    private static String stateAleatorio() {
        byte[] bytes = new byte[32];
        ALEATORIO.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean iguales(String esperado, String recibido) {
        return esperado != null && recibido != null && MessageDigest.isEqual(
                esperado.getBytes(StandardCharsets.UTF_8), recibido.getBytes(StandardCharsets.UTF_8));
    }

    // Vincular GitHub desde la cuenta (para sincronizar): pide a GitHub permiso de escritura
    // en los repositorios públicos y en los tableros. Sin APP_CLAVE_CIFRADO, 404.
    @GetMapping("/cuenta/github/vincular")
    public String vincularGitHub(@RequestParam(value="volver", required=false) String volver,
                                 HttpSession session) {
        if (managerUserSession.usuarioLogeado() == null) {
            throw new UsuarioNoLogeadoException();
        }
        if (!tokensGitHub.estaActivo()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La sincronización con GitHub no está configurada");
        }
        String state = PREFIJO_VINCULAR + stateAleatorio();
        session.setAttribute(ATRIBUTO_STATE_VINCULAR, state);
        session.setAttribute(ATRIBUTO_VOLVER_VINCULAR, Volver.seguro(volver, "/cuenta"));
        return "redirect:" + gitHubOAuth.urlVinculacion(redirectUri("github"), state);
    }

    @PostMapping("/cuenta/github/desvincular")
    public String desvincularGitHub(RedirectAttributes flash) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        tokensGitHub.borra(idUsuario);
        flash.addFlashAttribute("mensaje", "GitHub desvinculado: ya no se sincronizará nada a tu nombre");
        return "redirect:/cuenta";
    }

    // Vuelta de GitHub tras vincular: guarda el token del usuario logeado
    private String terminarVinculacion(String code, String state, String error, HttpSession session,
                                       RedirectAttributes flash) {
        String stateEsperado = (String) session.getAttribute(ATRIBUTO_STATE_VINCULAR);
        session.removeAttribute(ATRIBUTO_STATE_VINCULAR);
        String volver = Volver.seguro((String) session.getAttribute(ATRIBUTO_VOLVER_VINCULAR), "/cuenta");
        session.removeAttribute(ATRIBUTO_VOLVER_VINCULAR);
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            return volverAlLogin(flash, "Inicia sesión para vincular GitHub");
        }
        if (error != null || code == null) {
            flash.addFlashAttribute("error", "No se ha vinculado GitHub");
            return "redirect:" + volver;
        }
        if (!iguales(stateEsperado, state)) {
            flash.addFlashAttribute("error", "La vinculación con GitHub ha caducado o no es válida. Inténtalo de nuevo");
            return "redirect:" + volver;
        }
        try {
            TokenGitHub token = gitHubOAuth.obtenTokenVinculacion(code, redirectUri("github"));
            tokensGitHub.guarda(idUsuario, token);
            flash.addFlashAttribute("mensaje", "GitHub vinculado: lo que cambies en los equipos sincronizados "
                    + "saldrá en GitHub a nombre de @" + token.getLogin());
        } catch (OAuthException | TokensGitHubException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:" + volver;
    }

    @GetMapping("/login/{id}")
    public String iniciar(@PathVariable String id, HttpSession session) {
        ProveedorOAuth proveedor = proveedor(id);

        String state = stateAleatorio();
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
        if ("github".equals(id) && state != null && state.startsWith(PREFIJO_VINCULAR)) {
            return terminarVinculacion(code, state, error, session, flash);
        }
        String stateEsperado = (String) session.getAttribute(ATRIBUTO_STATE + id);
        session.removeAttribute(ATRIBUTO_STATE + id);

        if (error != null || code == null) {
            // p.ej. access_denied si el usuario pulsa «Cancelar» en GitHub o Google
            return volverAlLogin(flash, "No se ha iniciado sesión con " + proveedor.getNombre());
        }
        if (!iguales(stateEsperado, state)) {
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
