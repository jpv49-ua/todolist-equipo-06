package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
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
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Duplicar una tarea: abre Nueva tarea (?copiar=id) rellena con sus datos y el título «Copia de …».
// Se guarda como una tarea nueva; la original no cambia
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class DuplicarTareaWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @Autowired private CategoriaService categoriaService;
    @Autowired private HitoService hitoService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void duplicarUnaTareaPersonalRellenaElFormulario() throws Exception {
        Long ana = registra("ana@ua", "Ana");
        Long categoria = categoriaService.nuevaCategoriaUsuario(ana, "Casa").getId();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        tareaService.asignaDescripcion(tarea, "Integral");
        tareaService.asignaPrioridad(tarea, PrioridadTareaEnum.ALTA);
        tareaService.asignaCategorias(tarea, List.of(categoria));
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String lista = html("/usuarios/" + ana + "/tareas");
        assertThat(lista).contains("href=\"/usuarios/" + ana + "/tareas/nueva?copiar=" + tarea + "&volver=/usuarios/" + ana + "/tareas\"")
                .contains("aria-label=\"Duplicar tarea\"");

        String form = html("/usuarios/" + ana + "/tareas/nueva?copiar=" + tarea);
        assertThat(form).contains("value=\"Copia de Comprar pan\"").contains("Integral")
                .containsPattern("value=\"ALTA\"[^>]*selected")
                .containsPattern("value=\"" + categoria + "\"[^>]*checked");
        assertThat(tareaService.findById(tarea).getTitulo()).isEqualTo("Comprar pan");
    }

    @Test
    public void duplicarUnaTareaDeEquipoCopiaResponsablesEHito() throws Exception {
        Long ana = registra("ana@ua", "Ana");
        Long luis = registra("luis@ua", "Luis");
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        equipoService.añadirUsuarioAEquipo(equipo, luis);
        Long hito = hitoService.nuevoHito(equipo, "Beta", null, null).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, luis, "Crear la API").getId();
        tareaService.asignaHito(tarea, hito);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String estados = "/equipos/" + equipo + "/estados";
        assertThat(html(estados)).contains("href=\"/equipos/" + equipo + "/tareas/nueva?copiar=" + tarea + "&volver=" + estados + "\"");

        String form = html("/equipos/" + equipo + "/tareas/nueva?copiar=" + tarea);
        assertThat(form).contains("value=\"Copia de Crear la API\"")
                .containsPattern("value=\"" + luis + "\"[^>]*checked")
                .doesNotContainPattern("value=\"" + ana + "\"[^>]*checked")
                .containsPattern("value=\"" + hito + "\"[^>]*selected");
    }

    @Test
    public void noSeCopiaUnaTareaAjena() throws Exception {
        Long ana = registra("ana@ua", "Ana");
        Long luis = registra("luis@ua", "Luis");
        Long deLuis = tareaService.nuevaTareaUsuario(luis, "De Luis").getId();
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        Long otro = equipoService.crearEquipo("Otro", luis).getId();
        Long deOtroEquipo = tareaService.nuevaTareaEquipo(otro, luis, "Del otro equipo").getId();
        Long personalDeAna = tareaService.nuevaTareaUsuario(ana, "Mía").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(get("/usuarios/" + ana + "/tareas/nueva?copiar=" + deLuis)).andExpect(status().isNotFound());
        mockMvc.perform(get("/usuarios/" + ana + "/tareas/nueva?copiar=" + deOtroEquipo)).andExpect(status().isNotFound());
        mockMvc.perform(get("/equipos/" + equipo + "/tareas/nueva?copiar=" + deOtroEquipo)).andExpect(status().isNotFound());
        mockMvc.perform(get("/equipos/" + equipo + "/tareas/nueva?copiar=" + personalDeAna)).andExpect(status().isNotFound());
    }
}
