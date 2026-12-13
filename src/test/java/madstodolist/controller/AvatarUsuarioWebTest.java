package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.AvatarMiembro;
import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class AvatarUsuarioWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private UsuarioData addUsuarioBD(String email, String nombre, boolean admin) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        usuario.setAdmin(admin);
        return usuarioService.registrar(usuario);
    }

    @Test
    public void elMenuLateralMuestraElAvatarDelUsuarioLogeado() throws Exception {

        UsuarioData usuario = addUsuarioBD("ana.garcia@ua", "Ana García", false);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());


        //Las dos iniciales y el color que le toca por id, no la inicial suelta de antes
        this.mockMvc.perform(get("/cuenta"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("avatar-menu"),
                        containsString("avatar-color-" + AvatarMiembro.color(usuario.getId())),
                        containsString(">AG<"))));
    }

    @Test
    public void laPaginaDeCuentaMuestraSuPropioAvatarAdemasDelDelMenu() throws Exception {

        UsuarioData usuario = addUsuarioBD("ana.garcia@ua", "Ana García", false);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());

        String html = this.mockMvc.perform(get("/cuenta"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        //Uno en el menú lateral y otro junto al título
        assertThat(html.split("avatar-menu", -1).length - 1).isEqualTo(2);
    }

    @Test
    public void elListadoDeUsuariosMuestraElAvatarDeCadaUno() throws Exception {

        UsuarioData admin = addUsuarioBD("admin@ua", "Adri Admin", true);
        addUsuarioBD("ana.garcia@ua", "Ana García", false);
        addUsuarioBD("bea.lopez@ua", "Bea López", false);
        when(managerUserSession.usuarioLogeado()).thenReturn(admin.getId());

        this.mockMvc.perform(get("/registrados"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString(">AG<"),
                        containsString(">BL<"))));
    }

    @Test
    public void elAvatarDeUnUsuarioSinNombreSaleDeSuEmail() throws Exception {

        UsuarioData usuario = addUsuarioBD("pepe@ua", null, false);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());

        this.mockMvc.perform(get("/cuenta"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">PE<")));
    }

    @Test
    public void elAvatarDeLaDescripcionCoincideConElDelMenu() throws Exception {

        UsuarioData admin = addUsuarioBD("admin@ua", "Adri Admin", true);
        UsuarioData ana = addUsuarioBD("ana.garcia@ua", "Ana García", false);
        when(managerUserSession.usuarioLogeado()).thenReturn(admin.getId());

        //El color de Ana es el suyo, no el del administrador que está mirando
        this.mockMvc.perform(get("/registrados/" + ana.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("avatar-color-" + AvatarMiembro.color(ana.getId())),
                        containsString(">AG<"))));
    }
}