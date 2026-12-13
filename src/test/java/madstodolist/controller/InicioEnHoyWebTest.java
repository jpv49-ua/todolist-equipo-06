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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

// La app empieza en Hoy: la raíz lleva a un usuario logeado a su vista Hoy (al administrador, al
// listado de usuarios) y, sin sesión, al login
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class InicioEnHoyWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long registra(String email, boolean admin) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        usuario.setAdmin(admin);
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void laRaizLlevaAlUsuarioLogeadoAHoy() throws Exception {
        // GIVEN
        // Ana logeada
        Long ana = registra("ana@ua", false);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        // WHEN, THEN
        this.mockMvc.perform(get("/"))
                .andExpect(redirectedUrl("/usuarios/" + ana + "/hoy"));
    }

    @Test
    public void laRaizLlevaAlAdministradorAlListadoDeUsuarios() throws Exception {
        // GIVEN
        // El administrador logeado
        Long admin = registra("admin@ua", true);
        when(managerUserSession.usuarioLogeado()).thenReturn(admin);

        // WHEN, THEN
        this.mockMvc.perform(get("/"))
                .andExpect(redirectedUrl("/registrados"));
    }

    @Test
    public void laRaizSinSesionLlevaAlLogin() throws Exception {
        // GIVEN
        // Nadie logeado
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN, THEN
        this.mockMvc.perform(get("/"))
                .andExpect(redirectedUrl("/login"));
    }
}
