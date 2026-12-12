package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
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

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Calendario: en escritorio se arrastra una tarea a otro día para mover sus fechas (las dos, sin
// cambiar cuántos días dura); en el móvil, en lugar de la cuadrícula, la vista Agenda con los días
// del mes que tienen tareas
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class CalendarioArrastrarYAgendaWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @Autowired private EquipoService equipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private static final LocalDate D10 = LocalDate.of(2026, 12, 10);
    private static final LocalDate D12 = LocalDate.of(2026, 12, 12);

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void moverUnaTareaPersonalDesplazaSusDosFechas() throws Exception {
        Long ana = registra("ana@ua");
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        tareaService.asignaFechas(tarea, D10, D12);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        String volver = "/usuarios/" + ana + "/calendario?mes=2026-12";

        mockMvc.perform(post("/tareas/" + tarea + "/fechas/mover").param("dias", "3").param("volver", volver))
                .andExpect(redirectedUrl(volver))
                .andExpect(flash().attribute("mensaje", "Fechas de «Comprar pan» movidas: 13/12/2026 → 15/12/2026"));

        TareaData movida = tareaService.findById(tarea);
        assertThat(movida.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 13));
        assertThat(movida.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    public void conUnaSolaFechaSeMueveEsa() throws Exception {
        Long ana = registra("ana@ua");
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Llamar").getId();
        tareaService.asignaFechas(tarea, null, D12);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(post("/tareas/" + tarea + "/fechas/mover").param("dias", "-2"))
                .andExpect(redirectedUrl("/usuarios/" + ana + "/calendario"))
                .andExpect(flash().attribute("mensaje", "Fechas de «Llamar» movidas: hasta 10/12/2026"));
        assertThat(tareaService.findById(tarea).getFechaInicio()).isNull();
        assertThat(tareaService.findById(tarea).getFechaFin()).isEqualTo(D10);
    }

    @Test
    public void sinFechasNoSeMueveYSeAvisa() throws Exception {
        Long ana = registra("ana@ua");
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Sin fechas").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(post("/tareas/" + tarea + "/fechas/mover").param("dias", "1"))
                .andExpect(flash().attribute("error", "La tarea «Sin fechas» no tiene fechas que mover"));
    }

    @Test
    public void unaTareaPersonalAjenaNoSeMueve() throws Exception {
        Long ana = registra("ana@ua");
        Long luis = registra("luis@ua");
        Long deLuis = tareaService.nuevaTareaUsuario(luis, "De Luis").getId();
        tareaService.asignaFechas(deLuis, D10, D12);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(post("/tareas/" + deLuis + "/fechas/mover").param("dias", "1"))
                .andExpect(status().isUnauthorized());
        assertThat(tareaService.findById(deLuis).getFechaInicio()).isEqualTo(D10);
    }

    @Test
    public void moverUnaTareaDeEquipo() throws Exception {
        Long ana = registra("ana@ua");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long otro = equipoService.crearEquipo("Otro", ana).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, ana, "Maquetar").getId();
        tareaService.asignaFechas(tarea, D10, D12);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(post("/equipos/" + otro + "/tareas/" + tarea + "/fechas/mover").param("dias", "1"))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/fechas/mover").param("dias", "1"))
                .andExpect(redirectedUrl("/equipos/" + equipo + "/calendario"));
        assertThat(tareaService.findById(tarea).getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 11));
    }

    @Test
    public void elCalendarioSePuedeArrastrarYTieneLaAgenda() throws Exception {
        Long ana = registra("ana@ua");
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        tareaService.asignaFechas(tarea, D10, D10);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String html = HtmlUtils.htmlUnescape(mockMvc.perform(get("/usuarios/" + ana + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(html).contains("id=\"formMoverFechas\"")
                .contains("data-fecha=\"2026-12-10\"")
                .containsPattern("class=\"calendario-tarea[^\"]*\"[^>]*draggable=\"true\"")
                .contains("data-url=\"/tareas/" + tarea + "/fechas/mover\"")
                // La agenda: solo los días del mes con tareas
                .contains("class=\"agenda\"")
                .contains("Jueves, 10 de diciembre")
                .doesNotContain("Viernes, 11 de diciembre");

        String vacio = HtmlUtils.htmlUnescape(mockMvc.perform(get("/usuarios/" + ana + "/calendario").param("mes", "2027-02"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(vacio).contains("No hay tareas con fechas este mes.");
    }
}
