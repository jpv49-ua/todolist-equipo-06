package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.CategoriaService;
import madstodolist.service.EquipoService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Mis tareas recuerda sus filtros, como Estados: al volver sin filtros en la URL (desde el menú,
// otra página o tras guardar una tarea) siguen puestos. «Quitar filtros» (?quitar=true) los olvida.
// Al redirigir con ellos no se pierde el aviso de la acción anterior
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class FiltrosMisTareasRecordadosWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private CategoriaService categoriaService;
    @Autowired private EquipoService equipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long ana, casa;
    private final MockHttpSession sesion = new MockHttpSession();

    private void escenario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setPassword("12345678");
        ana = usuarioService.registrar(usuario).getId();
        casa = categoriaService.nuevaCategoriaUsuario(ana, "Casa").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    private String lista() {
        return "/usuarios/" + ana + "/tareas";
    }

    private String html(String url) throws Exception {
        return mockMvc.perform(get(url).session(sesion)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
    }

    @Test
    public void alVolverAMisTareasSiguenLosFiltros() throws Exception {
        escenario();
        mockMvc.perform(get(lista()).session(sesion).param("categoria", casa.toString())
                        .param("destacadas", "true").param("estado", "TODO").param("buscar", "pan"))
                .andExpect(status().isOk());

        mockMvc.perform(get(lista()).session(sesion))
                .andExpect(redirectedUrl(lista() + "?categoria=" + casa + "&destacadas=true&estado=TODO&buscar=pan"));
    }

    @Test
    public void quitarFiltrosLosOlvidaYElChipSoloSaleConFiltros() throws Exception {
        escenario();
        assertThat(html(lista())).doesNotContain("?quitar=true");

        mockMvc.perform(get(lista()).session(sesion).param("vencidas", "true")).andExpect(status().isOk());
        assertThat(html(lista() + "?vencidas=true")).contains("href=\"" + lista() + "?quitar=true\"");

        mockMvc.perform(get(lista()).session(sesion).param("quitar", "true")).andExpect(status().isOk());
        assertThat(html(lista())).doesNotContain("?quitar=true");
    }

    @Test
    public void elFormularioConTodoVacioOlvidaLosFiltros() throws Exception {
        escenario();
        mockMvc.perform(get(lista()).session(sesion).param("destacadas", "true")).andExpect(status().isOk());
        mockMvc.perform(get(lista()).session(sesion).param("categoria", "").param("estado", "")
                .param("orden", "").param("buscar", "")).andExpect(status().isOk());
        mockMvc.perform(get(lista()).session(sesion)).andExpect(status().isOk());
    }

    @Test
    public void cambiarSoloElOrdenNoPierdeLosFiltros() throws Exception {
        escenario();
        mockMvc.perform(get(lista()).session(sesion).param("completadas", "true")).andExpect(status().isOk());
        mockMvc.perform(get(lista()).session(sesion).param("orden", "recientes"))
                .andExpect(redirectedUrl(lista() + "?completadas=true"));
        // Y el orden se sigue recordando aparte
        assertThat(html(lista() + "?completadas=true")).containsPattern("value=\"recientes\"[^>]*selected");
    }

    @Test
    public void alRedirigirConLosFiltrosSeConservaElAvisoAnterior() throws Exception {
        escenario();
        mockMvc.perform(get(lista()).session(sesion).param("destacadas", "true")).andExpect(status().isOk());

        mockMvc.perform(get(lista()).session(sesion).flashAttr("mensaje", "Tarea creada correctamente")
                        .flashAttr("tareaBorrada", "Comprar pan"))
                .andExpect(redirectedUrl(lista() + "?destacadas=true"))
                .andExpect(flash().attribute("mensaje", "Tarea creada correctamente"))
                .andExpect(flash().attribute("tareaBorrada", "Comprar pan"));
    }

    @Test
    public void enEstadosTambienSeConservaElAvisoAnterior() throws Exception {
        escenario();
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        String estados = "/equipos/" + equipo + "/estados";
        mockMvc.perform(get(estados).session(sesion).param("destacadas", "true")).andExpect(status().isOk());

        mockMvc.perform(get(estados).session(sesion).flashAttr("mensaje", "Tarea creada correctamente"))
                .andExpect(redirectedUrl(estados + "?destacadas=true"))
                .andExpect(flash().attribute("mensaje", "Tarea creada correctamente"));
    }

    @Test
    public void destacadasDelMenuEsUnaVistaQueNoCambiaLosFiltrosRecordados() throws Exception {
        escenario();
        mockMvc.perform(get(lista()).session(sesion).param("vencidas", "true")).andExpect(status().isOk());

        // La vista Destacadas del menú no redirige, no guarda sus filtros y marca «Destacadas» en el menú
        String destacadas = html(lista() + "?destacadas=true&vista=destacadas");
        assertThat(destacadas).contains("aria-current=\"page\" href=\"" + lista() + "?destacadas=true&amp;vista=destacadas\">Destacadas</a>")
                .doesNotContain("?quitar=true");
        mockMvc.perform(get(lista()).session(sesion)).andExpect(redirectedUrl(lista() + "?vencidas=true"));

        // Filtrar por destacadas desde el chip es Mis tareas: el menú marca «Tareas»
        String filtrada = html(lista() + "?destacadas=true");
        assertThat(filtrada).contains("aria-current=\"page\" href=\"" + lista() + "\">Tareas</a>");
    }
}
