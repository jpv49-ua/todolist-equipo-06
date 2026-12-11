package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// El título de la pestaña del navegador lleva el nombre del equipo o de la tarea, delante,
// para distinguir varias pestañas abiertas aunque se corten.
// La pestaña GitHub necesita el login de GitHub y la clave que cifra los tokens
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TitulosPestanaWebTest {

    private static final Pattern TITLE = Pattern.compile("(?s)<title>(.*?)</title>");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    @MockBean
    private madstodolist.oauth.GitHubOAuth gitHubOAuth;

    private String titulo(String url) throws Exception {
        String html = mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Matcher m = TITLE.matcher(html);
        assertThat(m.find()).as("<title> en " + url).isTrue();
        return HtmlUtils.htmlUnescape(m.group(1)).trim();
    }

    @Test
    public void lasPestanasLlevanElNombreDelEquipoODeLaTarea() throws Exception {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        Long ana = usuarioService.registrar(usuario).getId();
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        Long tareaEquipo = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
        Long tareaPersonal = tareaService.nuevaTareaUsuario(ana, "Lavar coche").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        when(gitHubOAuth.isConfigurado()).thenReturn(true);

        String e = "/equipos/" + equipo;
        assertThat(titulo(e)).isEqualTo("Proyecto Web · Miembros");
        assertThat(titulo(e + "/estados")).isEqualTo("Proyecto Web · Estados");
        assertThat(titulo(e + "/reparto")).isEqualTo("Proyecto Web · Reparto");
        assertThat(titulo(e + "/cronograma")).isEqualTo("Proyecto Web · Cronograma");
        assertThat(titulo(e + "/hitos")).isEqualTo("Proyecto Web · Hitos");
        assertThat(titulo(e + "/github")).isEqualTo("Proyecto Web · GitHub");
        assertThat(titulo(e + "/editar")).isEqualTo("Proyecto Web · Editar equipo");
        assertThat(titulo(e + "/tareas/" + tareaEquipo + "/editar")).isEqualTo("Crear la API · Editar");
        assertThat(titulo("/tareas/" + tareaPersonal + "/editar")).isEqualTo("Lavar coche · Editar");
        assertThat(titulo("/tareas/" + tareaPersonal)).isEqualTo("Lavar coche · Tarea");
    }
}
