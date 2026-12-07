package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Creador, fecha de creación y de última modificación de las tareas, y orden «Más recientes»
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TareaAutoriaWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void elDetalleDeLaTareaDiceQuienLaCreoYCuandoSeEdito() throws Exception {
        Long anaId = addUsuario("ana@ua", "Ana García");
        Long tareaId = tareaService.nuevaTareaUsuario(anaId, "Lavar coche").getId();
        jdbcTemplate.update("UPDATE tareas SET creada_en = ? WHERE id = ?", LocalDateTime.now().minusDays(3), tareaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(get("/tareas/" + tareaId))
                .andExpect(content().string(allOf(
                        containsString("Creada por Ana García hace 3 días"),
                        containsString("editada hace unos segundos"))));
    }

    @Test
    public void unaTareaDeEquipoCreadaDesdeLaWebLaCreaElUsuarioLogeado() throws Exception {
        Long anaId = addUsuario("ana@ua", "Ana García");
        Long luisId = addUsuario("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Crear la API")
                        .param("responsableIds", luisId.toString()))
                .andExpect(status().is3xxRedirection());

        assertThat(tareaService.allTareasEquipo(equipoId).get(0).getCreadaPorId()).isEqualTo(anaId);
    }

    @Test
    public void elListadoSePuedeOrdenarPorMasRecientesYLoRecuerda() throws Exception {
        // GIVEN tres tareas creadas en días distintos
        Long anaId = addUsuario("ana@ua", "Ana García");
        Long vieja = tareaService.nuevaTareaUsuario(anaId, "Tarea vieja").getId();
        Long nueva = tareaService.nuevaTareaUsuario(anaId, "Tarea nueva").getId();
        Long media = tareaService.nuevaTareaUsuario(anaId, "Tarea media").getId();
        jdbcTemplate.update("UPDATE tareas SET creada_en = ? WHERE id = ?", LocalDateTime.now().minusDays(5), vieja);
        jdbcTemplate.update("UPDATE tareas SET creada_en = ? WHERE id = ?", LocalDateTime.now().minusDays(1), nueva);
        jdbcTemplate.update("UPDATE tareas SET creada_en = ? WHERE id = ?", LocalDateTime.now().minusDays(3), media);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
        MockHttpSession sesion = new MockHttpSession();
        String listado = "/usuarios/" + anaId + "/tareas";

        // Por defecto, en el orden en que se crearon en la app
        String html = this.mockMvc.perform(get(listado).session(sesion))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("<option value=\"recientes\">Más recientes</option>");
        assertThat(html.indexOf("Tarea vieja")).isLessThan(html.indexOf("Tarea nueva"));

        // Pidiendo «Más recientes», de la más nueva a la más vieja
        html = this.mockMvc.perform(get(listado).param("orden", "recientes").session(sesion))
                .andReturn().getResponse().getContentAsString();
        assertThat(html.indexOf("Tarea nueva")).isLessThan(html.indexOf("Tarea media"));
        assertThat(html.indexOf("Tarea media")).isLessThan(html.indexOf("Tarea vieja"));

        // Y se recuerda al volver al listado sin indicarlo (p. ej., tras cambiar un estado)
        html = this.mockMvc.perform(get(listado).session(sesion))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).contains("<option value=\"recientes\" selected=\"selected\">Más recientes</option>");
        assertThat(html.indexOf("Tarea nueva")).isLessThan(html.indexOf("Tarea vieja"));
    }

    @Test
    public void elDetalleDelEquipoSePuedeOrdenarPorMasRecientes() throws Exception {
        Long anaId = addUsuario("ana@ua", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long vieja = tareaService.nuevaTareaEquipo(equipoId, anaId, "Tarea vieja").getId();
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Tarea nueva");
        jdbcTemplate.update("UPDATE tareas SET creada_en = ? WHERE id = ?", LocalDateTime.now().minusDays(5), vieja);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        String html = this.mockMvc.perform(get("/equipos/" + equipoId).param("orden", "recientes"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html.indexOf("Tarea nueva")).isLessThan(html.indexOf("Tarea vieja"));
    }
}
