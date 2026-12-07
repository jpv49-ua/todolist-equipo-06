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

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sin APP_CLAVE_CIFRADO no se puede vincular GitHub, y no sale nada de la sincronización
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class VincularGitHubSinClaveWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private madstodolist.service.EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    @Test
    public void sinClaveNoSaleNiFuncionaVincular() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setPassword("123");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioService.registrar(usuario).getId());

        this.mockMvc.perform(get("/cuenta"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("Vincular GitHub"))));
        this.mockMvc.perform(get("/cuenta/github/vincular")).andExpect(status().isNotFound());

        // Ni la pestaña GitHub de los equipos
        Long equipo = equipoService.crearEquipo("Desarrollo", managerUserSession.usuarioLogeado()).getId();
        this.mockMvc.perform(get("/equipos/" + equipo))
                .andExpect(content().string(not(containsString("/github\""))));
        this.mockMvc.perform(get("/equipos/" + equipo + "/github")).andExpect(status().isNotFound());
    }
}
