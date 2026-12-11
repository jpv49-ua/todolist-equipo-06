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

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Filtro «Solo vencidas» (vencidas=true): solo las tareas sin hacer con la fecha de fin pasada,
// en la lista personal, en Miembros y en Estados. Se conserva al cambiar una tarea desde la lista
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class FiltroVencidasWebTest {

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

    private final LocalDate hoy = LocalDate.now();

    private Long ana;

    private Long logeaAna() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        ana = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        return ana;
    }

    private String html(String url) throws Exception {
        return mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    @Test
    public void laListaPersonalFiltraLasVencidas() throws Exception {
        logeaAna();
        Long vencida = tareaService.nuevaTareaUsuario(ana, "Pagar el IBI").getId();
        tareaService.asignaFechas(vencida, hoy.minusDays(9), hoy.minusDays(2));
        Long aTiempo = tareaService.nuevaTareaUsuario(ana, "Lavar coche").getId();
        tareaService.asignaFechas(aTiempo, hoy, hoy.plusDays(3));
        String lista = "/usuarios/" + ana + "/tareas";

        assertThat(html(lista)).contains("Pagar el IBI", "Lavar coche")
                .contains("name=\"vencidas\"").contains("Solo vencidas");
        assertThat(html(lista + "?vencidas=true")).contains("Pagar el IBI").doesNotContain("Lavar coche");

        // Destacar una tarea desde la lista filtrada vuelve a la lista con el filtro
        mockMvc.perform(post("/tareas/" + vencida + "/destacada").param("destacada", "true").param("vencidas", "true"))
                .andExpect(redirectedUrl(lista + "?vencidas=true"));
        mockMvc.perform(post("/tareas/" + vencida + "/estado").param("estado", "IN_PROGRESS").param("vencidas", "true"))
                .andExpect(redirectedUrl(lista + "?vencidas=true"));
    }

    @Test
    public void miembrosYEstadosFiltranLasVencidas() throws Exception {
        logeaAna();
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        Long vencida = tareaService.nuevaTareaEquipo(equipo, ana, "Desplegar la web").getId();
        tareaService.asignaFechas(vencida, hoy.minusDays(9), hoy.minusDays(2));
        Long aTiempo = tareaService.nuevaTareaEquipo(equipo, ana, "Escribir los tests").getId();
        tareaService.asignaFechas(aTiempo, hoy, hoy.plusDays(3));
        // Hecha y con el fin pasado: no está vencida
        Long hecha = tareaService.nuevaTareaEquipo(equipo, ana, "Diseñar el logo").getId();
        tareaService.asignaFechas(hecha, hoy.minusDays(9), hoy.minusDays(2));
        tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);
        String e = "/equipos/" + equipo;

        assertThat(html(e)).contains("Solo vencidas");
        assertThat(html(e + "?vencidas=true")).contains("Desplegar la web").doesNotContain("Escribir los tests");
        mockMvc.perform(post(e + "/tareas/" + vencida + "/estado").param("estado", "IN_PROGRESS").param("vencidas", "true"))
                .andExpect(redirectedUrl(e + "?vencidas=true"));

        assertThat(html(e + "/estados")).contains("Solo vencidas");
        assertThat(html(e + "/estados?vencidas=true")).contains("Desplegar la web")
                .doesNotContain("Escribir los tests").doesNotContain("Diseñar el logo");
        mockMvc.perform(post(e + "/tareas/" + vencida + "/mover").param("estado", "TODO").param("vencidas", "true"))
                .andExpect(redirectedUrl(e + "/estados?vencidas=true"));
    }
}
