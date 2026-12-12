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
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

// Aviso en el menú: «Tareas» (en el lateral y en la barra inferior del móvil) lleva el número de
// tareas pendientes vencidas o que vencen hoy, personales y de equipo asignadas al usuario; y en
// Mis tareas, el chip «Solo vencidas» dice cuántas personales hay
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class AvisoVencidasMenuWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @Autowired private EquipoService equipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private static final LocalDate HOY = LocalDate.now();

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private Long tarea(Long usuario, String titulo, LocalDate fin) {
        Long id = tareaService.nuevaTareaUsuario(usuario, titulo).getId();
        tareaService.asignaFechas(id, null, fin);
        return id;
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private static int veces(String texto, String trozo) {
        return texto.split(java.util.regex.Pattern.quote(trozo), -1).length - 1;
    }

    @Test
    public void elMenuCuentaLasVencidasYLasDeHoy() throws Exception {
        Long ana = registra("ana@ua");
        tarea(ana, "Vencida", HOY.minusDays(3));
        tarea(ana, "Vence hoy", HOY);
        tarea(ana, "Vence mañana", HOY.plusDays(1));
        tarea(ana, "Sin fecha", null);
        tareaService.cambiaEstadoTarea(tarea(ana, "Vencida pero hecha", HOY.minusDays(1)), EstadoTareaEnum.DONE);
        // Una de equipo asignada a Ana, vencida: cuenta; otra sin asignar, no
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long asignada = tareaService.nuevaTareaEquipo(equipo, ana, "Asignada").getId();
        tareaService.asignaFechas(asignada, null, HOY.minusDays(1));
        Long sinAsignar = tareaService.nuevaTareaEquipo(equipo, null, "Sin asignar").getId();
        tareaService.asignaFechas(sinAsignar, null, HOY.minusDays(1));
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String html = html("/equipos");
        // En el lateral y en la barra inferior
        assertThat(veces(html, "<span class=\"contador-vencidas\" aria-hidden=\"true\">3</span>")).isEqualTo(2);
        assertThat(veces(html, "<span class=\"visually-hidden\">: 3 vencidas o para hoy</span>")).isEqualTo(2);
    }

    @Test
    public void sinVencidasNoHayAviso() throws Exception {
        Long ana = registra("ana@ua");
        tarea(ana, "Vence mañana", HOY.plusDays(1));
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String html = html("/equipos");
        assertThat(html).doesNotContain("contador-vencidas").contains("/tareas\">Tareas</a>");
    }

    @Test
    public void elChipSoloVencidasDiceCuantasHay() throws Exception {
        Long ana = registra("ana@ua");
        tarea(ana, "Vencida", HOY.minusDays(3));
        tarea(ana, "Otra vencida", HOY.minusDays(1));
        tarea(ana, "Vence hoy", HOY);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        assertThat(html("/usuarios/" + ana + "/tareas"))
                .contains("<label class=\"chip\" for=\"filtroVencidas\">Solo vencidas <span class=\"chip-numero\">2</span></label>");
    }
}
