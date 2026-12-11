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
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.util.HtmlUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// La lista de equipos se puede filtrar por nombre (buscar) y quedarse con los del usuario (mios)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class BuscarEquiposWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long ana;

    // Ana es miembro de Proyecto Web y de App Móvil, pero no de Marketing
    private void escenario() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("12345678");
        ana = usuarioService.registrar(usuario).getId();
        equipoService.crearEquipo("Proyecto Web", ana);
        equipoService.crearEquipo("App Móvil", ana);
        equipoService.crearEquipo("Marketing");
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);
    }

    private String lista(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString());
    }

    @Test
    public void sinFiltrosSalenTodosYElFormularioDeBusqueda() throws Exception {
        escenario();
        String html = lista("/equipos");
        assertThat(html).contains(">Proyecto Web<", ">App Móvil<", ">Marketing<")
                .contains("name=\"buscar\"").contains("name=\"mios\"")
                .doesNotContain("<th>Id</th>")
                .doesNotContain("Quitar filtros");
    }

    @Test
    public void buscarPorNombreSinTildes() throws Exception {
        escenario();
        String html = lista("/equipos?buscar=movil");
        assertThat(html).contains(">App Móvil<").doesNotContain(">Proyecto Web<").doesNotContain(">Marketing<")
                .contains("value=\"movil\"").contains("Quitar filtros");
    }

    @Test
    public void soloMisEquipos() throws Exception {
        escenario();
        String html = lista("/equipos?mios=true");
        assertThat(html).contains(">Proyecto Web<", ">App Móvil<").doesNotContain(">Marketing<");
        // Con las dos cosas a la vez
        assertThat(lista("/equipos?mios=true&buscar=market")).doesNotContain(">Marketing<")
                .contains("Ningún equipo coincide con la búsqueda");
    }

    @Test
    public void sinResultadosLoDice() throws Exception {
        escenario();
        assertThat(lista("/equipos?buscar=zzz")).contains("Ningún equipo coincide con la búsqueda");
        assertThat(lista("/equipos")).doesNotContain("Ningún equipo coincide con la búsqueda");
    }
}
