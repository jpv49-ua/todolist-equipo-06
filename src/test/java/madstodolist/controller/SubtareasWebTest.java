package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import madstodolist.vista.Markdown;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Subtareas: las casillas «- [ ]» y «- [x]» de la descripción (como en las issues de GitHub) se
// marcan desde el detalle de la tarea, y las listas muestran el progreso («2/5»)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class SubtareasWebTest {

    private static final String LISTA = "Pasos:\n\n- [x] Diseñar\n- [ ] Programar\n- [ ] Probar\n\n"
            + "```\n- [ ] esto es código\n```\n";

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @Autowired private Markdown markdown;
    @MockBean private ManagerUserSession managerUserSession;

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

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void elProgresoCuentaLasCasillasMenosLasDeLosBloquesDeCodigo() {
        Markdown.Progreso progreso = markdown.progreso(LISTA);
        assertThat(progreso.getHechas()).isEqualTo(1);
        assertThat(progreso.getTotal()).isEqualTo(3);
        assertThat(progreso.isCompleto()).isFalse();
        assertThat(markdown.progreso("Sin casillas\n- normal")).isNull();
        assertThat(markdown.progreso(null)).isNull();
        assertThat(markdown.progreso("1. [x] uno\n* [X] dos").isCompleto()).isTrue();
    }

    @Test
    public void marcaCambiaSoloLaCasillaIndicada() {
        String marcado = markdown.marca(LISTA, 1, true);
        assertThat(marcado).contains("- [x] Diseñar\n- [x] Programar\n- [ ] Probar")
                .contains("- [ ] esto es código");
        assertThat(markdown.marca(marcado, 0, false)).contains("- [ ] Diseñar\n- [x] Programar");
        assertThat(markdown.marca(LISTA, 3, true)).isNull();
    }

    @Test
    public void elHtmlPintaLasCasillasYEnElDetalleSeMarcan() {
        String soloLectura = markdown.html(LISTA);
        assertThat(soloLectura).contains("type=\"checkbox\"").contains("disabled").doesNotContain("<li>[ ]");
        String editable = markdown.htmlEditable(LISTA);
        assertThat(editable).contains("data-indice=\"0\" checked").contains("data-indice=\"2\"")
                .doesNotContain("data-indice=\"3\"").doesNotContain("disabled")
                .contains("aria-label=\"Programar\"");
    }

    @Test
    public void seMarcaUnaSubtareaDeUnaTareaPersonal() throws Exception {
        entraAna();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Práctica").getId();
        tareaService.guardaDescripcion(tarea, LISTA);

        mockMvc.perform(post("/tareas/" + tarea + "/subtareas/2").param("hecha", "true"))
                .andExpect(redirectedUrl("/tareas/" + tarea));
        assertThat(tareaService.findById(tarea).getDescripcion()).contains("- [x] Probar");

        // Con fetch responde sin redirigir
        mockMvc.perform(post("/tareas/" + tarea + "/subtareas/0").param("hecha", "false")
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isNoContent());
        assertThat(tareaService.findById(tarea).getDescripcion()).contains("- [ ] Diseñar");

        mockMvc.perform(post("/tareas/" + tarea + "/subtareas/9").param("hecha", "true"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void otroUsuarioNoPuedeMarcarLasSubtareas() throws Exception {
        entraAna();
        Long luis = registra("luis@ua");
        Long tarea = tareaService.nuevaTareaUsuario(luis, "Suya").getId();
        tareaService.guardaDescripcion(tarea, LISTA);

        mockMvc.perform(post("/tareas/" + tarea + "/subtareas/1").param("hecha", "true"))
                .andExpect(status().isUnauthorized());
        assertThat(tareaService.findById(tarea).getDescripcion()).contains("- [ ] Programar");
    }

    @Test
    public void seMarcaUnaSubtareaDeUnaTareaDeEquipo() throws Exception {
        entraAna();
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, ana, "API").getId();
        tareaService.guardaDescripcion(tarea, LISTA);

        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/subtareas/1").param("hecha", "true")
                        .param("volver", "/equipos/" + equipo + "/estados"))
                .andExpect(redirectedUrl("/equipos/" + equipo + "/tareas/" + tarea + "?volver=/equipos/" + equipo + "/estados"));
        assertThat(tareaService.findById(tarea).getDescripcion()).contains("- [x] Programar");

        // Quien no es del equipo no puede
        Long luis = registra("luis@ua");
        Long otro = equipoService.crearEquipo("Otro", luis).getId();
        Long ajena = tareaService.nuevaTareaEquipo(otro, luis, "Ajena").getId();
        tareaService.guardaDescripcion(ajena, LISTA);
        mockMvc.perform(post("/equipos/" + otro + "/tareas/" + ajena + "/subtareas/1").param("hecha", "true"));
        assertThat(tareaService.findById(ajena).getDescripcion()).contains("- [ ] Programar");
    }

    @Test
    public void losDetallesTienenLasCasillasYElProgreso() throws Exception {
        entraAna();
        Long personal = tareaService.nuevaTareaUsuario(ana, "Práctica").getId();
        tareaService.guardaDescripcion(personal, LISTA);
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long deEquipo = tareaService.nuevaTareaEquipo(equipo, ana, "API").getId();
        tareaService.guardaDescripcion(deEquipo, LISTA);

        for (String url : new String[]{"/tareas/" + personal, "/equipos/" + equipo + "/tareas/" + deEquipo}) {
            assertThat(html(url)).as(url)
                    .contains("data-indice=\"1\"")
                    .contains("data-url-subtareas=\"" + url + "/subtareas\"")
                    .contains("class=\"progreso-subtareas")
                    .contains("1 de 3")
                    .contains("/js/subtareas");
        }
    }

    @Test
    public void lasListasMuestranElProgreso() throws Exception {
        entraAna();
        Long personal = tareaService.nuevaTareaUsuario(ana, "Práctica").getId();
        tareaService.guardaDescripcion(personal, LISTA);
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long deEquipo = tareaService.nuevaTareaEquipo(equipo, ana, "API").getId();
        tareaService.guardaDescripcion(deEquipo, "- [x] a\n- [x] b");

        assertThat(html("/usuarios/" + ana + "/tareas")).contains("class=\"contador-subtareas\"")
                .contains("1/3").contains("1 de 3 subtareas hechas");
        assertThat(html("/equipos/" + equipo + "/estados")).contains("class=\"contador-subtareas completo\"").contains("2/2");
        assertThat(html("/equipos/" + equipo + "/reparto")).contains("class=\"contador-subtareas completo\"").contains("2/2");
    }
}
