package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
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
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;

// Todas las acciones en lote de Mis tareas se pueden deshacer (botón Deshacer del aviso o Ctrl+Z),
// no solo el borrado. Deshacer quita siempre lo último que se hizo y solo vuelve atrás lo que cambió
// esa acción.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class DeshacerLoteWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @Autowired private CategoriaService categoriaService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long ana;
    private final MockHttpSession sesion = new MockHttpSession();

    private void registra() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setPassword("12345678");
        ana = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    private MvcResult lote(String accion, String valor, Long... ids) throws Exception {
        var peticion = post("/usuarios/" + ana + "/tareas/lote").session(sesion).param("accion", accion);
        for (Long id : ids) {
            peticion = peticion.param("ids", id.toString());
        }
        if (valor != null) {
            peticion = peticion.param("valor", valor);
        }
        return mockMvc.perform(peticion).andReturn();
    }

    private MvcResult deshacer() throws Exception {
        return mockMvc.perform(post("/usuarios/" + ana + "/tareas/deshacer-borrado").session(sesion)).andReturn();
    }

    @Test
    public void destacarEnLoteSaleConDeshacerYSeDeshace() throws Exception {
        registra();
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "Dos").getId();
        Long yaDestacada = tareaService.nuevaTareaUsuario(ana, "Tres").getId();
        tareaService.cambiaDestacada(yaDestacada, true);

        MvcResult hecho = lote("destacar", null, t1, t2, yaDestacada);
        assertThat(hecho.getFlashMap().get("avisoDeshacer")).isEqualTo("3 tareas destacadas");
        assertThat(hecho.getFlashMap().get("mensaje")).isNull();

        // El aviso con Deshacer, en lugar del aviso flotante
        String html = HtmlUtils.htmlUnescape(mockMvc.perform(get("/usuarios/" + ana + "/tareas").session(sesion)
                        .flashAttrs(hecho.getFlashMap()))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(html).contains("id=\"formDeshacerBorrado\"").contains("aviso-deshacer")
                .contains("<span>3 tareas destacadas</span>").doesNotContain("aviso-flotante");

        MvcResult deshecho = deshacer();
        assertThat(deshecho.getFlashMap().get("mensaje")).isEqualTo("Deshecho: 3 tareas destacadas");
        assertThat(tareaService.findById(t1).isDestacada()).isFalse();
        assertThat(tareaService.findById(t2).isDestacada()).isFalse();
        // La que ya lo estaba, lo sigue estando
        assertThat(tareaService.findById(yaDestacada).isDestacada()).isTrue();
    }

    @Test
    public void deshacerSoloVuelveAtrasLoQueCambioEsaAccion() throws Exception {
        registra();
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "Dos").getId();
        tareaService.asignaPrioridad(t1, PrioridadTareaEnum.BAJA);

        lote("prioridad", "ALTA", t1, t2);
        // Después se cambia otra cosa de una de ellas, fuera del lote
        tareaService.cambiaDestacada(t1, true);

        deshacer();
        TareaData uno = tareaService.findById(t1);
        assertThat(uno.getPrioridad()).isEqualTo(PrioridadTareaEnum.BAJA);
        assertThat(uno.isDestacada()).isTrue();
        assertThat(tareaService.findById(t2).getPrioridad()).isNull();
    }

    @Test
    public void deshacerCategoriaSoloLaQuitaDondeNoEstaba() throws Exception {
        registra();
        Long casa = categoriaService.nuevaCategoriaUsuario(ana, "Casa").getId();
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "Dos").getId();
        tareaService.asignaCategorias(t1, List.of(casa));

        lote("categoria", casa.toString(), t1, t2);
        assertThat(tareaService.findById(t2).getCategoriaIds()).containsExactly(casa);

        deshacer();
        assertThat(tareaService.findById(t1).getCategoriaIds()).containsExactly(casa);
        assertThat(tareaService.findById(t2).getCategoriaIds()).isEmpty();
    }

    @Test
    public void deshacerMarcarHechasDevuelveElEstadoYQuitaLaRepeticionCreada() throws Exception {
        registra();
        Long enProgreso = tareaService.nuevaTareaUsuario(ana, "En progreso").getId();
        tareaService.cambiaEstadoTarea(enProgreso, EstadoTareaEnum.IN_PROGRESS);
        Long semanal = tareaService.nuevaTareaUsuario(ana, "Regar").getId();
        tareaService.asignaFechas(semanal, null, LocalDate.of(2026, 12, 10));
        tareaService.asignaRecurrencia(semanal, RecurrenciaTareaEnum.SEMANAL);

        lote("hecha", null, enProgreso, semanal);
        assertThat(tareaService.allTareasUsuario(ana)).hasSize(3);

        deshacer();
        assertThat(tareaService.findById(enProgreso).getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
        TareaData regar = tareaService.findById(semanal);
        assertThat(regar.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(regar.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        // La repetición que se creó al completarla ya no está
        assertThat(tareaService.allTareasUsuario(ana)).hasSize(2);
    }

    @Test
    public void deshacerQuitaPrimeroLoUltimo() throws Exception {
        registra();
        Long t1 = tareaService.nuevaTareaUsuario(ana, "Uno").getId();
        Long t2 = tareaService.nuevaTareaUsuario(ana, "Dos").getId();

        lote("borrar", null, t1);
        lote("destacar", null, t2);

        deshacer();
        assertThat(tareaService.findById(t2).isDestacada()).isFalse();
        assertThat(tareaService.findById(t1)).isNull();

        MvcResult segundo = deshacer();
        assertThat(segundo.getFlashMap().get("mensaje")).isEqualTo("Tarea «Uno» recuperada");
        assertThat(tareaService.allTareasUsuario(ana)).extracting(TareaData::getTitulo).contains("Uno");
    }

    // Ctrl+Z no se deja al navegador en una casilla o un desplegable (solo en los campos donde se escribe)
    @Test
    public void elAtajoNoSeIgnoraConElFocoEnUnaCasilla() throws Exception {
        String js = mockMvc.perform(get("/js/deshacer.js")).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(js).contains("TIPOS_TEXTO").doesNotContain("etiqueta === 'SELECT'");
    }
}
