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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Avisos flotantes: los mensajes de éxito («Tarea creada correctamente»…) salen en todas las
// páginas en un aviso común abajo (aviso-flotante) que se cierra solo, en lugar de una alerta
// verde distinta en cada página. Los errores siguen como alerta fija en la página.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class AvisosFlotantesWebTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UsuarioService usuarioService;
    @Autowired private TareaService tareaService;
    @Autowired private EquipoService equipoService;
    @MockBean private ManagerUserSession managerUserSession;

    private Long registra(String email, boolean admin) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("12345678");
        usuario.setAdmin(admin);
        return usuarioService.registrar(usuario).getId();
    }

    private String conFlash(String url, String atributo, String texto) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url).flashAttr(atributo, texto))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    private static int veces(String html, String texto) {
        Matcher m = Pattern.compile(Pattern.quote(texto)).matcher(html);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    @Test
    public void elMensajeDeExitoSaleEnUnAvisoFlotanteEnTodasLasPaginas() throws Exception {
        Long ana = registra("ana@ua", true);
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        for (String url : new String[]{"/usuarios/" + ana + "/tareas", "/tareas/" + tarea, "/cuenta", "/equipos",
                "/equipos/" + equipo, "/equipos/" + equipo + "/hitos", "/equipos/" + equipo + "/categorias",
                "/usuarios/" + ana + "/categorias", "/registrados"}) {
            String html = conFlash(url, "mensaje", "Todo guardado");
            assertThat(veces(html, "class=\"aviso-reparto aviso-flotante")).as(url).isEqualTo(1);
            assertThat(html).as(url).containsPattern("aviso-flotante[^\"]*\" role=\"status\"[^>]*>\\s*<span>Todo guardado</span>");
            assertThat(veces(html, "Todo guardado")).as(url).isEqualTo(1);
            assertThat(html).as(url).doesNotContain("alert-success");
            // Su X la maneja interfaz.js (data-bs-dismiss="alert" no lo encuentra: no es un .alert)
            assertThat(html).as(url).containsPattern("<button type=\"button\" class=\"btn-close btn-close-white\" data-cerrar-aviso[^>]*aria-label=\"Cerrar el aviso\"");
        }
    }

    @Test
    public void losTablerosMantienenSuAvisoConDeshacerSinRepetirlo() throws Exception {
        Long ana = registra("ana@ua", false);
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        for (String url : new String[]{"/equipos/" + equipo + "/estados", "/equipos/" + equipo + "/reparto"}) {
            String html = conFlash(url, "mensaje", "Tarea movida");
            assertThat(veces(html, "Tarea movida")).as(url).isEqualTo(1);
            assertThat(html).as(url).doesNotContain("aviso-flotante\"");
        }
    }

    @Test
    public void losErroresSiguenComoAlertaFija() throws Exception {
        Long ana = registra("ana@ua", false);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        String html = conFlash("/usuarios/" + ana + "/tareas", "error", "Algo ha fallado");
        assertThat(html).contains("alert-danger").contains("Algo ha fallado").doesNotContain("aviso-flotante\"");
    }

    @Test
    public void trasCrearUnaTareaElListadoMuestraElAviso() throws Exception {
        Long ana = registra("ana@ua", false);
        when(managerUserSession.usuarioLogeado()).thenReturn(ana);

        mockMvc.perform(post("/usuarios/" + ana + "/tareas/nueva").param("titulo", "Comprar pan"))
                .andExpect(flash().attribute("mensaje", "Tarea creada correctamente"));
        String html = conFlash("/usuarios/" + ana + "/tareas", "mensaje", "Tarea creada correctamente");
        assertThat(html).contains("aviso-flotante").contains("Tarea creada correctamente");
    }

    @Test
    public void interfazJsCierraSoloLosAvisosFlotantes() throws Exception {
        String js = mockMvc.perform(get("/js/interfaz.js")).andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        assertThat(js).contains(".aviso-flotante").contains("bootstrap.Alert.getOrCreateInstance");
    }
}
