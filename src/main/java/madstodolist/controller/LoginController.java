package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.config.Mensajes;
import madstodolist.dto.LoginData;
import madstodolist.dto.RegistroData;
import madstodolist.dto.UsuarioData;
import madstodolist.oauth.ProveedorOAuth;
import madstodolist.oauth.ProveedoresOAuth;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

import javax.servlet.http.HttpSession;
import javax.validation.Valid;
import java.util.List;

@Controller
public class LoginController {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    Mensajes mensajes;

    @Autowired
    ProveedoresOAuth proveedoresOAuth;

    // Botones «Entrar con GitHub / Google» del login y del registro.
    // Solo salen los proveedores configurados (ver OAuthController)
    @ModelAttribute("proveedoresOAuth")
    public List<ProveedorOAuth> proveedoresOAuth() {
        return proveedoresOAuth.configurados();
    }

    // La raíz: con sesión, a la página de inicio del usuario (Hoy); sin sesión, al login
    @GetMapping("/")
    public String home(Model model) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario == null ? null : usuarioService.findById(idUsuario);
        return usuario == null ? "redirect:/login" : paginaInicial(usuario);
    }

    @GetMapping("/login")
    public String loginForm(Model model) {
        model.addAttribute("loginData", new LoginData());
        return "formLogin";
    }

    @PostMapping("/login")
    public String loginSubmit(@ModelAttribute LoginData loginData, Model model, HttpSession session) {

        // Llamada al servicio para comprobar si el login es correcto
        UsuarioService.LoginStatus loginStatus = usuarioService.login(loginData.geteMail(), loginData.getPassword());

        if (loginStatus == UsuarioService.LoginStatus.LOGIN_OK) {
            UsuarioData usuario = usuarioService.findByEmail(loginData.geteMail());

            managerUserSession.logearUsuario(usuario.getId());
            return paginaInicial(usuario);
        } else if (loginStatus == UsuarioService.LoginStatus.USER_NOT_FOUND) {
            model.addAttribute("error", mensajes.texto("login.error.noExiste"));
            return "formLogin";
        } else if (loginStatus == UsuarioService.LoginStatus.ERROR_PASSWORD) {
            model.addAttribute("error", mensajes.texto("login.error.password"));
            return "formLogin";
        } else if (loginStatus == UsuarioService.LoginStatus.SIN_PASSWORD) {
            model.addAttribute("error", mensajes.texto("login.error.sinPassword"));
            return "formLogin";
        } else if (loginStatus == UsuarioService.LoginStatus.USER_BLOCKED) {
            model.addAttribute("error", mensajes.texto("login.error.bloqueado"));
            return "formLogin";
        }
        return "formLogin";
    }

    @GetMapping("/registro")
    public String registroForm(Model model) {
        model.addAttribute("registroData", new RegistroData());
        model.addAttribute("existeAdmin", usuarioService.existeAdministrador());
        return "formRegistro";
    }

   @PostMapping("/registro")
   public String registroSubmit(@Valid RegistroData registroData, BindingResult result, Model model) {

        boolean existeAdmin = usuarioService.existeAdministrador();
        model.addAttribute("existeAdmin", existeAdmin);

        if (result.hasErrors()) {
            return "formRegistro";
        }

        if (usuarioService.findByEmail(registroData.getEmail()) != null) {
            model.addAttribute("registroData", registroData);
            model.addAttribute("error", mensajes.texto("registro.error.existe", registroData.getEmail()));
            return "formRegistro";
        }

        if (registroData.isAdmin() && existeAdmin) {
            model.addAttribute("registroData", registroData);
            model.addAttribute("error", mensajes.texto("registro.error.admin"));
            return "formRegistro";
        }

        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(registroData.getEmail());
        usuario.setPassword(registroData.getPassword());
        usuario.setFechaNacimiento(registroData.getFechaNacimiento());
        usuario.setNombre(registroData.getNombre());
        usuario.setAdmin(registroData.isAdmin());

        // Una vez registrado, el usuario entra directamente en la aplicación
        UsuarioData usuarioNuevo = usuarioService.registrar(usuario);
        managerUserSession.logearUsuario(usuarioNuevo.getId());
        return paginaInicial(usuarioNuevo);
   }

   // El administrador entra directamente al listado de usuarios
   // y el resto de usuarios a su vista Hoy (lo que vence hoy y esta semana)
   static String paginaInicial(UsuarioData usuario) {
        if (usuario.isAdmin())
            return "redirect:/registrados";
        return "redirect:/usuarios/" + usuario.getId() + "/hoy";
   }

   @GetMapping("/logout")
   public String logout(HttpSession session) {
        managerUserSession.logout();
        return "redirect:/login";
   }
}
