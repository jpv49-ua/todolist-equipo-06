package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.AgendaDias;
import madstodolist.dto.TareaData;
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
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Vista «Hoy»: las tareas pendientes personales y las de equipo asignadas al usuario, agrupadas en
// Vencidas, Hoy, Mañana y Próximos 7 días
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class VistaHoyWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @MockBean private ManagerUserSession managerUserSession;

    private final LocalDate hoy = LocalDate.now();
    private Long ana;

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private void entraAna() {
        ana = registra("ana@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    private Long personal(String titulo, LocalDate inicio, LocalDate fin) {
        Long id = tareaService.nuevaTareaUsuario(ana, titulo).getId();
        tareaService.asignaFechas(id, inicio, fin);
        return id;
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private static TareaData tarea(String titulo, LocalDate inicio, LocalDate fin) {
        TareaData t = new TareaData();
        t.setTitulo(titulo);
        t.setEstado(EstadoTareaEnum.TODO);
        t.setFechaInicio(inicio);
        t.setFechaFin(fin);
        return t;
    }

    private static List<String> titulos(AgendaDias.Grupo grupo) {
        return grupo.getTareas().stream().map(TareaData::getTitulo).collect(Collectors.toList());
    }

    @Test
    public void laAgendaAgrupaPorLaFechaDeFin() {
        LocalDate d = LocalDate.of(2026, 12, 12);
        AgendaDias agenda = new AgendaDias(d, List.of(
                tarea("Vencida", null, d.minusDays(1)),
                tarea("Hoy", null, d),
                tarea("Empezada sin fin", d.minusDays(3), null),
                tarea("Mañana", null, d.plusDays(1)),
                tarea("Empieza mañana", d.plusDays(1), null),
                tarea("En una semana", null, d.plusDays(7)),
                tarea("Más adelante", null, d.plusDays(8)),
                tarea("Sin fechas", null, null)));

        assertThat(agenda.getGrupos()).extracting(AgendaDias.Grupo::getTitulo)
                .containsExactly("Vencidas", "Hoy", "Mañana", "Próximos 7 días");
        assertThat(titulos(agenda.getGrupos().get(0))).containsExactly("Vencida");
        assertThat(titulos(agenda.getGrupos().get(1))).containsExactly("Hoy", "Empezada sin fin");
        assertThat(titulos(agenda.getGrupos().get(2))).containsExactly("Mañana", "Empieza mañana");
        assertThat(titulos(agenda.getGrupos().get(3))).containsExactly("En una semana");
        assertThat(agenda.isVacia()).isFalse();
        assertThat(new AgendaDias(d, List.of(tarea("Sin fechas", null, null))).isVacia()).isTrue();
    }

    @Test
    public void muestraLasPersonalesYLasDeEquipoAsignadas() throws Exception {
        entraAna();
        personal("Pagar el alquiler", null, hoy);
        personal("Llamar al banco", null, hoy.minusDays(2));
        Long hecha = personal("Ya hecha", null, hoy);
        tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);
        personal("Lejana", null, hoy.plusDays(30));
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        Long api = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
        tareaService.asignaFechas(api, null, hoy.plusDays(1));
        Long luis = registra("luis@ua");
        equipoService.añadirUsuarioAEquipo(equipo, luis);
        Long deLuis = tareaService.nuevaTareaEquipo(equipo, luis, "Tarea de Luis").getId();
        tareaService.asignaFechas(deLuis, null, hoy);

        String html = html("/usuarios/" + ana + "/hoy");
        assertThat(html).contains("Vencidas").contains("Llamar al banco").contains("Pagar el alquiler")
                .contains("Mañana").contains("Crear la API")
                .contains("href=\"/equipos/" + equipo + "/estados\"").contains("Proyecto Web")
                .contains("href=\"/equipos/" + equipo + "/tareas/" + api + "?volver=/usuarios/" + ana + "/hoy\"")
                .doesNotContain("Ya hecha").doesNotContain("Lejana").doesNotContain("Tarea de Luis");
        assertThat(html.indexOf("Llamar al banco")).isLessThan(html.indexOf("Pagar el alquiler"));
    }

    @Test
    public void sinNadaSaleElEstadoVacio() throws Exception {
        entraAna();
        assertThat(html("/usuarios/" + ana + "/hoy")).contains("class=\"estado-vacio")
                .contains("Nada para hoy ni para esta semana");
    }

    @Test
    public void otroUsuarioNoPuedeVerla() throws Exception {
        entraAna();
        Long luis = registra("luis@ua");
        mockMvc.perform(get("/usuarios/" + luis + "/hoy")).andExpect(status().isUnauthorized());
    }

    @Test
    public void desdeHoySeMarcanHechasYVuelveAHoy() throws Exception {
        entraAna();
        Long id = personal("Pagar el alquiler", null, hoy);
        String volver = "/usuarios/" + ana + "/hoy";
        mockMvc.perform(post("/tareas/" + id + "/estado").param("estado", "DONE").param("volver", volver))
                .andExpect(redirectedUrl(volver));
        assertThat(tareaService.findById(id).getEstado()).isEqualTo(EstadoTareaEnum.DONE);

        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        Long api = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
        tareaService.asignaFechas(api, null, hoy);
        assertThat(html(volver)).contains("action=\"/equipos/" + equipo + "/tareas/" + api + "/estado\"")
                .contains("aria-label=\"Marcar «Crear la API» como hecha\"");
        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + api + "/estado").param("estado", "DONE")
                        .param("volver", volver))
                .andExpect(redirectedUrl(volver));

        Long otra = personal("Otra", null, hoy);
        mockMvc.perform(post("/tareas/" + otra + "/destacada").param("destacada", "true").param("volver", volver))
                .andExpect(redirectedUrl(volver));
    }

    @Test
    public void elMenuYLaBarraInferiorLlevanAHoyConElContador() throws Exception {
        entraAna();
        personal("Pagar el alquiler", null, hoy);
        String html = html("/usuarios/" + ana + "/tareas");
        String hoyUrl = "href=\"/usuarios/" + ana + "/hoy\"";
        assertThat(html.split(java.util.regex.Pattern.quote(hoyUrl), -1).length - 1).isEqualTo(2);
        assertThat(html).containsPattern("class=\"menu-enlace icono-hoy\"[^>]*" + java.util.regex.Pattern.quote(hoyUrl)
                + ">Hoy<span class=\"contador-vencidas\"");
        // Categorías sale del menú de usuario en el móvil, en lugar de la barra inferior
        assertThat(html).contains("class=\"dropdown-item d-lg-none\" href=\"/usuarios/" + ana + "/categorias");
        assertThat(html("/usuarios/" + ana + "/hoy")).contains("aria-current=\"page\" " + hoyUrl);
    }
}
