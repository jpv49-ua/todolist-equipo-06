package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.servlet.http.Cookie;
import java.time.LocalDate;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;

// Tareas personales en inglés (cookie «idioma» = en): listado, formularios, detalle y avisos
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaTareasWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private TareaService tareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long usuarioId;

    @BeforeEach
    public void usuarioLogeado() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setNombre("Ana");
        usuario.setPassword("123");
        usuarioId = usuarioService.registrar(usuario).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(usuarioId);
    }

    private String listado() {
        return "/usuarios/" + usuarioId + "/tareas";
    }

    @Test
    public void elListadoSaleEnIngles() throws Exception {
        // GIVEN
        // Una tarea con prioridad media y fechas
        Long id = tareaService.nuevaTareaUsuario(usuarioId, "Lavar coche").getId();
        tareaService.asignaPrioridad(id, PrioridadTareaEnum.MEDIA);
        tareaService.asignaFechas(id, LocalDate.of(2026, 12, 1), null);

        // WHEN, THEN
        // la cabecera, los filtros, la tabla y los estados salen en inglés; las fechas, dd/MM/yyyy
        this.mockMvc.perform(get(listado()).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Task list</title>"),
                        containsString("<h1>My tasks</h1>"),
                        containsString("Tasks of Ana"),
                        containsString("+ New task"),
                        containsString("placeholder=\"Search tasks…\""),
                        containsString(">All categories</option>"),
                        containsString(">All statuses</option>"),
                        containsString(">Usual order</option>"),
                        containsString(">Most recent</option>"),
                        containsString(">Starred only</label>"),
                        containsString(">Show done and discarded</label>"),
                        containsString("aria-label=\"Select all\"/> Task</th>"),
                        containsString("<th>Priority</th>"),
                        containsString("<th>Dates</th>"),
                        containsString("<th>Status</th>"),
                        containsString(">To do</option>"),
                        containsString(">In progress</option>"),
                        containsString(">Done</option>"),
                        containsString(">Discarded</option>"),
                        containsString(">Medium</span>"),
                        containsString("From 01/12/2026"),
                        containsString("No category"),
                        containsString("+ add description"),
                        containsString("title=\"Star task\""),
                        containsString("title=\"Edit task\""),
                        containsString("title=\"Delete task\""),
                        containsString(">List</a>"),
                        containsString(">Calendar</a>"))))
                .andExpect(content().string(not(containsString("Por hacer"))));
    }

    @Test
    public void laRecurrenciaYLaDescripcionDelListadoSalenEnIngles() throws Exception {
        // GIVEN
        // Una tarea semanal con fecha de fin y descripción
        Long id = tareaService.nuevaTareaUsuario(usuarioId, "Regar").getId();
        tareaService.asignaFechas(id, null, LocalDate.of(2026, 12, 20));
        tareaService.asignaRecurrencia(id, RecurrenciaTareaEnum.SEMANAL);
        tareaService.asignaDescripcion(id, "Las plantas del balcón");

        // WHEN, THEN
        // las fechas, la recurrencia y los botones de la descripción salen en inglés
        this.mockMvc.perform(get(listado()).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("Until 20/12/2026"),
                        containsString("↻ Weekly"),
                        containsString("title=\"Repeats every week\""),
                        containsString("title=\"See the description of “Regar”\""),
                        containsString("title=\"Edit the description\""),
                        containsString("title=\"Delete description\""),
                        containsString("data-confirmar=\"Are you sure you want to delete the description?\""))));
    }

    @Test
    public void losMensajesDeListadoVacioSalenEnIngles() throws Exception {
        // WHEN, THEN
        // sin tareas, el estado vacío sale en inglés
        this.mockMvc.perform(get(listado()).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("have any tasks yet"),
                        containsString("Write down here what you have to do."))));

        // con una tarea hecha, cada mensaje de «no hay» sale en inglés
        Long hecha = tareaService.nuevaTareaUsuario(usuarioId, "Hecha").getId();
        tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);
        this.mockMvc.perform(get(listado()).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("No pending tasks."),
                        containsString("All caught up! Done tasks show up with “Show done and discarded”."))));
        this.mockMvc.perform(get(listado()).cookie(INGLES).param("estado", "IN_PROGRESS"))
                .andExpect(content().string(allOf(
                        containsString("No tasks with status “In progress”."),
                        containsString("Try another status or clear the filters."))));
        this.mockMvc.perform(get(listado()).cookie(INGLES).param("destacadas", "true"))
                .andExpect(content().string(containsString("No task matches the filters")));
        this.mockMvc.perform(get(listado()).cookie(INGLES).param("buscar", "coche"))
                .andExpect(content().string(allOf(
                        containsString("No tasks match “coche”."),
                        containsString(">Clear search</a>"))));
    }

    @Test
    public void elFormularioDeNuevaTareaSaleEnIngles() throws Exception {
        // WHEN, THEN
        // el formulario, con sus prioridades y recurrencias, sale en inglés
        this.mockMvc.perform(get(listado() + "/nueva").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>New task</title>"),
                        containsString("aria-current=\"page\">New task</li>"),
                        containsString(">Task title:</label>"),
                        containsString(">Categories:</legend>"),
                        containsString("No categories yet."),
                        containsString(">Priority:</label>"),
                        containsString(">No priority</option>"),
                        containsString(">Low</option>"),
                        containsString(">High</option>"),
                        containsString(">Start date:</label>"),
                        containsString(">End date:</label>"),
                        containsString(">Repeats:</label>"),
                        containsString(">Does not repeat</option>"),
                        containsString(">Daily</option>"),
                        containsString(">Monthly</option>"),
                        containsString(">Description:</label>"),
                        containsString("Optional. Supports Markdown"),
                        containsString(">Create task</button>"),
                        containsString(">Cancel</a>"))));
    }

    @Test
    public void losErroresYAvisosDeCrearYEditarSalenEnIngles() throws Exception {
        // WHEN, THEN
        // las fechas al revés y la recurrencia sin fechas dan errores en inglés
        this.mockMvc.perform(post(listado() + "/nueva").cookie(INGLES).param("titulo", "T")
                        .param("fechaInicio", "2026-12-10").param("fechaFin", "2026-12-01"))
                .andExpect(content().string(containsString("The end date cannot be before the start date")));
        this.mockMvc.perform(post(listado() + "/nueva").cookie(INGLES).param("titulo", "T")
                        .param("recurrencia", "DIARIA"))
                .andExpect(content().string(containsString("A recurring task needs a start or end date")));

        // y crear y modificar avisan en inglés
        this.mockMvc.perform(post(listado() + "/nueva").cookie(INGLES).param("titulo", "T"))
                .andExpect(flash().attribute("mensaje", "Task created"));
        Long id = tareaService.allTareasUsuario(usuarioId).get(0).getId();
        this.mockMvc.perform(get("/tareas/" + id + "/editar").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>T · Edit</title>"),
                        containsString("<h2>Edit task</h2>"),
                        containsString(">Update task</button>"))));
        this.mockMvc.perform(post("/tareas/" + id + "/editar").cookie(INGLES).param("titulo", "T2"))
                .andExpect(flash().attribute("mensaje", "Task updated"));
    }

    @Test
    public void elDetalleSaleEnIngles() throws Exception {
        // GIVEN
        // Una tarea sin descripción y otra con descripción
        Long sin = tareaService.nuevaTareaUsuario(usuarioId, "Sin nada").getId();
        Long con = tareaService.nuevaTareaUsuario(usuarioId, "Con algo").getId();
        tareaService.asignaDescripcion(con, "Algo");

        // WHEN, THEN
        // el detalle sale en inglés, con la autoría como en GitHub
        this.mockMvc.perform(get("/tareas/" + sin).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Sin nada · Task</title>"),
                        containsString(">My tasks</a>"),
                        containsString("Created"),
                        containsString("a few seconds ago"),
                        containsString(">Status</dt>"),
                        containsString(">Description</h4>"),
                        containsString("This task has no description."),
                        containsString(" Add description</a>"),
                        containsString(">← Back</a>"),
                        not(containsString(">Descripción<")))));
        this.mockMvc.perform(get("/tareas/" + con).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString(" Edit description</a>"),
                        containsString(" Delete description</button>"),
                        containsString("data-confirmar=\"Are you sure you want to delete the description?\""))));
        // y al editar la descripción, el formulario
        this.mockMvc.perform(get("/tareas/" + con).cookie(INGLES).param("editar", "descripcion"))
                .andExpect(content().string(allOf(
                        containsString(">Change description</label>"),
                        containsString("Supports Markdown"),
                        containsString(">Save description</button>"),
                        containsString(">Cancel</a>"))));
    }

    @Test
    public void losAvisosDeLaDescripcionSalenEnIngles() throws Exception {
        // GIVEN
        // Una tarea
        Long id = tareaService.nuevaTareaUsuario(usuarioId, "T").getId();

        // WHEN, THEN
        // guardar una descripción vacía da un error en inglés y una válida, un aviso
        this.mockMvc.perform(post("/tareas/" + id + "/descripcion").cookie(INGLES).param("descripcion", " "))
                .andExpect(model().attribute("error", "The description cannot be empty"));
        this.mockMvc.perform(post("/tareas/" + id + "/descripcion").cookie(INGLES).param("descripcion", "Hola"))
                .andExpect(flash().attribute("mensaje", "Description saved"));
    }

    @Test
    public void losAvisosDeEstadoBorradoYDeshacerSalenEnIngles() throws Exception {
        // GIVEN
        // Una tarea normal y otra diaria con fecha de inicio
        Long normal = tareaService.nuevaTareaUsuario(usuarioId, "Normal").getId();
        Long diaria = tareaService.nuevaTareaUsuario(usuarioId, "Diaria").getId();
        tareaService.asignaFechas(diaria, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(diaria, RecurrenciaTareaEnum.DIARIA);
        MockHttpSession sesion = new MockHttpSession();

        // WHEN, THEN
        // cambiar el estado avisa en inglés, también de la siguiente repetición
        this.mockMvc.perform(post("/tareas/" + normal + "/estado").cookie(INGLES).param("estado", "IN_PROGRESS"))
                .andExpect(flash().attribute("mensaje", "Task status updated"));
        this.mockMvc.perform(post("/tareas/" + diaria + "/estado").cookie(INGLES).param("estado", "DONE"))
                .andExpect(flash().attribute("mensaje", "The next repetition of “Diaria” has been created"));

        // sin nada borrado no se puede deshacer
        this.mockMvc.perform(post(listado() + "/deshacer-borrado").cookie(INGLES).session(new MockHttpSession()))
                .andExpect(flash().attribute("error", "There is no deleted task to restore"));

        // al borrar sale el aviso con Deshacer, y al deshacer se recupera
        MvcResult borrado = this.mockMvc.perform(post("/tareas/" + normal + "/borrar").cookie(INGLES).session(sesion))
                .andReturn();
        this.mockMvc.perform(get(listado()).cookie(INGLES).session(sesion).flashAttrs(borrado.getFlashMap()))
                .andExpect(content().string(allOf(
                        containsString("Task “Normal” deleted"),
                        containsString("Undo"),
                        containsString("aria-label=\"Close the notice\""))));
        this.mockMvc.perform(post(listado() + "/deshacer-borrado").cookie(INGLES).session(sesion))
                .andExpect(flash().attribute("mensaje", "Task “Normal” restored"));
    }

    @Test
    public void conElSistemaEnEspanyolLosAvisosSiguenIgual() throws Exception {
        // GIVEN
        // Una tarea, sin la cookie del idioma
        Long id = tareaService.nuevaTareaUsuario(usuarioId, "T").getId();

        // WHEN, THEN
        // los avisos y los estados salen en español, como siempre
        this.mockMvc.perform(post("/tareas/" + id + "/estado").param("estado", "DONE"))
                .andExpect(flash().attribute("mensaje", "Estado de la tarea modificado correctamente"));
        this.mockMvc.perform(get(listado()).param("completadas", "true"))
                .andExpect(content().string(allOf(
                        containsString(">Por hacer</option>"),
                        containsString(">Hecha</option>"))));
        this.mockMvc.perform(get("/tareas/" + id))
                .andExpect(content().string(containsString("Creada")));
    }
}
