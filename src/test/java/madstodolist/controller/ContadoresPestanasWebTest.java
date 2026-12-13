package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
import madstodolist.service.SolicitudEquipoService;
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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Las pestañas del equipo dicen cuántos hay: Miembros (y, al líder, si hay solicitudes para
// entrar), Estados (tareas pendientes, ni hechas ni descartadas) e Hitos (abiertos)
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class ContadoresPestanasWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @Autowired private HitoService hitoService;
    @Autowired private SolicitudEquipoService solicitudEquipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long ana, luis, equipo;

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(email);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private void escenario() {
        ana = registra("ana@ua");
        luis = registra("luis@ua");
        Long marta = registra("marta@ua");
        equipo = equipoService.crearEquipo("Proyecto Web", ana, "secreta123").getId();
        equipoService.añadirUsuarioAEquipo(equipo, luis);
        tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API");
        tareaService.nuevaTareaEquipo(equipo, luis, "Escribir los tests");
        tareaService.cambiaEstadoTarea(tareaService.nuevaTareaEquipo(equipo, ana, "Diseñar").getId(), EstadoTareaEnum.DONE);
        tareaService.cambiaEstadoTarea(tareaService.nuevaTareaEquipo(equipo, ana, "Migrar").getId(), EstadoTareaEnum.DESCARTADA);
        hitoService.nuevoHito(equipo, "Beta", null, null);
        hitoService.cambiaCerrado(hitoService.nuevoHito(equipo, "Prototipo", null, null).getId(), true);
        solicitudEquipoService.solicitarAcceso(equipo, marta);
    }

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void lasPestanasDelEquipoMuestranSusContadores() throws Exception {
        escenario();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        // En todas las pestañas, por ejemplo Reparto
        String html = html("/equipos/" + equipo + "/reparto");
        assertThat(html).contains("<span class=\"contador-pestana\">2<span class=\"visually-hidden\"> miembros</span></span>")
                .contains("<span class=\"contador-pestana\">2<span class=\"visually-hidden\"> tareas pendientes</span></span>")
                .contains("<span class=\"contador-pestana\">1<span class=\"visually-hidden\"> hitos abiertos</span></span>")
                .contains("class=\"aviso-pestana\"").contains("1 solicitud pendiente");
        assertThat(html("/equipos/" + equipo)).contains(" tareas pendientes</span>");
    }

    @Test
    public void quienNoEsLiderNoVeElAvisoDeSolicitudes() throws Exception {
        escenario();
        when(managerUserSession.usuarioLogeado()).thenReturn(luis);

        assertThat(html("/equipos/" + equipo + "/estados")).contains(" tareas pendientes</span>")
                .doesNotContain("class=\"aviso-pestana\"");
    }
}
