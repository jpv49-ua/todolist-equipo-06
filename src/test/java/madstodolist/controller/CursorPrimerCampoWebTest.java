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

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Los formularios para crear algo (y el login y el registro) se abren con el cursor en su
// primer campo, para escribir sin hacer clic. Los de editar no: el cursor estorbaría
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class CursorPrimerCampoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    // La etiqueta <input> con ese id
    private String campo(String url, String id) throws Exception {
        String html = mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher m = Pattern.compile("(?s)<input[^>]*\\bid=\"" + id + "\"[^>]*>").matcher(html);
        assertThat(m.find()).as("campo " + id + " en " + url).isTrue();
        return m.group();
    }

    @Test
    public void loginYRegistroEmpiezanEnElCorreo() throws Exception {
        assertThat(campo("/login", "eMail")).contains("autofocus");
        assertThat(campo("/registro", "eMail")).contains("autofocus");
        assertThat(campo("/login", "password")).doesNotContain("autofocus");
    }

    @Test
    public void losFormulariosDeCrearEmpiezanEnSuPrimerCampo() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        Long ana = usuarioService.registrar(usuario).getId();
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        assertThat(campo("/usuarios/" + ana + "/tareas/nueva", "titulo")).contains("autofocus");
        assertThat(campo("/equipos/" + equipo + "/tareas/nueva", "titulo")).contains("autofocus");
        assertThat(campo("/equipos/nuevo", "nombre")).contains("autofocus");
        assertThat(campo("/equipos/" + equipo + "/roles/nuevo", "nombre")).contains("autofocus");
        // Editar, no
        assertThat(campo("/equipos/" + equipo + "/editar", "nombre")).doesNotContain("autofocus");
    }
}
