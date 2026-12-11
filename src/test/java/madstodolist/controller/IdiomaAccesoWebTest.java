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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Menú, acerca de, login y registro en inglés (cookie «idioma» = en)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaAccesoWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private UsuarioData addUsuarioBD(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario);
    }

    @Test
    public void elMenuDeUnUsuarioLogeadoSaleEnIngles() throws Exception {
        // GIVEN
        // Un usuario logeado con la app en inglés
        Long id = addUsuarioBD("ana@ua", "Ana García").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(id);

        // WHEN, THEN
        // las opciones del menú, la barra inferior y el botón de tema salen en inglés
        this.mockMvc.perform(get("/about").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("aria-label=\"Main menu\""),
                        containsString("href=\"/usuarios/" + id + "/tareas\">Tasks</a>"),
                        containsString(">Starred</a>"),
                        containsString(">Calendar</a>"),
                        containsString(">Teams</a>"),
                        containsString(">My categories</a>"),
                        containsString(">Categories</a>"),
                        containsString("href=\"/cuenta\">Account</a>"),
                        containsString(">Log out Ana García</a>"),
                        containsString("aria-label=\"Quick links\""),
                        containsString("title=\"New task\""),
                        containsString("aria-label=\"Switch to dark mode\""),
                        containsString("data-texto-oscuro=\"Switch to dark mode\""),
                        containsString("data-texto-claro=\"Switch to light mode\""),
                        containsString(">Change theme</span>"))))
                .andExpect(content().string(not(containsString("Cerrar sesión"))));
    }

    @Test
    public void elBotonDeTemaRecibeSusTextosEnEspanyol() throws Exception {
        // GIVEN
        // Ningún usuario logeado, sin cookie de idioma
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN, THEN
        // tema.js recibe sus textos en español por atributos data-
        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(allOf(
                        containsString("data-texto-oscuro=\"Cambiar a modo oscuro\""),
                        containsString("data-texto-claro=\"Cambiar a modo claro\""))));
    }

    @Test
    public void elMenuSinUsuarioYAcercaDeSalenEnIngles() throws Exception {
        // GIVEN
        // Ningún usuario logeado, con la app en inglés
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN, THEN
        // el menú y la página acerca de salen en inglés
        this.mockMvc.perform(get("/about").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>About</title>"),
                        containsString("href=\"/login\">Log in</a>"),
                        containsString("href=\"/registro\">Sign up</a>"),
                        containsString("Developed by Nuria, Jose Antonio, Jesús, Zakaria"),
                        containsString("Version 1.4.0-SNAPSHOT"),
                        containsString("Release date: "),
                        containsString("Profile: "),
                        containsString("Database: "))))
                .andExpect(content().string(not(containsString("Desarrollada por"))));
    }

    @Test
    public void elLoginSaleEnIngles() throws Exception {
        // WHEN, THEN
        // el formulario de login sale en inglés
        this.mockMvc.perform(get("/login").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Log in</title>"),
                        containsString("<h1 class=\"h3 mb-4\">Log in</h1>"),
                        containsString(">User</label>"),
                        containsString("placeholder=\"Email\""),
                        containsString(">Password</label>"),
                        containsString("Go to sign up"),
                        containsString(">About</a>"))))
                .andExpect(content().string(not(containsString("Contraseña"))));
    }

    @Test
    public void losErroresDelLoginSalenEnIngles() throws Exception {
        // GIVEN
        // Un usuario registrado, otro bloqueado y otro sin contraseña (entra con Google)
        addUsuarioBD("ana@ua", "Ana");
        Long bloqueado = addUsuarioBD("luis@ua", "Luis").getId();
        usuarioService.setBloqueoUsuario(bloqueado, true);
        usuarioService.loginExterno(UsuarioService.ProveedorLogin.GOOGLE, null, "eva@ua", "Eva");

        // WHEN, THEN
        // cada error del login sale en inglés
        this.mockMvc.perform(post("/login").cookie(INGLES).param("eMail", "nadie@ua").param("password", "x"))
                .andExpect(content().string(containsString("This user does not exist")));
        this.mockMvc.perform(post("/login").cookie(INGLES).param("eMail", "ana@ua").param("password", "mala"))
                .andExpect(content().string(containsString("Wrong password")));
        this.mockMvc.perform(post("/login").cookie(INGLES).param("eMail", "luis@ua").param("password", "12345678"))
                .andExpect(content().string(containsString("This user is blocked, contact the administrator")));
        this.mockMvc.perform(post("/login").cookie(INGLES).param("eMail", "eva@ua").param("password", "x"))
                .andExpect(content().string(containsString("This user has no password")));
    }

    @Test
    public void elRegistroSaleEnIngles() throws Exception {
        // WHEN, THEN
        // el formulario de registro sale en inglés
        this.mockMvc.perform(get("/registro").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Sign up</title>"),
                        containsString("Sign up as a new user"),
                        containsString(">Email</label>"),
                        containsString(">Name</label>"),
                        containsString(">Password</label>"),
                        containsString(">Date of birth</label>"),
                        containsString("Register as administrator"),
                        containsString("Go to log in"))))
                .andExpect(content().string(not(containsString("Nombre"))));
    }

    @Test
    public void losErroresDeValidacionDelRegistroSalenEnIngles() throws Exception {
        // WHEN
        // se envía el registro con un email y una fecha mal escritos
        this.mockMvc.perform(post("/registro").cookie(INGLES)
                        .param("email", "esto-no-es-un-email")
                        .param("password", "123")
                        .param("fechaNacimiento", "ayer"))
                // THEN
                // los errores salen en inglés
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("The email must look like user@domain"),
                        containsString("The date must be in dd-mm-yyyy format"))));
    }

    @Test
    public void losErroresDelRegistroSalenEnIngles() throws Exception {
        // GIVEN
        // Un usuario administrador ya registrado
        UsuarioData admin = new UsuarioData();
        admin.setEmail("admin@ua");
        admin.setPassword("admin");
        admin.setAdmin(true);
        usuarioService.registrar(admin);

        // WHEN, THEN
        // registrarse con su email o como otro administrador da un error en inglés
        this.mockMvc.perform(post("/registro").cookie(INGLES).param("email", "admin@ua").param("password", "1"))
                .andExpect(content().string(containsString("The user admin@ua already exists")));
        this.mockMvc.perform(post("/registro").cookie(INGLES).param("email", "otro@ua").param("password", "1")
                        .param("admin", "true"))
                .andExpect(content().string(containsString("There is already an administrator")));
    }
}
