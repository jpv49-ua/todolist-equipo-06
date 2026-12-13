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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Límite de tareas en progreso del equipo (como el límite de una columna del tablero de GitHub):
// lo pone el líder al editar el equipo, se ve en el tablero y avisa al superarlo, sin bloquear
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class LimiteEnProgresoWebTest {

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

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Equipo de Ana (líder, logeada) con dos tareas en progreso y una por hacer
    class Escenario {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long porHacer;

        Escenario() {
            for (String titulo : new String[]{"Crear la API", "Maquetar la portada"}) {
                Long id = tareaService.nuevaTareaEquipo(equipo, null, titulo).getId();
                tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.IN_PROGRESS);
            }
            porHacer = tareaService.nuevaTareaEquipo(equipo, null, "Escribir los tests").getId();
            when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        }
    }

    @Test
    public void elLiderPoneElLimiteAlEditarElEquipo() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipo + "/editar"))
                .andExpect(content().string(containsString("name=\"limiteEnProgreso\"")));

        this.mockMvc.perform(post("/equipos/" + e.equipo + "/editar")
                        .param("nombre", "Proyecto")
                        .param("limiteEnProgreso", "2"))
                .andExpect(status().is3xxRedirection());
        assertThat(equipoService.recuperarEquipo(e.equipo).getLimiteEnProgreso()).isEqualTo(2);

        // Tiene que ser al menos 1; vacío, sin límite
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/editar")
                        .param("nombre", "Otro nombre")
                        .param("limiteEnProgreso", "0"))
                .andExpect(content().string(containsString("al menos 1")));
        assertThat(equipoService.recuperarEquipo(e.equipo).getLimiteEnProgreso()).isEqualTo(2);
        assertThat(equipoService.recuperarEquipo(e.equipo).getNombre()).isEqualTo("Proyecto");

        this.mockMvc.perform(post("/equipos/" + e.equipo + "/editar")
                        .param("nombre", "Proyecto")
                        .param("limiteEnProgreso", ""))
                .andExpect(status().is3xxRedirection());
        assertThat(equipoService.recuperarEquipo(e.equipo).getLimiteEnProgreso()).isNull();
    }

    @Test
    public void laVistaDeEstadosMarcaLaColumnaEnProgresoSiSuperaElLimite() throws Exception {
        Escenario e = new Escenario();
        equipoService.cambiaLimiteEnProgreso(e.equipo, 2);

        this.mockMvc.perform(get("/equipos/" + e.equipo + "/estados"))
                .andExpect(content().string(allOf(
                        containsString("2 / 2"),
                        not(containsString("columna-sobre-limite")))));

        tareaService.cambiaEstadoTarea(e.porHacer, EstadoTareaEnum.IN_PROGRESS);
        this.mockMvc.perform(get("/equipos/" + e.equipo + "/estados"))
                .andExpect(content().string(allOf(
                        containsString("3 / 2"),
                        containsString("columna-sobre-limite"))));
    }

    @Test
    public void pasarUnaTareaAEnProgresoPorEncimaDelLimiteAvisaPeroNoLoImpide() throws Exception {
        Escenario e = new Escenario();
        equipoService.cambiaLimiteEnProgreso(e.equipo, 2);

        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(flash().attribute("aviso", "El equipo ya tiene 3 tareas en progreso (límite 2)"));
        assertThat(tareaService.findById(e.porHacer).getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);

        // También desde el detalle del equipo, y el aviso se ve al volver
        tareaService.cambiaEstadoTarea(e.porHacer, EstadoTareaEnum.TODO);
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/estado")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(flash().attribute("aviso", "El equipo ya tiene 3 tareas en progreso (límite 2)"));
        this.mockMvc.perform(get("/equipos/" + e.equipo)
                        .flashAttr("aviso", "El equipo ya tiene 3 tareas en progreso (límite 2)"))
                .andExpect(content().string(containsString("El equipo ya tiene 3 tareas en progreso (límite 2)")));
        this.mockMvc.perform(get("/equipos/" + e.equipo + "/estados")
                        .flashAttr("aviso", "El equipo ya tiene 3 tareas en progreso (límite 2)"))
                .andExpect(content().string(containsString("El equipo ya tiene 3 tareas en progreso (límite 2)")));
    }

    @Test
    public void sinLimiteOPorDebajoNoHayAviso() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(flash().attribute("aviso", nullValue()));

        equipoService.cambiaLimiteEnProgreso(e.equipo, 5);
        tareaService.cambiaEstadoTarea(e.porHacer, EstadoTareaEnum.TODO);
        this.mockMvc.perform(post("/equipos/" + e.equipo + "/tareas/" + e.porHacer + "/mover")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(flash().attribute("aviso", nullValue()));
    }
}
