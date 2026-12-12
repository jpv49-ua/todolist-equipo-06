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
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Paleta Ctrl/⌘+K: un cuadro para buscar en toda la app (páginas, equipos del usuario y sus tareas,
// personales y de esos equipos) y saltar al resultado con el teclado
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class PaletaWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long ana;

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private void entraAna() {
        ana = registra("ana@ua");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    @Test
    public void buscaTareasPersonalesYDeSusEquiposSinTildes() throws Exception {
        entraAna();
        Long camion = tareaService.nuevaTareaUsuario(ana, "Llamar al camión").getId();
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        Long api = tareaService.nuevaTareaEquipo(equipo, ana, "Revisar el camion de la API").getId();
        Long luis = registra("luis@ua");
        Long otro = equipoService.crearEquipo("Ajeno", luis).getId();
        tareaService.nuevaTareaEquipo(otro, luis, "Camión ajeno");

        mockMvc.perform(get("/buscar.json").param("q", "CAMION"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].url", hasItem("/tareas/" + camion)))
                .andExpect(jsonPath("$[*].url", hasItem("/equipos/" + equipo + "/tareas/" + api)))
                .andExpect(jsonPath("$[*].titulo", not(hasItem("Camión ajeno"))))
                .andExpect(jsonPath("$[?(@.titulo == 'Revisar el camion de la API')].detalle", hasItem("Proyecto Web · Por hacer")))
                .andExpect(jsonPath("$[?(@.titulo == 'Llamar al camión')].tipo", hasItem("tarea")));
    }

    @Test
    public void buscaEquiposDelUsuarioYPaginas() throws Exception {
        entraAna();
        Long equipo = equipoService.crearEquipo("Proyecto Web", ana).getId();
        equipoService.crearEquipo("Web ajena", registra("luis@ua"));

        mockMvc.perform(get("/buscar.json").param("q", "web"))
                .andExpect(jsonPath("$[0].tipo").value("equipo"))
                .andExpect(jsonPath("$[0].url").value("/equipos/" + equipo + "/estados"))
                .andExpect(jsonPath("$[*].titulo", not(hasItem("Web ajena"))));

        mockMvc.perform(get("/buscar.json").param("q", "calen"))
                .andExpect(jsonPath("$[0].tipo").value("pagina"))
                .andExpect(jsonPath("$[0].titulo").value("Calendario"))
                .andExpect(jsonPath("$[0].url").value("/usuarios/" + ana + "/calendario"));
    }

    @Test
    public void sinTextoDevuelveLasPaginasYComoMuchoVeinte() throws Exception {
        entraAna();
        for (int i = 0; i < 30; i++) {
            tareaService.nuevaTareaUsuario(ana, "Tarea " + i);
        }
        mockMvc.perform(get("/buscar.json"))
                .andExpect(jsonPath("$[*].tipo", not(hasItem("tarea"))))
                .andExpect(jsonPath("$[*].titulo", hasItem("Hoy")))
                .andExpect(jsonPath("$[*].titulo", hasItem("Mis tareas")));
        mockMvc.perform(get("/buscar.json").param("q", "tarea"))
                .andExpect(jsonPath("$", hasSize(lessThanOrEqualTo(20))));
    }

    @Test
    public void sinSesionNoResponde() throws Exception {
        mockMvc.perform(get("/buscar.json").param("q", "x")).andExpect(status().isUnauthorized());
    }

    @Test
    public void laPaginaTieneLaPaletaElBotonYElAtajo() throws Exception {
        entraAna();
        String html = HtmlUtils.htmlUnescape(mockMvc.perform(get("/usuarios/" + ana + "/tareas")).andReturn()
                .getResponse().getContentAsString(StandardCharsets.UTF_8));
        assertThat(html).contains("id=\"modalPaleta\"")
                .contains("role=\"combobox\"")
                .contains("role=\"listbox\"")
                .contains("data-bs-target=\"#modalPaleta\"")
                .contains("Buscar en toda la app")
                .contains("/js/paleta");
        assertThat(html).containsPattern("<kbd>Ctrl</kbd> \\+ <kbd>K</kbd>[\\s\\S]{0,80}Buscar en toda la app");
    }
}
