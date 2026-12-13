package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Acciones en lote en Mis tareas: se marcan varias tareas con su casilla y, desde la barra que
// aparece, se marcan como hechas, se destacan, se les pone prioridad o categoría, o se borran
// (con Deshacer, que las recupera todas)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class AccionesLoteWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @Autowired private CategoriaService categoriaService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void elListadoTieneCasillasYBarraDeAcciones() throws Exception {
        Long ana = registra("ana@ua");
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String lista = html("/usuarios/" + ana + "/tareas");
        assertThat(lista).contains("id=\"formLote\"")
                .contains("action=\"/usuarios/" + ana + "/tareas/lote\"")
                .containsPattern("name=\"ids\"[^>]*value=\"" + tarea + "\"")
                .contains("aria-label=\"Seleccionar «Comprar pan»\"")
                .contains("aria-label=\"Seleccionar todas\"")
                .contains("class=\"barra-lote\"")
                .contains("role=\"toolbar\"");
    }

    @Test
    public void marcarHechasSoloCambiaLasElegidasYMantieneLosFiltros() throws Exception {
        Long ana = registra("ana@ua");
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "Dos").getId();
        Long t3 = tareaService.nuevaTareaUsuario(ana, "Tres").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote")
                        .param("ids", t1.toString(), t2.toString())
                        .param("accion", "hecha")
                        .param("destacadas", "false").param("completadas", "true"))
                .andExpect(redirectedUrl("/usuarios/" + ana + "/tareas?completadas=true"))
                .andExpect(flash().attribute("avisoDeshacer", "2 tareas marcadas como hechas"));

        assertThat(tareaService.findById(t1).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(tareaService.findById(t2).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(tareaService.findById(t3).getEstado()).isNotEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void destacarPrioridadYCategoriaEnLote() throws Exception {
        Long ana = registra("ana@ua");
        Long casa = categoriaService.nuevaCategoriaUsuario(ana, "Casa").getId();
        Long trabajo = categoriaService.nuevaCategoriaUsuario(ana, "Trabajo").getId();
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "Dos").getId();
        tareaService.asignaCategorias(t1, List.of(trabajo));
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote")
                        .param("ids", t1.toString(), t2.toString()).param("accion", "destacar"))
                .andExpect(status().is3xxRedirection());
        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote")
                        .param("ids", t1.toString(), t2.toString()).param("accion", "prioridad").param("valor", "ALTA"))
                .andExpect(flash().attribute("avisoDeshacer", "Prioridad cambiada en 2 tareas"));
        // La categoría se añade a las que ya tenga
        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote")
                        .param("ids", t1.toString(), t2.toString()).param("accion", "categoria").param("valor", casa.toString()))
                .andExpect(status().is3xxRedirection());

        for (Long t : List.of(t1, t2)) {
            TareaData tarea = tareaService.findById(t);
            assertThat(tarea.isDestacada()).isTrue();
            assertThat(tarea.getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
            assertThat(tarea.getCategoriaIds()).contains(casa);
        }
        assertThat(tareaService.findById(t1).getCategoriaIds()).contains(trabajo);

        // Y se quita la estrella y la prioridad (valor vacío: sin prioridad)
        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote")
                .param("ids", t1.toString()).param("accion", "quitarDestacada"));
        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote")
                .param("ids", t1.toString()).param("accion", "prioridad").param("valor", ""));
        assertThat(tareaService.findById(t1).isDestacada()).isFalse();
        assertThat(tareaService.findById(t1).getPrioridad()).isNull();
    }

    @Test
    public void unaTareaAjenaOBorradaAvisaDelMotivoYNoCambiaNada() throws Exception {
        Long ana = registra("ana@ua");
        Long luis = registra("luis@ua");
        Long deAna = tareaService.nuevaTareaUsuario(ana, "De Ana").getId();
        Long deLuis = tareaService.nuevaTareaUsuario(luis, "De Luis").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        // Sin 404: vuelve al listado, con los filtros, y explica por qué no se ha hecho nada
        // (sin decir el título de la tarea ajena)
        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote")
                        .param("ids", deAna.toString(), deLuis.toString()).param("accion", "hecha")
                        .param("completadas", "true"))
                .andExpect(redirectedUrl("/usuarios/" + ana + "/tareas?completadas=true"))
                .andExpect(flash().attribute("error", "No se ha cambiado ninguna tarea: 1 de las elegidas "
                        + "no es una de tus tareas o ya no existe (quizá se borró en otra pestaña). Recarga la página y vuelve a probar."));

        // Una que ya no existe, igual
        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote")
                        .param("ids", deAna.toString(), "999999").param("accion", "destacar"))
                .andExpect(redirectedUrl("/usuarios/" + ana + "/tareas"))
                .andExpect(flash().attribute("error", "No se ha cambiado ninguna tarea: 1 de las elegidas "
                        + "no es una de tus tareas o ya no existe (quizá se borró en otra pestaña). Recarga la página y vuelve a probar."));
        assertThat(tareaService.findById(deAna).isDestacada()).isFalse();

        assertThat(tareaService.findById(deAna).getEstado()).isNotEqualTo(EstadoTareaEnum.DONE);
        assertThat(tareaService.findById(deLuis).getEstado()).isNotEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void sinTareasElegidasOConAccionDesconocidaAvisaYNoCambiaNada() throws Exception {
        Long ana = registra("ana@ua");
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote").param("accion", "hecha"))
                .andExpect(redirectedUrl("/usuarios/" + ana + "/tareas"))
                .andExpect(flash().attribute("error", "No has elegido ninguna tarea"));
        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote").param("ids", t1.toString()).param("accion", "volar"))
                .andExpect(flash().attribute("error", "Acción desconocida: volar"));
        assertThat(tareaService.findById(t1).getEstado()).isNotEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void borrarEnLoteYDeshacerLasRecuperaTodas() throws Exception {
        Long ana = registra("ana@ua");
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "Dos").getId();
        tareaService.nuevaTareaUsuario(ana, "Tres");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        MockHttpSession sesion = new MockHttpSession();

        mockMvc.perform(post("/usuarios/" + ana + "/tareas/lote").session(sesion)
                        .param("ids", t1.toString(), t2.toString()).param("accion", "borrar"))
                .andExpect(flash().attribute("tareasBorradas", 2));
        assertThat(titulos(ana)).containsExactly("Tres");

        // El aviso dice cuántas se han borrado
        String lista = HtmlUtils.htmlUnescape(mockMvc.perform(get("/usuarios/" + ana + "/tareas").session(sesion)
                        .flashAttr("tareasBorradas", 2).flashAttr("tareaBorrada", "Uno"))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(lista).contains("2 tareas borradas");

        mockMvc.perform(post("/usuarios/" + ana + "/tareas/deshacer-borrado").session(sesion))
                .andExpect(flash().attribute("mensaje", "2 tareas recuperadas"));
        assertThat(titulos(ana)).containsExactlyInAnyOrder("Uno", "Dos", "Tres");
    }

    @Test
    public void unBorradoSueltoSeSigueDeshaciendoUnoAUno() throws Exception {
        Long ana = registra("ana@ua");
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "Dos").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        MockHttpSession sesion = new MockHttpSession();

        mockMvc.perform(post("/tareas/" + t1 + "/borrar").session(sesion));
        mockMvc.perform(post("/tareas/" + t2 + "/borrar").session(sesion));
        mockMvc.perform(post("/usuarios/" + ana + "/tareas/deshacer-borrado").session(sesion))
                .andExpect(flash().attribute("mensaje", "Tarea «Dos» recuperada"));
        assertThat(titulos(ana)).containsExactly("Dos");
    }

    private List<String> titulos(Long idUsuario) {
        return tareaService.allTareasUsuario(idUsuario).stream().map(TareaData::getTitulo).collect(Collectors.toList());
    }
}
