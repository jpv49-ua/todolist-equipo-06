package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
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
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

// Lo que muestra cada fila de Mis tareas, también en las tarjetas de los equipos cuando hace falta:
// estrella pulsable (Estados y Reparto); estado, prioridad, fechas, Duplicar y Borrar en Reparto;
// la primera línea de la descripción y el buscador en Estados
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class ColumnasTareasEquipoWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long ana;
    private Long equipo;
    private Long tarea;

    private void escenario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        ana = usuarioService.registrar(usuario).getId();
        equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        tarea = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
        tareaService.asignaPrioridad(tarea, PrioridadTareaEnum.ALTA);
        tareaService.asignaFechas(tarea, LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 20));
        tareaService.cambiaEstadoTarea(tarea, EstadoTareaEnum.IN_PROGRESS);
        tareaService.guardaDescripcion(tarea, "Endpoints de **usuarios**\nSegunda línea");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void laEstrellaSePulsaEnEstadosYEnReparto() throws Exception {
        escenario();
        for (String vista : new String[]{"estados", "reparto"}) {
            String url = "/equipos/" + equipo + "/" + vista;
            assertThat(html(url)).as(vista)
                    .containsPattern("action=\"/equipos/" + equipo + "/tareas/" + tarea + "/destacada\"[\\s\\S]{0,400}name=\"volver\" value=\""
                            + java.util.regex.Pattern.quote(url) + "\"")
                    .contains("aria-label=\"Destacar tarea\"");
        }
        String reparto = "/equipos/" + equipo + "/reparto";
        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/destacada")
                        .param("destacada", "true").param("volver", reparto))
                .andExpect(redirectedUrl(reparto));
        assertThat(tareaService.findById(tarea).isDestacada()).isTrue();
        assertThat(html(reparto)).contains("aria-label=\"Quitar de destacadas\"");
    }

    @Test
    public void elRepartoMuestraEstadoPrioridadFechasYPermiteDuplicarYBorrar() throws Exception {
        escenario();
        String reparto = "/equipos/" + equipo + "/reparto";

        assertThat(html(reparto))
                .contains("class=\"estado-tarea estado-IN_PROGRESS\"")
                .contains("<span class=\"visually-hidden\">En progreso</span>")
                .contains("Alta")
                .contains("10/12/2026 → 20/12/2026")
                .contains("href=\"/equipos/" + equipo + "/tareas/nueva?copiar=" + tarea + "&volver=" + reparto + "\">Duplicar</a>")
                .contains("action=\"/equipos/" + equipo + "/tareas/" + tarea + "/borrar\"");

        // Al borrar se vuelve al Reparto con el aviso para deshacerlo
        // (la papelera para deshacer es de la sesión)
        org.springframework.mock.web.MockHttpSession sesion = new org.springframework.mock.web.MockHttpSession();
        org.springframework.test.web.servlet.MvcResult borrado = mockMvc.perform(
                        post("/equipos/" + equipo + "/tareas/" + tarea + "/borrar").session(sesion).param("volver", reparto))
                .andExpect(redirectedUrl(reparto)).andReturn();
        String despues = HtmlUtils.htmlUnescape(mockMvc.perform(get(reparto).session(sesion).flashAttrs(borrado.getFlashMap()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(despues).contains("id=\"formDeshacerBorrado\"")
                .contains("action=\"/equipos/" + equipo + "/tareas/deshacer-borrado\"");
    }

    @Test
    public void estadosMuestraLaPrimeraLineaDeLaDescripcion() throws Exception {
        escenario();
        String estados = "/equipos/" + equipo + "/estados";

        assertThat(html(estados)).containsPattern("<a class=\"enlace-descripcion[^\"]*\" href=\""
                + java.util.regex.Pattern.quote("/equipos/" + equipo + "/tareas/" + tarea + "?volver=" + estados)
                + "\"[^>]*>Endpoints de usuarios…</a>");
    }

    @Test
    public void estadosBuscaPorTituloYDescripcionYLoMantieneAlMover() throws Exception {
        escenario();
        tareaService.nuevaTareaEquipo(equipo, ana, "Diseñar el logo");
        String estados = "/equipos/" + equipo + "/estados";

        String porTitulo = html(estados + "?buscar=api");
        assertThat(porTitulo).contains("Crear la API").doesNotContain("Diseñar el logo")
                .contains("name=\"buscar\" value=\"api\"");
        // Sin distinguir tildes, y también en la descripción
        assertThat(html(estados + "?buscar=ENDPOINTS")).contains("Crear la API").doesNotContain("Diseñar el logo");
        assertThat(html(estados + "?buscar=disenar")).contains("Diseñar el logo").doesNotContain(">Crear la API<");
        // El menú «Mover a…» la conserva
        assertThat(porTitulo).contains("<input type=\"hidden\" name=\"buscar\" value=\"api\"/>");
        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/mover")
                        .param("estado", "DONE").param("buscar", "api"))
                .andExpect(redirectedUrl(estados + "?buscar=api"));
    }
}
