package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import javax.servlet.http.Cookie;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Cuenta, editar perfil y cambiar contraseña en inglés (cookie «idioma» = en)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaCuentaWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long usuarioLogeadoBD(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre("Ana García");
        usuario.setPassword("12345678");
        Long id = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(id);
        return id;
    }

    @Test
    public void laCuentaSaleEnIngles() throws Exception {
        // GIVEN
        // Un usuario logeado con contraseña
        usuarioLogeadoBD("ana@ua");

        // WHEN, THEN
        // la página de la cuenta sale en inglés
        this.mockMvc.perform(get("/cuenta").cookie(INGLES))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("<title>Account</title>"),
                        containsString("<h2 class=\"mb-0\">Account</h2>"),
                        containsString("<th>Name</th>"),
                        containsString("<th>Date of birth</th>"),
                        containsString(">Edit profile</a>"),
                        containsString(">Change password</a>"))))
                .andExpect(content().string(not(containsString("Fecha de nacimiento"))));
    }

    @Test
    public void laCuentaDeUnUsuarioSinContrasenyaSaleEnIngles() throws Exception {
        // GIVEN
        // Un usuario que entra con Google y no tiene contraseña
        Long id = usuarioService.loginExterno(UsuarioService.ProveedorLogin.GOOGLE, null, "eva@ua", "Eva").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(id);

        // WHEN, THEN
        // se le ofrece crear una contraseña, en inglés
        this.mockMvc.perform(get("/cuenta").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString(">Create password</a>"),
                        containsString("You sign in with GitHub or Google."))));
        this.mockMvc.perform(get("/cuenta/contrasena").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Create password</title>"),
                        containsString(">New password</label>"),
                        not(containsString("Current password")))));
    }

    @Test
    public void editarPerfilSaleEnIngles() throws Exception {
        // GIVEN
        // Un usuario logeado
        usuarioLogeadoBD("ana@ua");

        // WHEN, THEN
        // el formulario sale en inglés
        this.mockMvc.perform(get("/cuenta/editar").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Edit profile</title>"),
                        containsString(">Email</label>"),
                        containsString(">Name</label>"),
                        containsString(">Date of birth</label>"),
                        containsString(">Save changes</button>"),
                        containsString(">Cancel</a>"))));
    }

    @Test
    public void losMensajesDeEditarPerfilSalenEnIngles() throws Exception {
        // GIVEN
        // Un usuario logeado y otro con el email b@ua
        usuarioLogeadoBD("ana@ua");
        UsuarioData otro = new UsuarioData();
        otro.setEmail("b@ua");
        otro.setPassword("1");
        usuarioService.registrar(otro);

        // WHEN, THEN
        // el error de validación, el del servicio y el aviso de guardado salen en inglés
        this.mockMvc.perform(post("/cuenta/editar").cookie(INGLES).param("email", "").param("nombre", "Ana"))
                .andExpect(content().string(containsString("The email cannot be empty")));
        this.mockMvc.perform(post("/cuenta/editar").cookie(INGLES).param("email", "b@ua").param("nombre", "Ana"))
                .andExpect(content().string(containsString("The email b@ua is already registered")));
        this.mockMvc.perform(post("/cuenta/editar").cookie(INGLES).param("email", "ana2@ua").param("nombre", "Ana"))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("mensaje", "Profile updated"));
    }

    @Test
    public void cambiarContrasenyaSaleEnIngles() throws Exception {
        // GIVEN
        // Un usuario logeado con contraseña
        usuarioLogeadoBD("ana@ua");

        // WHEN, THEN
        // el formulario sale en inglés
        this.mockMvc.perform(get("/cuenta/contrasena").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Change password</title>"),
                        containsString(">Current password</label>"),
                        containsString(">New password</label>"),
                        containsString(">Repeat new password</label>"),
                        containsString(">Change password</button>"))));
    }

    @Test
    public void losMensajesDeCambiarContrasenyaSalenEnIngles() throws Exception {
        // GIVEN
        // Un usuario logeado con la contraseña 12345678
        usuarioLogeadoBD("ana@ua");

        // WHEN, THEN
        // cada error y el aviso de cambio salen en inglés
        this.mockMvc.perform(post("/cuenta/contrasena").cookie(INGLES).param("passwordActual", "12345678")
                        .param("passwordNueva", "a").param("passwordNuevaRepetida", "b"))
                .andExpect(content().string(containsString("The new passwords do not match")));
        this.mockMvc.perform(post("/cuenta/contrasena").cookie(INGLES).param("passwordActual", "mala")
                        .param("passwordNueva", "a").param("passwordNuevaRepetida", "a"))
                .andExpect(content().string(containsString("The current password is not correct")));
        this.mockMvc.perform(post("/cuenta/contrasena").cookie(INGLES).param("passwordActual", "12345678")
                        .param("passwordNueva", "").param("passwordNuevaRepetida", ""))
                .andExpect(content().string(containsString("The new password cannot be empty")));
        this.mockMvc.perform(post("/cuenta/contrasena").cookie(INGLES).param("passwordActual", "12345678")
                        .param("passwordNueva", "12345678").param("passwordNuevaRepetida", "12345678"))
                .andExpect(content().string(containsString("The new password must be different from the current one")));
        this.mockMvc.perform(post("/cuenta/contrasena").cookie(INGLES).param("passwordActual", "12345678")
                        .param("passwordNueva", "nueva").param("passwordNuevaRepetida", "nueva"))
                .andExpect(redirectedUrl("/cuenta"))
                .andExpect(flash().attribute("mensaje", "Password changed"));
    }

    @Test
    public void losErroresDeServicioSiguenEnEspanyolSinCookie() throws Exception {
        // GIVEN
        // Un usuario logeado, sin la cookie del idioma
        usuarioLogeadoBD("ana@ua");

        // WHEN, THEN
        // el error del servicio sale con el mismo texto en español de siempre
        this.mockMvc.perform(post("/cuenta/contrasena").param("passwordActual", "mala")
                        .param("passwordNueva", "a").param("passwordNuevaRepetida", "a"))
                .andExpect(content().string(containsString("La contraseña actual no es correcta")));
    }
}
