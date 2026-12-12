package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.PrioridadTareaEnum;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Detalle de una tarea personal, como el de las de equipo: de solo lectura, con la descripción en
// Markdown y sus datos. La descripción se edita solo al pulsar «Editar descripción»
// (?editar=descripcion). En Mis tareas, pinchar la descripción abre el detalle sin editar.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class DetalleTareaPersonalWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long ana;

    private Long registra() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana García");
        usuario.setPassword("12345678");
        ana = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        return ana;
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void elDetalleMuestraLaDescripcionSinElFormulario() throws Exception {
        registra();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Lavar coche").getId();
        tareaService.guardaDescripcion(tarea, "Comprar **jabón**");
        tareaService.asignaPrioridad(tarea, PrioridadTareaEnum.ALTA);
        String lista = "/usuarios/" + ana + "/tareas";

        String detalle = html("/tareas/" + tarea + "?volver=" + lista);
        assertThat(detalle)
                .contains("<strong>jabón</strong>")
                .contains("Por hacer").contains("Alta").contains("Sin categoría")
                .doesNotContain("<textarea")
                .doesNotContain("action=\"/tareas/" + tarea + "/descripcion\"")
                .contains("href=\"/tareas/" + tarea + "?editar=descripcion&volver=" + lista + "\"")
                .contains("Editar descripción")
                .contains("Borrar descripción</button>")
                // Editar y Duplicar la tarea entera, y Volver
                .contains("href=\"/tareas/" + tarea + "/editar?volver=" + lista + "\"")
                .contains("href=\"/usuarios/" + ana + "/tareas/nueva?copiar=" + tarea + "&volver=" + lista + "\"")
                .contains("href=\"" + lista + "\"");
    }

    @Test
    public void alPulsarEditarDescripcionSaleElFormulario() throws Exception {
        registra();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Lavar coche").getId();
        tareaService.guardaDescripcion(tarea, "Comprar jabón");
        String lista = "/usuarios/" + ana + "/tareas";

        String edicion = html("/tareas/" + tarea + "?editar=descripcion&volver=" + lista);
        assertThat(edicion)
                .contains("action=\"/tareas/" + tarea + "/descripcion\"")
                .contains("<textarea").contains("Comprar jabón</textarea>")
                // Cancelar vuelve al detalle sin editar
                .contains("href=\"/tareas/" + tarea + "?volver=" + lista + "\">Cancelar</a>");
    }

    @Test
    public void sinDescripcionOfreceAnadirla() throws Exception {
        registra();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Sin nada").getId();

        assertThat(html("/tareas/" + tarea))
                .contains("La tarea no tiene descripción.")
                .contains("Añadir descripción")
                .doesNotContain("<textarea")
                .doesNotContain("Borrar descripción</button>");
    }

    @Test
    public void unaDescripcionNoValidaVuelveAlFormularioConElError() throws Exception {
        registra();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Lavar coche").getId();

        String html = mockMvc.perform(post("/tareas/" + tarea + "/descripcion").param("descripcion", "   "))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("La descripción no puede estar vacía").contains("<textarea");
    }

    @Test
    public void enMisTareasPincharLaDescripcionAbreElDetalleSinEditar() throws Exception {
        registra();
        Long conDescripcion = tareaService.nuevaTareaUsuario(ana, "Lavar coche").getId();
        tareaService.guardaDescripcion(conDescripcion, "Comprar jabón");
        Long sinDescripcion = tareaService.nuevaTareaUsuario(ana, "Sin nada").getId();
        String lista = "/usuarios/" + ana + "/tareas";

        String html = html(lista);
        // El texto de la descripción enlaza al detalle, sin editar
        assertThat(html).containsPattern("<a class=\"enlace-descripcion[^\"]*\" href=\""
                + java.util.regex.Pattern.quote("/tareas/" + conDescripcion + "?volver=" + lista) + "\"[^>]*>Comprar jabón</a>");
        // El lápiz y «+ añadir descripción» van directamente a editarla
        assertThat(html)
                .contains("href=\"/tareas/" + conDescripcion + "?editar=descripcion&volver=" + lista + "\"")
                .contains("href=\"/tareas/" + sinDescripcion + "?editar=descripcion&volver=" + lista + "\">+ añadir descripción</a>");
    }

    @Test
    public void enMisTareasPincharElNombreAbreElDetalleSinEditar() throws Exception {
        registra();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Lavar coche").getId();
        String lista = "/usuarios/" + ana + "/tareas";

        assertThat(html(lista)).containsPattern("<a class=\"tarea-titulo\" href=\""
                + java.util.regex.Pattern.quote("/tareas/" + tarea + "?volver=" + lista) + "\"[^>]*>Lavar coche</a>");
        // También en la vista Destacadas, con su propia URL para volver
        tareaService.cambiaDestacada(tarea, true);
        assertThat(html(lista + "?destacadas=true&vista=destacadas"))
                .contains("href=\"/tareas/" + tarea + "?volver=" + lista + "?destacadas%3Dtrue%26vista%3Ddestacadas\"");
    }
}
