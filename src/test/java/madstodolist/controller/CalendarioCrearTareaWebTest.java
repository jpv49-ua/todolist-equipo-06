package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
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

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Crear una tarea pulsando un día del calendario, como en Google Calendar: una ventanita con el
// título y las fechas que se envía al mismo alta que el formulario de nueva tarea
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class CalendarioCrearTareaWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long usuarioLogeado() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);
        when(managerUserSession.usuarioLogeado()).thenReturn(usuario.getId());
        return usuario.getId();
    }

    @Test
    public void sinTituloNoSeCreaLaTarea() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = usuarioLogeado();

        // WHEN envía desde el calendario una tarea con el título en blanco
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "   ")
                        .param("fechaInicio", "2026-12-15")
                        .param("volver", "/usuarios/" + usuarioId + "/calendario?mes=2026-12"))
                // THEN se queda en el formulario con el error
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("El título de la tarea no puede estar vacío")));

        // AND no se ha creado ninguna tarea
        assertThat(tareaService.allTareasUsuario(usuarioId)).isEmpty();
    }

    @Test
    public void guardarCreaLaTareaConSusFechasYVuelveAlMismoMesDelCalendario() throws Exception {
        // GIVEN un usuario logeado que está viendo diciembre de 2026 en su calendario
        Long usuarioId = usuarioLogeado();
        String calendario = "/usuarios/" + usuarioId + "/calendario?mes=2026-12";

        // WHEN guarda desde la ventanita una tarea del 15 al 18
        this.mockMvc.perform(post("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Estudiar")
                        .param("fechaInicio", "2026-12-15")
                        .param("fechaFin", "2026-12-18")
                        .param("volver", calendario))
                // THEN vuelve al mismo mes del calendario
                .andExpect(redirectedUrl(calendario));

        // AND la tarea se ha creado con esas fechas
        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);
        assertThat(tareas).hasSize(1);
        assertThat(tareas.get(0).getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(tareas.get(0).getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 18));

        // AND ya sale en el calendario
        this.mockMvc.perform(get(calendario))
                .andExpect(content().string(containsString("Estudiar")));
    }

    @Test
    public void masOpcionesLlevaAlFormularioConElTituloYLasFechasRellenos() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = usuarioLogeado();

        // WHEN pulsa «Más opciones» en la ventanita, que lleva lo escrito al formulario completo
        this.mockMvc.perform(get("/usuarios/" + usuarioId + "/tareas/nueva")
                        .param("titulo", "Estudiar")
                        .param("fechaInicio", "2026-12-15")
                        .param("fechaFin", "2026-12-18")
                        .param("volver", "/usuarios/" + usuarioId + "/calendario?mes=2026-12"))
                // THEN el formulario sale con el título y las fechas rellenos, y vuelve al calendario
                .andExpect(content().string(containsString("value=\"Estudiar\"")))
                .andExpect(content().string(containsString("value=\"2026-12-15\"")))
                .andExpect(content().string(containsString("value=\"2026-12-18\"")))
                .andExpect(content().string(containsString("/usuarios/" + usuarioId + "/calendario?mes=2026-12")));
    }

    @Test
    public void elCalendarioTieneLaVentanitaParaCrearUnaTareaQueVuelveAlMismoMes() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = usuarioLogeado();
        String nueva = "/usuarios/" + usuarioId + "/tareas/nueva";

        // WHEN abre su calendario en diciembre de 2026
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario?mes=2026-12"))
                .andReturn().getResponse().getContentAsString();

        // THEN está la ventanita: un formulario que crea la tarea con su título y sus fechas
        // (Guardar) o la lleva al formulario completo (Más opciones), y vuelve a este mes
        assertThat(html).containsPattern("<dialog[^>]*id=\"nuevaTareaCalendario\"");
        assertThat(html).containsPattern("<form[^>]*method=\"post\"[^>]*action=\"" + nueva + "\"");
        assertThat(html).contains("name=\"titulo\"", "name=\"fechaInicio\"", "name=\"fechaFin\"");
        assertThat(html).containsPattern("name=\"volver\"\\s+value=\"/usuarios/" + usuarioId + "/calendario\\?mes=2026-12\"");
        assertThat(html).containsPattern("<button[^>]*formmethod=\"get\"[^>]*formaction=\"" + nueva + "\"[^>]*>Más opciones<");
        assertThat(html).containsPattern("<button[^>]*type=\"submit\"[^>]*>Guardar<");
    }

    @Test
    public void enElCalendarioDelEquipoLaVentanitaCreaLaTareaEnElEquipoSinAsignar() throws Exception {
        // GIVEN un usuario logeado que es miembro de un equipo
        Long usuarioId = usuarioLogeado();
        EquipoData equipo = equipoService.crearEquipo("Proyecto Web");
        equipoService.añadirUsuarioAEquipo(equipo.getId(), usuarioId);
        String calendario = "/equipos/" + equipo.getId() + "/calendario?mes=2026-12";

        // WHEN abre el calendario del equipo
        String html = this.mockMvc.perform(get(calendario)).andReturn().getResponse().getContentAsString();

        // THEN la ventanita envía la tarea al alta de tareas del equipo
        assertThat(html).containsPattern("<form[^>]*method=\"post\"[^>]*action=\"/equipos/" + equipo.getId() + "/tareas/nueva\"");

        // AND al guardar sin elegir responsables, la tarea se crea en el equipo sin asignar
        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/tareas/nueva")
                        .param("titulo", "Preparar la demo")
                        .param("fechaInicio", "2026-12-15")
                        .param("volver", calendario))
                .andExpect(redirectedUrl(calendario));
        List<TareaData> tareas = tareaService.allTareasEquipo(equipo.getId());
        assertThat(tareas).hasSize(1);
        assertThat(tareas.get(0).getResponsables()).isEmpty();
    }

    @Test
    public void cadaDiaDelCalendarioSePuedePulsarConElTecladoParaCrearUnaTarea() throws Exception {
        // GIVEN un usuario logeado
        Long usuarioId = usuarioLogeado();

        // WHEN abre su calendario en diciembre de 2026
        String html = this.mockMvc.perform(get("/usuarios/" + usuarioId + "/calendario?mes=2026-12"))
                .andReturn().getResponse().getContentAsString();

        // THEN cada día es un botón al que se llega con el tabulador y que dice qué hace
        assertThat(html).containsPattern("class=\"calendario-dia\"[^>]*data-fecha=\"2026-12-15\"[^>]*"
                + "tabindex=\"0\"[^>]*role=\"button\"[^>]*aria-label=\"Nueva tarea el 15 de diciembre\"");
    }
}
