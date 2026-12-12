package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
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

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Mis tareas muestra también, en una sección aparte, las tareas pendientes de sus equipos de las que
// el usuario es responsable, con el nombre del equipo y el enlace para editarlas
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class AsignadasEnMisTareasWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void misTareasMuestraLasDeEquipoAsignadas() throws Exception {
        Long ana = registra("ana@ua", "Ana");
        Long luis = registra("luis@ua", "Luis");
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        equipoService.añadirUsuarioAEquipo(equipo, luis);
        Long api = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
        tareaService.nuevaTareaEquipo(equipo, luis, "Escribir los tests");
        tareaService.nuevaTareaEquipo(equipo, (Long) null, "Revisar la accesibilidad");
        tareaService.cambiaEstadoTarea(tareaService.nuevaTareaEquipo(equipo, ana, "Diseñar el logo").getId(), EstadoTareaEnum.DONE);
        tareaService.nuevaTareaUsuario(ana, "Comprar pan");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String html = html("/usuarios/" + ana + "/tareas");
        assertThat(html).contains("id=\"asignadasEquipos\"").contains("Asignadas a mí en equipos")
                .contains("Crear la API").contains("Proyecto Web")
                .contains("href=\"/equipos/" + equipo + "/estados\"")
                .contains("href=\"/equipos/" + equipo + "/tareas/" + api + "/editar?volver=/usuarios/" + ana + "/tareas\"")
                .doesNotContain("Escribir los tests").doesNotContain("Revisar la accesibilidad")
                .doesNotContain("Diseñar el logo").contains("Comprar pan");
    }

    @Test
    public void sinTareasDeEquipoAsignadasNoSaleLaSeccion() throws Exception {
        Long ana = registra("ana@ua", "Ana");
        tareaService.nuevaTareaUsuario(ana, "Comprar pan");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        assertThat(html("/usuarios/" + ana + "/tareas")).doesNotContain("id=\"asignadasEquipos\"");
    }
}
