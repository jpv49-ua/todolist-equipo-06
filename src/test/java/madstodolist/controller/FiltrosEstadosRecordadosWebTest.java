package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Estados recuerda en la sesión los filtros de cada equipo: al volver a la pestaña (sin filtros en
// la URL) siguen puestos. «Quitar filtros» (?quitar=true) los olvida
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class FiltrosEstadosRecordadosWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long ana, web, movil;
    private final MockHttpSession sesion = new MockHttpSession();

    private void escenario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        ana = usuarioService.registrar(usuario).getId();
        web = equipoService.crearEquipo("Proyecto Web", ana).getId();
        movil = equipoService.crearEquipo("App Móvil", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    private String estados(Long equipo) {
        return "/equipos/" + equipo + "/estados";
    }

    @Test
    public void alVolverAEstadosSiguenLosFiltrosDeEseEquipo() throws Exception {
        escenario();
        mockMvc.perform(get(estados(web)).session(sesion)
                .param("responsable", ana.toString()).param("destacadas", "true")).andExpect(status().isOk());

        mockMvc.perform(get(estados(web)).session(sesion))
                .andExpect(redirectedUrl(estados(web) + "?responsable=" + ana + "&destacadas=true"));
        // Los de un equipo no se aplican a otro
        mockMvc.perform(get(estados(movil)).session(sesion)).andExpect(status().isOk());
    }

    @Test
    public void quitarFiltrosLosOlvida() throws Exception {
        escenario();
        mockMvc.perform(get(estados(web)).session(sesion).param("vencidas", "true")).andExpect(status().isOk());
        String html = mockMvc.perform(get(estados(web) + "?vencidas=true").session(sesion))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(html).contains("href=\"" + estados(web) + "?quitar=true\"");

        mockMvc.perform(get(estados(web)).session(sesion).param("quitar", "true")).andExpect(status().isOk());
        String sinFiltros = mockMvc.perform(get(estados(web)).session(sesion)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(sinFiltros).doesNotContain("?quitar=true");
    }

    @Test
    public void elFormularioConTodoVacioOlvidaLosFiltros() throws Exception {
        escenario();
        mockMvc.perform(get(estados(web)).session(sesion).param("destacadas", "true")).andExpect(status().isOk());
        mockMvc.perform(get(estados(web)).session(sesion).param("responsable", "").param("categoria", "").param("hito", ""))
                .andExpect(status().isOk());
        mockMvc.perform(get(estados(web)).session(sesion)).andExpect(status().isOk());
    }
}
