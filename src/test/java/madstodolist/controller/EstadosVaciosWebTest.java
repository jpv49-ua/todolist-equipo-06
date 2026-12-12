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

// Estados vacíos con guía: cuando una lista no tiene nada, en lugar de una línea gris sale un
// bloque con un icono, un título, una frase que explica para qué sirve y el botón para empezar
// (o para quitar los filtros, si la lista está vacía por ellos)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EstadosVaciosWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @Autowired private EquipoService equipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        Long id = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(id);
        return id;
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void unUsuarioSinTareasVeComoEmpezar() throws Exception {
        Long ana = registra("ana@ua");

        assertThat(html("/usuarios/" + ana + "/tareas"))
                .contains("class=\"estado-vacio\"")
                .contains("Aún no tienes tareas")
                .contains("class=\"btn btn-primary\" href=\"/usuarios/" + ana + "/tareas/nueva?volver=/usuarios/" + ana + "/tareas\">Nueva tarea</a>");
    }

    @Test
    public void conTodoHechoLoDiceYOfreceCrearOtra() throws Exception {
        Long ana = registra("ana@ua");
        tareaService.cambiaEstadoTarea(tareaService.nuevaTareaUsuario(ana, "Hecha").getId(), EstadoTareaEnum.DONE);

        assertThat(html("/usuarios/" + ana + "/tareas"))
                .contains("class=\"estado-vacio\"").contains("No hay tareas pendientes.")
                .contains("Nueva tarea</a>").doesNotContain("Aún no tienes tareas");
    }

    @Test
    public void vaciaPorLosFiltrosOfreceQuitarlos() throws Exception {
        Long ana = registra("ana@ua");
        tareaService.nuevaTareaUsuario(ana, "Pendiente");

        assertThat(html("/usuarios/" + ana + "/tareas?vencidas=true"))
                .contains("class=\"estado-vacio\"").contains("Ninguna tarea coincide con los filtros")
                .contains("class=\"btn btn-outline-secondary\" href=\"/usuarios/" + ana + "/tareas?quitar=true\">Quitar filtros</a>");
    }

    @Test
    public void laVistaDestacadasVaciaExplicaLaEstrella() throws Exception {
        Long ana = registra("ana@ua");
        tareaService.nuevaTareaUsuario(ana, "Sin estrella");

        assertThat(html("/usuarios/" + ana + "/tareas?destacadas=true&vista=destacadas"))
                .contains("class=\"estado-vacio\"").contains("No tienes tareas destacadas")
                .contains("Marca una tarea con la estrella");
    }

    @Test
    public void equiposCategoriasEHitosVacios() throws Exception {
        Long ana = registra("ana@ua");

        assertThat(html("/equipos")).contains("class=\"estado-vacio\"").contains("Todavía no hay equipos")
                .contains("href=\"/equipos/nuevo\">Crear equipo</a>");
        assertThat(html("/equipos?mios=true")).contains("Todavía no estás en ningún equipo");
        assertThat(html("/usuarios/" + ana + "/categorias")).contains("class=\"estado-vacio\"")
                .contains("Todavía no hay categorías").contains("href=\"#nombre\">Crear una categoría</a>");

        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        assertThat(html("/equipos/" + equipo + "/hitos")).contains("class=\"estado-vacio\"")
                .contains("Todavía no hay hitos").contains("href=\"#nombre\">Crear un hito</a>");
    }

    @Test
    public void elTableroVacioPorLosFiltrosLoDice() throws Exception {
        Long ana = registra("ana@ua");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        tareaService.nuevaTareaEquipo(equipo, ana, "Sin destacar");

        String html = html("/equipos/" + equipo + "/estados?destacadas=true");
        assertThat(html).contains("class=\"estado-vacio estado-vacio-compacto\"")
                .contains("Ninguna tarea coincide con los filtros")
                .contains("href=\"/equipos/" + equipo + "/estados?quitar=true\">Quitar filtros</a>");
        // Sin filtros no sale (las columnas vacías ya dicen «Suelta aquí una tarea»)
        assertThat(html("/equipos/" + equipo + "/estados")).doesNotContain("estado-vacio").contains("Sin destacar");
    }
}
