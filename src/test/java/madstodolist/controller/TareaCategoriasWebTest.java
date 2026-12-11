package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.service.CategoriaService;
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

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

// Varias categorías por tarea en los formularios y en los listados
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TareaCategoriasWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void elFormularioTieneUnaCasillaPorCategoriaYGuardaVarias() throws Exception {
        Long usuarioId = addUsuario();
        Long tramites = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites", ColorCategoriaEnum.NARANJA).getId();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa", ColorCategoriaEnum.AZUL).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        // Una casilla por categoría (el orden de los atributos lo decide Thymeleaf)
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("type=\"checkbox\" value=\"" + tramites + "\"[^>]*name=\"categoriaIds\"");
        assertThat(html).containsPattern("type=\"checkbox\" value=\"" + casa + "\"[^>]*name=\"categoriaIds\"");

        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Renovar DNI")
                        .param("categoriaIds", tramites.toString(), casa.toString()))
                .andExpect(status().is3xxRedirection());

        Long tareaId = tareaService.allTareasUsuario(usuarioId).get(0).getId();
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).containsExactlyInAnyOrder(tramites, casa);

        // El listado muestra las dos
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas"))
                .andExpect(content().string(allOf(containsString("Trámites"), containsString("Casa"))));
    }

    @Test
    public void editarLaTareaMarcaSusCategoriasYPermiteQuitarlas() throws Exception {
        Long usuarioId = addUsuario();
        Long tramites = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trámites").getId();
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long tareaId = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        tareaService.asignaCategorias(tareaId, Set.of(tramites, casa));
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        String html = this.mockMvc.perform(get("/tareas/" + tareaId + "/editar"))
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("value=\"" + tramites + "\"[^>]*checked=\"checked\"");
        assertThat(html).containsPattern("value=\"" + casa + "\"[^>]*checked=\"checked\"");

        // Sin ninguna casilla marcada, la tarea se queda sin categorías
        this.mockMvc.perform(post("/tareas/" + tareaId + "/editar").param("titulo", "Renovar DNI"))
                .andExpect(status().is3xxRedirection());
        assertThat(tareaService.findById(tareaId).getCategoriaIds()).isEmpty();
    }

    @Test
    public void lasTareasDeEquipoMuestranTodasSusCategoriasEnElDetalleYEnElReparto() throws Exception {
        Long usuarioId = addUsuario();
        Long equipoId = equipoService.crearEquipo("Proyecto").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        Long backend = categoriaService.nuevaCategoriaEquipo(equipoId, "Backend").getId();
        Long frontend = categoriaService.nuevaCategoriaEquipo(equipoId, "Frontend").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Validar formularios")
                        .param("responsableIds", usuarioId.toString())
                        .param("categoriaIds", backend.toString(), frontend.toString()))
                .andExpect(status().is3xxRedirection());

        this.mockMvc.perform(get("/equipos/" + equipoId + "/estados"))
                .andExpect(content().string(allOf(containsString(">Backend<"), containsString(">Frontend<"))));
        this.mockMvc.perform(get("/equipos/" + equipoId + "/reparto"))
                .andExpect(content().string(allOf(containsString(">Backend<"), containsString(">Frontend<"))));
    }
}
