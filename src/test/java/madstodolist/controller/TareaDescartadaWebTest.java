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

// Estado «Descartada»: una tarea que no se va a hacer (en GitHub, una issue cerrada como
// «not planned»). No se borra: se oculta como las completadas.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TareaDescartadaWebTest {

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

    private Long addUsuarioBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setNombre("Usuario");
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void elListadoPermiteDescartarUnaTareaYLaOcultaSalvoQueSePidaVer() throws Exception {
        // GIVEN un usuario con una tarea
        Long usuarioId = addUsuarioBD();
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
        String listado = "/usuarios/" + usuarioId + "/tareas";

        // El selector de estado tiene la opción Descartada
        this.mockMvc.perform(get(listado))
                .andExpect(content().string(allOf(
                        containsString("<option value=\"DESCARTADA\">Descartada</option>"),
                        containsString("Mostrar completadas y descartadas"))));

        // WHEN se descarta
        this.mockMvc.perform(post("/tareas/" + tareaId + "/estado").param("estado", "DESCARTADA"))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.DESCARTADA);

        // THEN deja de verse, y se ve tachada al pedir ver las completadas y descartadas
        this.mockMvc.perform(get(listado))
                .andExpect(content().string(not(containsString("Lavar coche"))));
        this.mockMvc.perform(get(listado).param("completadas", "true"))
                .andExpect(content().string(allOf(
                        containsString("Lavar coche"),
                        containsString("tarea-descartada"))));
    }

    @Test
    public void estadosDelEquipoOcultaLasDescartadas() throws Exception {
        Long usuarioId = addUsuarioBD();
        Long equipoId = equipoService.crearEquipo("Proyecto").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Migrar a Kotlin").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DESCARTADA);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(get("/equipos/" + equipoId + "/estados"))
                .andExpect(content().string(allOf(
                        not(containsString("Migrar a Kotlin")),
                        containsString("Mostrar descartadas"))));
        this.mockMvc.perform(get("/equipos/" + equipoId + "/estados").param("descartadas", "true"))
                .andExpect(content().string(containsString("Migrar a Kotlin")));
    }
}
