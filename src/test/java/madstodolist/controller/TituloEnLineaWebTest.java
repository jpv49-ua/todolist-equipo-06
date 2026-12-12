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
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Cambiar el título de una tarea en la propia lista (Mis tareas, Estados y Reparto), sin pasar por
// el formulario Editar: tituloEnLinea.js lo envía con fetch y la cabecera X-Requested-With
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TituloEnLineaWebTest {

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

    private String html(String url) throws Exception {
        return HtmlUtils.htmlUnescape(mockMvc.perform(get(url)).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    @Test
    public void seCambiaElTituloDeUnaTareaPersonal() throws Exception {
        entraAna();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Práctica").getId();

        // Con fetch responde con el título tal como queda guardado (sin espacios a los lados)
        mockMvc.perform(post("/tareas/" + tarea + "/titulo").param("titulo", "  Práctica 4  ")
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isOk())
                .andExpect(content().string("Práctica 4"));
        assertThat(tareaService.findById(tarea).getTitulo()).isEqualTo("Práctica 4");

        // Sin JavaScript vuelve a la pantalla de la que venía
        mockMvc.perform(post("/tareas/" + tarea + "/titulo").param("titulo", "Práctica 5")
                        .param("volver", "/usuarios/" + ana + "/tareas?buscar=pra"))
                .andExpect(redirectedUrl("/usuarios/" + ana + "/tareas?buscar=pra"));
        assertThat(tareaService.findById(tarea).getTitulo()).isEqualTo("Práctica 5");
    }

    @Test
    public void unTituloVacioOLargoNoSeGuarda() throws Exception {
        entraAna();
        Long tarea = tareaService.nuevaTareaUsuario(ana, "Práctica").getId();

        mockMvc.perform(post("/tareas/" + tarea + "/titulo").param("titulo", "   ")
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("El título de la tarea no puede estar vacío"));
        mockMvc.perform(post("/tareas/" + tarea + "/titulo").param("titulo", "x".repeat(256))
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isBadRequest())
                .andExpect(content().string("El título de la tarea no puede tener más de 255 caracteres"));
        assertThat(tareaService.findById(tarea).getTitulo()).isEqualTo("Práctica");
    }

    @Test
    public void otroUsuarioNoPuedeCambiarElTitulo() throws Exception {
        entraAna();
        Long luis = registra("luis@ua");
        Long tarea = tareaService.nuevaTareaUsuario(luis, "Suya").getId();

        mockMvc.perform(post("/tareas/" + tarea + "/titulo").param("titulo", "Mía")
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/tareas/999999/titulo").param("titulo", "Mía"))
                .andExpect(status().isNotFound());
        assertThat(tareaService.findById(tarea).getTitulo()).isEqualTo("Suya");
    }

    @Test
    public void seCambiaElTituloDeUnaTareaDeEquipoSinTocarResponsables() throws Exception {
        entraAna();
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, ana, "API").getId();
        tareaService.modificaTareaEquipo(tarea, "API", ana);

        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/titulo").param("titulo", "API REST")
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isOk())
                .andExpect(content().string("API REST"));
        assertThat(tareaService.findById(tarea).getTitulo()).isEqualTo("API REST");
        assertThat(tareaService.findById(tarea).getResponsables()).hasSize(1);

        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/titulo").param("titulo", "")
                        .header("X-Requested-With", "fetch"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/equipos/" + equipo + "/tareas/" + tarea + "/titulo").param("titulo", "API v2")
                        .param("volver", "/equipos/" + equipo + "/reparto"))
                .andExpect(redirectedUrl("/equipos/" + equipo + "/reparto"));
        assertThat(tareaService.findById(tarea).getTitulo()).isEqualTo("API v2");
    }

    @Test
    public void quienNoEsDelEquipoNoPuedeCambiarElTitulo() throws Exception {
        entraAna();
        Long luis = registra("luis@ua");
        Long otro = equipoService.crearEquipo("Otro", luis).getId();
        Long ajena = tareaService.nuevaTareaEquipo(otro, luis, "Ajena").getId();
        Long mio = equipoService.crearEquipo("Proyecto", ana).getId();

        mockMvc.perform(post("/equipos/" + otro + "/tareas/" + ajena + "/titulo").param("titulo", "Mía"))
                .andExpect(status().isUnauthorized());
        // Una tarea que no es de ese equipo
        mockMvc.perform(post("/equipos/" + mio + "/tareas/" + ajena + "/titulo").param("titulo", "Mía"))
                .andExpect(status().isNotFound());
        assertThat(tareaService.findById(ajena).getTitulo()).isEqualTo("Ajena");
    }

    @Test
    public void lasListasPermitenCambiarElTitulo() throws Exception {
        entraAna();
        Long personal = tareaService.nuevaTareaUsuario(ana, "Práctica").getId();
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long deEquipo = tareaService.nuevaTareaEquipo(equipo, ana, "API").getId();

        assertThat(html("/usuarios/" + ana + "/tareas"))
                .contains("data-url-titulo=\"/tareas/" + personal + "/titulo\"")
                .contains("class=\"boton-icono boton-cambiar-titulo\"")
                .contains("/js/tituloEnLinea");
        for (String vista : new String[]{"estados", "reparto"}) {
            assertThat(html("/equipos/" + equipo + "/" + vista)).as(vista)
                    .contains("data-url-titulo=\"/equipos/" + equipo + "/tareas/" + deEquipo + "/titulo\"")
                    .contains("class=\"dropdown-item boton-cambiar-titulo\"")
                    .contains("/js/tituloEnLinea");
        }
    }

    @Test
    public void laAyudaDeAtajosIncluyeF2() throws Exception {
        entraAna();
        assertThat(html("/usuarios/" + ana + "/tareas")).contains("<kbd>F2</kbd>").contains("Cambiar el título");
    }
}
