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

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Volver a la pantalla de origen: los enlaces a un formulario llevan volver=<página actual>,
// el formulario lo guarda (campo oculto y Cancelar/Volver) y al guardar se vuelve ahí.
// Con un volver de fuera de la aplicación se va al destino de siempre.
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class VolverWebTest {

    private static final String DE_FUERA = "https://malo.com/equipos";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    // Ana (logeada) en el equipo Proyecto, con una tarea de equipo y otra personal
    class Escenario {
        Long ana = addUsuario("ana@ua", "Ana García");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long tareaEquipo, tareaPersonal;

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            tareaEquipo = tareaService.nuevaTareaEquipo(equipo, ana, "Crear la API").getId();
            tareaPersonal = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
            // Con fechas de hoy, para que salgan en los calendarios
            java.time.LocalDate hoy = java.time.LocalDate.now();
            tareaService.asignaFechas(tareaEquipo, hoy, hoy);
            tareaService.asignaFechas(tareaPersonal, hoy, hoy);
            when(managerUserSession.usuarioLogeado()).thenReturn(ana);
        }

        String html(String url) throws Exception {
            return mockMvc.perform(get(url)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
        }

        // Un formulario abierto con volver
        String html(String url, String volver) throws Exception {
            return mockMvc.perform(get(url).param("volver", volver)).andExpect(status().isOk())
                    .andReturn().getResponse().getContentAsString();
        }
    }

    // El HTML de un formulario abierto con volver lo guarda en un campo oculto y en su Volver/Cancelar
    private static void assertGuardaVolver(String html, String volver) {
        String escapado = volver.replace("&", "&amp;");
        assertThat(html).contains("name=\"volver\" value=\"" + escapado + "\"")
                .contains("href=\"" + escapado + "\"");
    }

    // ---------- A. Formularios de tareas ----------

    @Test
    public void lasVistasDelEquipoAbrenLosFormulariosDeTareaConVolver() throws Exception {
        Escenario e = new Escenario();
        String estados = "/equipos/" + e.equipo + "/estados";

        String html = e.html(estados + "?responsable=" + e.ana + "&destacadas=false");
        assertThat(html)
                .contains("/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar?volver=" + estados)
                .contains("/equipos/" + e.equipo + "/tareas/nueva?volver=" + estados);
        assertThat(e.html("/equipos/" + e.equipo + "/reparto"))
                .contains("/equipos/" + e.equipo + "/tareas/nueva?volver=/equipos/" + e.equipo + "/reparto");
        assertThat(e.html("/equipos/" + e.equipo + "/cronograma"))
                .contains("/equipos/" + e.equipo + "/tareas/nueva?volver=/equipos/" + e.equipo + "/cronograma");
        assertThat(e.html("/equipos/" + e.equipo))
                .contains("/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar?volver=/equipos/" + e.equipo);
        assertThat(e.html("/equipos/" + e.equipo + "/calendario"))
                .contains("/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar?volver=/equipos/" + e.equipo + "/calendario");
    }

    @Test
    public void editarUnaTareaDeEquipoVuelveDondeSeAbrio() throws Exception {
        Escenario e = new Escenario();
        String volver = "/equipos/" + e.equipo + "/estados?hito=7&destacadas=true";
        String url = "/equipos/" + e.equipo + "/tareas/" + e.tareaEquipo + "/editar";

        assertGuardaVolver(e.html(url, volver), volver);

        mockMvc.perform(post(url).param("titulo", "Crear la API REST").param("volver", volver))
                .andExpect(redirectedUrl(volver));
        // Sin volver, o con uno de fuera, al equipo como siempre
        mockMvc.perform(post(url).param("titulo", "Crear la API REST").param("volver", DE_FUERA))
                .andExpect(redirectedUrl("/equipos/" + e.equipo));
        mockMvc.perform(post(url).param("titulo", "Crear la API REST"))
                .andExpect(redirectedUrl("/equipos/" + e.equipo));
    }

    @Test
    public void crearUnaTareaDeEquipoVuelveDondeSeAbrio() throws Exception {
        Escenario e = new Escenario();
        String volver = "/equipos/" + e.equipo + "/cronograma?desde=2026-12-07&agrupar=hito";
        String url = "/equipos/" + e.equipo + "/tareas/nueva";

        assertGuardaVolver(e.html(url, volver), volver);

        mockMvc.perform(post(url).param("titulo", "Escribir los tests").param("volver", volver))
                .andExpect(redirectedUrl(volver));
        mockMvc.perform(post(url).param("titulo", "Escribir más tests").param("volver", DE_FUERA))
                .andExpect(redirectedUrl("/equipos/" + e.equipo));
    }

    @Test
    public void lasTareasPersonalesVuelvenAlCalendarioOALaListaConSusFiltros() throws Exception {
        Escenario e = new Escenario();
        String calendario = "/usuarios/" + e.ana + "/calendario?mes=" + java.time.YearMonth.now();
        String lista = "/usuarios/" + e.ana + "/tareas?estado=TODO&buscar=pan";

        assertThat(e.html(calendario)).contains("/tareas/" + e.tareaPersonal + "/editar?volver=/usuarios/" + e.ana + "/calendario");
        assertThat(e.html(lista))
                .contains("/tareas/" + e.tareaPersonal + "/editar?volver=/usuarios/" + e.ana + "/tareas")
                .contains("/usuarios/" + e.ana + "/tareas/nueva?volver=/usuarios/" + e.ana + "/tareas");

        // Editar
        assertGuardaVolver(e.html("/tareas/" + e.tareaPersonal + "/editar", calendario), calendario);
        mockMvc.perform(post("/tareas/" + e.tareaPersonal + "/editar").param("titulo", "Comprar pan integral")
                        .param("volver", calendario))
                .andExpect(redirectedUrl(calendario));
        mockMvc.perform(post("/tareas/" + e.tareaPersonal + "/editar").param("titulo", "Comprar pan")
                        .param("volver", DE_FUERA))
                .andExpect(redirectedUrl("/usuarios/" + e.ana + "/tareas"));

        // Nueva
        assertGuardaVolver(e.html("/usuarios/" + e.ana + "/tareas/nueva", lista), lista);
        mockMvc.perform(post("/usuarios/" + e.ana + "/tareas/nueva").param("titulo", "Pagar la luz")
                        .param("volver", lista))
                .andExpect(redirectedUrl(lista));

        // Descripción
        assertGuardaVolver(e.html("/tareas/" + e.tareaPersonal, lista), lista);
        mockMvc.perform(post("/tareas/" + e.tareaPersonal + "/descripcion").param("descripcion", "De centeno")
                        .param("volver", lista))
                .andExpect(redirectedUrl(lista));
    }
}
