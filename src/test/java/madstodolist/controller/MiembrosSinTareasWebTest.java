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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// La pestaña Miembros solo trata de las personas: no lista tareas ni tiene sus filtros. Junto a
// cada miembro sale cuántas tareas pendientes tiene, con un enlace a su columna del Reparto.
// Lo que se hacía con las tareas desde Miembros pasa a Estados: Nueva tarea, Lista/Calendario,
// borrar con Deshacer, y crear o editar una tarea sin volver acaba en Estados
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class MiembrosSinTareasWebTest {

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

    private Long ana, luis, equipo, tarea;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    // Ana (líder) con dos tareas pendientes y una hecha; Luis sin tareas; una sin asignar
    private void escenario() {
        ana = registra("ana@ua", "Ana");
        luis = registra("luis@ua", "Luis");
        equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        equipoService.añadirUsuarioAEquipo(equipo, luis);
        tarea = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
        tareaService.nuevaTareaEquipo(equipo, ana, "Escribir los tests");
        Long hecha = tareaService.nuevaTareaEquipo(equipo, ana, "Diseñar el modelo").getId();
        tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);
        tareaService.nuevaTareaEquipo(equipo, (Long) null, "Revisar la accesibilidad");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    @Test
    public void miembrosNoListaTareasNiTieneSusFiltros() throws Exception {
        escenario();
        String html = html("/equipos/" + equipo);

        assertThat(html).contains("Ana", "Luis")
                .doesNotContain("Crear la API").doesNotContain("Escribir los tests")
                .doesNotContain("Revisar la accesibilidad").doesNotContain("Tareas sin asignar")
                .doesNotContain("name=\"buscar\"").doesNotContain("Solo destacadas").doesNotContain("Solo vencidas")
                .doesNotContain("+ Nueva tarea").doesNotContain("/equipos/" + equipo + "/calendario")
                .doesNotContain("formDeshacerBorrado");
        // Cuántas tareas pendientes tiene cada uno, con enlace a su columna del Reparto
        assertThat(html).contains("href=\"/equipos/" + equipo + "/reparto#miembro-" + ana + "\"")
                .contains("2 tareas pendientes")
                .contains("Sin tareas pendientes");
        assertThat(html("/equipos/" + equipo + "/reparto")).contains("id=\"miembro-" + ana + "\"");
    }

    @Test
    public void estadosTieneListaCalendarioYBorrarConDeshacer() throws Exception {
        escenario();
        String estados = "/equipos/" + equipo + "/estados";
        String html = html(estados);
        assertThat(html).contains("href=\"/equipos/" + equipo + "/calendario\"")
                .contains("action=\"/equipos/" + equipo + "/tareas/" + tarea + "/borrar\"");
        assertThat(html("/equipos/" + equipo + "/calendario")).contains("href=\"" + estados + "\"");

        // Borrar desde Estados vuelve a Estados con el aviso para deshacer (la papelera va en la sesión)
        org.springframework.mock.web.MockHttpSession sesion = new org.springframework.mock.web.MockHttpSession();
        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/borrar").param("volver", estados).session(sesion))
                .andExpect(redirectedUrl(estados))
                .andExpect(flash().attribute("tareaBorrada", "Crear la API"));
        String trasBorrar = HtmlUtils.htmlUnescape(mockMvc.perform(get(estados).flashAttr("tareaBorrada", "Crear la API").session(sesion))
                .andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
        assertThat(trasBorrar).contains("Tarea «Crear la API» borrada").contains("id=\"formDeshacerBorrado\"")
                .contains("action=\"/equipos/" + equipo + "/tareas/deshacer-borrado\"");

        mockMvc.perform(post("/equipos/" + equipo + "/tareas/deshacer-borrado").param("volver", estados).session(sesion))
                .andExpect(redirectedUrl(estados));
        assertThat(html(estados)).contains("Crear la API");
    }

    @Test
    public void crearOEditarUnaTareaSinVolverAcabaEnEstados() throws Exception {
        escenario();
        String estados = "/equipos/" + equipo + "/estados";
        mockMvc.perform(post("/equipos/" + equipo + "/tareas/nueva").param("titulo", "Otra"))
                .andExpect(redirectedUrl(estados));
        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/editar").param("titulo", "Crear la API REST"))
                .andExpect(redirectedUrl(estados));
    }
}
