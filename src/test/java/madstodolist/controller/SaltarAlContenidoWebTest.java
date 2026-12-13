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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Accesibilidad: las páginas con menú empiezan con un enlace «Saltar al contenido» (visible al
// tabular) que lleva a la zona principal (id="contenido", role="main"), para no recorrer el menú
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class SaltarAlContenidoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private static int veces(String texto, String trozo) {
        return texto.split(java.util.regex.Pattern.quote(trozo), -1).length - 1;
    }

    @Test
    public void lasPaginasConMenuTienenSaltarAlContenido() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("admin@ua");
        usuario.setNombre("Admin");
        usuario.setPassword("12345678");
        usuario.setAdmin(true);
        Long admin = usuarioService.registrar(usuario).getId();
        Long equipo = equipoService.crearEquipo("Proyecto Web", admin).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(admin);

        String[] paginas = {"/usuarios/" + admin + "/tareas", "/usuarios/" + admin + "/tareas/nueva",
                "/equipos", "/equipos/" + equipo, "/equipos/" + equipo + "/estados",
                "/equipos/" + equipo + "/reparto", "/cuenta", "/about",
                "/usuarios/" + admin + "/categorias", "/registrados"};
        for (String url : paginas) {
            String html = mockMvc.perform(get(url)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
            assertThat(html).as(url).contains("href=\"#contenido\"");
            assertThat(veces(html, "id=\"contenido\"")).as(url).isEqualTo(1);
            assertThat(html).as(url).containsPattern("id=\"contenido\"[^>]*role=\"main\"");
        }
    }
}
