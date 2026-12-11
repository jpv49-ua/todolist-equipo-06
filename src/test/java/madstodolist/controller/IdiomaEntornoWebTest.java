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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

// Idiomas: la base de datos de la página Acerca de, en inglés con la cookie.
// Los tests se ejecutan con H2 en memoria (jdbc:h2:mem:test) o con PostgreSQL.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaEntornoWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    @Test
    public void laBaseDeDatosDeAcercaDeSaleEnIngles() throws Exception {
        // GIVEN
        // Un usuario logeado
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setPassword("123");
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioService.registrar(usuario).getId());

        // WHEN, THEN
        // con la cookie en inglés no queda nada en español de la base de datos
        this.mockMvc.perform(get("/about").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("Database: "),
                        not(containsString("en memoria")),
                        not(containsString("desconocida")))));
    }
}
