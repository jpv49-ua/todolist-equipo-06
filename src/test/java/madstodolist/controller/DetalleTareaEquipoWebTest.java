package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Detalle de una tarea de equipo: página de solo lectura, como la de las personales, con la
// descripción en Markdown, sus datos y los botones Editar y Duplicar. Las tarjetas de los
// tableros enlazan a ella en lugar de al formulario de edición
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class DetalleTareaEquipoWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @Autowired private HitoService hitoService;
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
    public void laPaginaMuestraLosDatosDeLaTarea() throws Exception {
        Long ana = registra("ana@ua", "Ana García");
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        Long hito = hitoService.nuevoHito(equipo, "Primera versión", null, null).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, ana, "Maquetar la portada").getId();
        tareaService.asignaDescripcion(tarea, "Es **importante**");
        tareaService.asignaPrioridad(tarea, PrioridadTareaEnum.ALTA);
        tareaService.asignaHito(tarea, hito);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String detalle = html("/equipos/" + equipo + "/tareas/" + tarea + "?volver=/equipos/" + equipo + "/reparto");
        assertThat(detalle).contains("<title>Maquetar la portada · Tarea del equipo")
                .contains("aria-label=\"Migas de pan\"")
                .contains("href=\"/equipos/" + equipo + "/estados\">Proyecto Web</a>")
                .contains("<strong>importante</strong>")
                .contains("Alta")
                .contains("Primera versión")
                .contains("Ana García")
                .contains("Por hacer")
                .contains("href=\"/equipos/" + equipo + "/tareas/" + tarea + "/editar?volver=/equipos/" + equipo + "/reparto\"")
                .contains("href=\"/equipos/" + equipo + "/tareas/nueva?copiar=" + tarea + "&volver=/equipos/" + equipo + "/reparto\"")
                .contains("href=\"/equipos/" + equipo + "/reparto\"");
    }

    @Test
    public void sinDescripcionLoDice() throws Exception {
        Long ana = registra("ana@ua", "Ana");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, ana, "Sin nada").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        assertThat(html("/equipos/" + equipo + "/tareas/" + tarea)).contains("La tarea no tiene descripción.");
    }

    @Test
    public void soloParaMiembrosYTareasDeEseEquipo() throws Exception {
        Long ana = registra("ana@ua", "Ana");
        Long luis = registra("luis@ua", "Luis");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long otro = equipoService.crearEquipo("Otro", ana).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, ana, "Tarea").getId();

        when(managerUserSession.usuarioLogeado()).thenReturn(luis);
        mockMvc.perform(get("/equipos/" + equipo + "/tareas/" + tarea)).andExpect(status().isUnauthorized());

        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        mockMvc.perform(get("/equipos/" + otro + "/tareas/" + tarea)).andExpect(status().isNotFound());
    }

    @Test
    public void lasTarjetasEnlazanAlDetalleYSuMenuTieneEditar() throws Exception {
        Long ana = registra("ana@ua", "Ana");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, ana, "Tarea").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        for (String vista : List.of("estados", "reparto")) {
            String url = "/equipos/" + equipo + "/" + vista;
            String html = html(url);
            assertThat(html).as(vista)
                    .contains("class=\"tarjeta-reparto-titulo\" href=\"/equipos/" + equipo + "/tareas/" + tarea + "?volver=" + url + "\"")
                    .contains("class=\"dropdown-item\" href=\"/equipos/" + equipo + "/tareas/" + tarea + "/editar?volver=" + url + "\"");
        }
        // «Asignadas a mí» de Mis tareas también
        assertThat(html("/usuarios/" + ana + "/tareas"))
                .contains("href=\"/equipos/" + equipo + "/tareas/" + tarea + "?volver=/usuarios/" + ana + "/tareas\"");
    }
}
