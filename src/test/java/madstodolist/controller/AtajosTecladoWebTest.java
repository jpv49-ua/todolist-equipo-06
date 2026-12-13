package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Atajos de teclado (interfaz.js): «n» nueva tarea (o equipo), «/» al buscador y «?» la ayuda
// con todos. Los elementos a los que van se marcan con data-atajo. MockMvc no ejecuta
// JavaScript: el comportamiento se prueba a mano
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class AtajosTecladoWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private String html(String url) throws Exception {
        return mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    public void lasPaginasMarcanDondeVaCadaAtajoYTienenLaAyuda() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        Long ana = usuarioService.registrar(usuario).getId();
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String tareas = html("/usuarios/" + ana + "/tareas");
        assertThat(tareas).contains("data-atajo=\"nueva\"").contains("data-atajo=\"buscar\"")
                .contains("id=\"modalAtajos\"").contains("data-bs-target=\"#modalAtajos\"");
        assertThat(html("/equipos")).contains("data-atajo=\"nueva\"").contains("data-atajo=\"buscar\"");
        for (String pestana : new String[]{"estados", "reparto", "cronograma"}) {
            assertThat(html("/equipos/" + equipo + "/" + pestana)).contains("data-atajo=\"nueva\"").contains("id=\"modalAtajos\"");
        }
    }

    @Test
    public void sinSesionNoHayAyudaDeAtajos() throws Exception {
        assertThat(html("/login")).doesNotContain("id=\"modalAtajos\"");
    }

    @Test
    public void interfazJsTieneLosAtajos() throws Exception {
        assertThat(html("/js/interfaz.js")).contains("data-atajo").contains("modalAtajos");
    }
}
