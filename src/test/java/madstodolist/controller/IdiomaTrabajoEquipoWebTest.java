package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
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

// Trabajo en equipo en inglés (cookie «idioma» = en): tareas del equipo, tablero, reparto,
// cronograma, hitos y calendario del equipo
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaTrabajoEquipoWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private HitoService hitoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long anaId;
    private Long beaId;
    private Long equipoId;
    private String equipo;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @BeforeEach
    public void equipoDeAnaYBea() {
        anaId = registra("ana@ua", "Ana");
        beaId = registra("bea@ua", "Bea");
        equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, beaId);
        equipo = "/equipos/" + equipoId;
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
    }

    private Long tarea(Long idResponsable, String titulo) {
        return tareaService.nuevaTareaEquipo(equipoId, idResponsable, titulo).getId();
    }

    @Test
    public void losFormulariosDeTareaDelEquipoSalenEnIngles() throws Exception {
        // GIVEN
        // Una tarea del equipo
        Long tareaId = tarea(anaId, "Crear la API");

        // WHEN, THEN
        // el formulario de nueva tarea sale en inglés
        this.mockMvc.perform(get(equipo + "/tareas/nueva").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>New team task</title>"),
                        containsString(">New task</h2>"),
                        containsString("<a href=\"/equipos/" + equipoId + "/estados\">Proyecto</a>"),
                        containsString(">Task details</strong>"),
                        containsString(">What needs to be done?</label>"),
                        containsString("placeholder=\"e.g. Chop the onion\""),
                        containsString(">Priority</label>"),
                        containsString(">No priority</option>"),
                        containsString(">High</option>"),
                        containsString(">Create task</button>"),
                        containsString(">← Back</a>"))));

        // y también el de editarla
        this.mockMvc.perform(get(equipo + "/tareas/" + tareaId + "/editar").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Crear la API · Edit</title>"),
                        containsString(">Edit task</h2>"),
                        containsString(">Save changes</button>"))));
    }

    @Test
    public void elTableroSaleEnIngles() throws Exception {
        // GIVEN
        // Un equipo con límite 1 y dos tareas en progreso, una de ellas destacada
        equipoService.cambiaLimiteEnProgreso(equipoId, 1);
        Long apiId = tarea(anaId, "Crear la API");
        Long webId = tarea(beaId, "Crear la web");
        tareaService.cambiaEstadoTarea(apiId, EstadoTareaEnum.IN_PROGRESS, anaId);
        tareaService.cambiaEstadoTarea(webId, EstadoTareaEnum.IN_PROGRESS, anaId);
        tareaService.cambiaDestacada(apiId, true);

        // WHEN, THEN
        // la vista de estados sale en inglés
        this.mockMvc.perform(get(equipo + "/estados").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Proyecto · Statuses</title>"),
                        containsString(">← Teams</a>"),
                        containsString(">Team Proyecto</h1>"),
                        containsString(">2 tasks</p>"),
                        containsString(">+ New task</a>"),
                        containsString("aria-label=\"Filter the statuses view\""),
                        containsString(">All assignees</option>"),
                        containsString(">Show discarded</label>"),
                        containsString("Drag tasks to change their status or order"),
                        containsString("aria-label=\"In progress: 2 tasks (the team has 2, limit 1)\""),
                        containsString("aria-label=\"To do: 0 tasks\""),
                        containsString(">In progress</span>"))))
                .andExpect(content().string(allOf(
                        containsString("title=\"Limit: 1\""),
                        containsString("aria-label=\"Remove from starred\""),
                        containsString(">Rename</button>"),
                        containsString("title=\"Move to…\""),
                        containsString("aria-label=\"Move “Crear la API” to another status\""),
                        containsString(">Move to…</h6>"),
                        containsString(">Move up</button>"),
                        containsString(">Move down</button>"),
                        containsString(">Drop a task here</p>"),
                        not(containsString("Suelta aquí")))));
    }

    @Test
    public void elRepartoSaleEnIngles() throws Exception {
        // GIVEN
        // Una tarea de Ana y otra sin asignar
        tarea(anaId, "Crear la API");
        tarea(null, "Crear la web");

        // WHEN, THEN
        // el reparto sale en inglés
        this.mockMvc.perform(get(equipo + "/reparto").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Proyecto · Assignment</title>"),
                        containsString(">2 members · 2 tasks</p>"),
                        containsString("aria-label=\"Filter the workload\""),
                        containsString(">Show completed</label>"),
                        containsString(">Members shown</label>"),
                        containsString(">All members (2)</option>"),
                        containsString(">Only with tasks</option>"),
                        containsString("Drag tasks onto a column or an avatar"),
                        containsString("aria-label=\"Go to a member\""),
                        containsString(">Go to</span>"),
                        containsString("title=\"Ana (you): 1 task\""))))
                .andExpect(content().string(allOf(
                        containsString("aria-label=\"Unassigned: 1 task\""),
                        containsString(">Unassigned</span>"),
                        containsString(">Ana (you)</span>"),
                        containsString("aria-label=\"Change who is on “Crear la API”\""),
                        containsString(">Add…</h6>"),
                        containsString(">Remove…</h6>"),
                        containsString(">Drop a task here</p>"),
                        not(containsString("Sin asignar")))));
    }

    @Test
    public void elCronogramaSaleEnIngles() throws Exception {
        // GIVEN
        // Una tarea sin asignar en progreso que ya debería estar acabada, otra sin fechas
        // y un hito con fecha límite
        LocalDate hoy = LocalDate.now();
        Long apiId = tarea(null, "Crear la API");
        tareaService.asignaFechas(apiId, hoy.minusDays(5), hoy.minusDays(1));
        tareaService.cambiaEstadoTarea(apiId, EstadoTareaEnum.IN_PROGRESS, anaId);
        tarea(anaId, "Pensar");
        hitoService.nuevoHito(equipoId, "Versión 1.0", null, hoy.plusDays(3));

        // WHEN, THEN
        // el cronograma sale en inglés
        String fechaHito = String.format("%02d/%02d/%d", hoy.plusDays(3).getDayOfMonth(),
                hoy.plusDays(3).getMonthValue(), hoy.plusDays(3).getYear());
        this.mockMvc.perform(get(equipo + "/cronograma").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Proyecto · Timeline</title>"),
                        containsString("aria-label=\"Filter the timeline\""),
                        containsString(">Group</label>"),
                        containsString(">No grouping</option>"),
                        containsString(">By assignee</option>"),
                        containsString(">By milestone</option>"),
                        containsString("aria-label=\"Timeline weeks\""),
                        containsString(">‹ Previous</a>"),
                        containsString(">Today</a>"),
                        containsString(">Next ›</a>"),
                        containsString(">Task</div>"),
                        containsString("title=\"Milestone Versión 1.0 due date: " + fechaHito + "\""),
                        containsString("aria-label=\"Crear la API: In progress, overdue\""),
                        containsString("title=\"In progress · overdue\""),
                        containsString(">No dates</h2>"))));

        // agrupando, los grupos sin responsable y sin hito también salen en inglés
        this.mockMvc.perform(get(equipo + "/cronograma").cookie(INGLES).param("agrupar", "responsable"))
                .andExpect(content().string(containsString(">Unassigned</h2>")));
        this.mockMvc.perform(get(equipo + "/cronograma").cookie(INGLES).param("agrupar", "hito"))
                .andExpect(content().string(containsString(">No milestone</h2>")));
    }

    @Test
    public void unCronogramaSinTareasConFechasSaleEnIngles() throws Exception {
        // WHEN, THEN
        // un equipo sin tareas con fechas lo dice en inglés
        this.mockMvc.perform(get(equipo + "/cronograma").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString(">0 tasks</p>"),
                        containsString("There are no tasks with dates."))));
    }

    @Test
    public void losHitosSalenEnIngles() throws Exception {
        // GIVEN
        // Un hito con fecha límite pasada y una tarea pendiente, y otro cerrado sin fecha
        Long retrasadoId = hitoService.nuevoHito(equipoId, "Versión 1.0", null, LocalDate.of(2020, 12, 20)).getId();
        tareaService.asignaHito(tarea(anaId, "Crear la API"), retrasadoId);
        Long cerradoId = hitoService.nuevoHito(equipoId, "Versión 0.1", null, null).getId();
        hitoService.cambiaCerrado(cerradoId, true);

        // WHEN, THEN
        // la página de hitos sale en inglés
        this.mockMvc.perform(get(equipo + "/hitos").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Proyecto · Milestones</title>"),
                        containsString(">2 milestones</p>"),
                        containsString(">New milestone</h2>"),
                        containsString(">Name</label>"),
                        containsString("placeholder=\"Version 1.0\""),
                        containsString(">Due date (optional)</label>"),
                        containsString(">Description (optional)</label>"),
                        containsString(">Create milestone</button>"),
                        containsString(">Closed</span>"),
                        containsString(">Overdue</span>"),
                        containsString(">Due date: 20/12/2020</span>"),
                        containsString(">No due date</span>"))))
                .andExpect(content().string(allOf(
                        containsString("title=\"Edit milestone\""),
                        containsString(">Close</button>"),
                        containsString(">Reopen</button>"),
                        containsString("data-confirmar=\"Delete the milestone? Its tasks are not deleted: they just lose their milestone.\""),
                        containsString("title=\"Delete milestone\""),
                        containsString("aria-label=\"Progress of Versión 1.0\""),
                        containsString(">0 of 1 done</span>"))));
    }

    @Test
    public void sinHitosYAlEditarUnoSaleEnIngles() throws Exception {
        // GIVEN
        // Un equipo sin hitos, y otro con un hito
        Long otroId = equipoService.crearEquipo("Otro", anaId).getId();
        Long hitoId = hitoService.nuevoHito(otroId, "Versión 1.0", null, null).getId();

        // WHEN, THEN
        // sin hitos se explica qué son, en inglés
        this.mockMvc.perform(get(equipo + "/hitos").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString(">0 milestones</p>"),
                        containsString("There are no milestones yet"))));
        // y el formulario para editar un hito también sale en inglés
        this.mockMvc.perform(get("/equipos/" + otroId + "/hitos/" + hitoId + "/editar").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Edit milestone</title>"),
                        containsString("<a href=\"/equipos/" + otroId + "/hitos\">Milestones</a>"),
                        containsString(">Edit milestone Versión 1.0</h1>"),
                        containsString(">Due date (optional)</label>"),
                        containsString(">Description (optional, in Markdown)</label>"),
                        containsString(">Save</button>"),
                        containsString(">Cancel</a>"))));
    }

    @Test
    public void elCalendarioDelEquipoSaleEnIngles() throws Exception {
        // WHEN, THEN
        // el título y el subtítulo del calendario del equipo salen en inglés
        this.mockMvc.perform(get(equipo + "/calendario").cookie(INGLES).param("mes", "2026-12"))
                .andExpect(content().string(allOf(
                        containsString("<h1>Team calendar</h1>"),
                        containsString("Tasks of team Proyecto"),
                        containsString(">December 2026</h2>"))));
    }

    @Test
    public void losAvisosDeLasTareasDelEquipoSalenEnIngles() throws Exception {
        // GIVEN
        // Un equipo con límite 1, una tarea en progreso y otra sin asignar
        equipoService.cambiaLimiteEnProgreso(equipoId, 1);
        Long apiId = tarea(anaId, "Crear la API");
        tareaService.cambiaEstadoTarea(apiId, EstadoTareaEnum.IN_PROGRESS, anaId);
        Long webId = tarea(null, "Crear la web");

        // WHEN, THEN
        // crear, editar, cogerse una tarea y pasarla a En progreso dan sus avisos en inglés
        this.mockMvc.perform(post(equipo + "/tareas/nueva").cookie(INGLES).param("titulo", "Probar"))
                .andExpect(flash().attribute("mensaje", "Task added to the team"));
        this.mockMvc.perform(post(equipo + "/tareas/nueva").cookie(INGLES).param("titulo", " "))
                .andExpect(model().attribute("error", "The task title cannot be empty"));
        this.mockMvc.perform(post(equipo + "/tareas/" + webId + "/editar").cookie(INGLES).param("titulo", "La web"))
                .andExpect(flash().attribute("mensaje", "Task updated"));
        this.mockMvc.perform(post(equipo + "/tareas/" + webId + "/editar").cookie(INGLES).param("titulo", ""))
                .andExpect(model().attribute("error", "The task title cannot be empty"));
        this.mockMvc.perform(post(equipo + "/tareas/" + webId + "/asignarme").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "You have taken the task"));
        this.mockMvc.perform(post(equipo + "/tareas/" + webId + "/estado").cookie(INGLES)
                        .param("estado", EstadoTareaEnum.IN_PROGRESS.name()))
                .andExpect(flash().attribute("aviso", "The team already has 2 tasks in progress (limit 1)"));
    }

    @Test
    public void deshacerElBorradoDeUnaTareaDelEquipoSaleEnIngles() throws Exception {
        // GIVEN
        // Una tarea del equipo borrada en esta sesión
        Long apiId = tarea(anaId, "Crear la API");
        MockHttpSession sesion = new MockHttpSession();
        this.mockMvc.perform(post(equipo + "/tareas/" + apiId + "/borrar").session(sesion).cookie(INGLES));

        // WHEN, THEN
        // al deshacerlo, y al no quedar nada que deshacer, los avisos salen en inglés
        this.mockMvc.perform(post(equipo + "/tareas/deshacer-borrado").session(sesion).cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Task “Crear la API” restored"));
        this.mockMvc.perform(post(equipo + "/tareas/deshacer-borrado").session(new MockHttpSession()).cookie(INGLES))
                .andExpect(flash().attribute("error", "There is no deleted task to restore"));
    }

    @Test
    public void losAvisosDelRepartoSalenEnIngles() throws Exception {
        // GIVEN
        // Una tarea de Ana
        Long apiId = tarea(anaId, "Crear la API");
        String tareaUrl = equipo + "/tareas/" + apiId;

        // WHEN, THEN
        // reasignar, añadir y quitar responsables, y deshacerlo, dan sus avisos en inglés
        this.mockMvc.perform(post(tareaUrl + "/responsable").cookie(INGLES)
                        .param("desde", anaId.toString()).param("usuarioId", beaId.toString()))
                .andExpect(flash().attribute("mensaje", "“Crear la API” assigned to Bea"));
        this.mockMvc.perform(post(tareaUrl + "/responsables/anadir").cookie(INGLES).param("usuarioId", anaId.toString()))
                .andExpect(flash().attribute("mensaje", "Ana is also on “Crear la API”"));
        this.mockMvc.perform(post(tareaUrl + "/responsables/quitar").cookie(INGLES).param("usuarioId", beaId.toString()))
                .andExpect(flash().attribute("mensaje", "Bea is no longer on “Crear la API”"));
        this.mockMvc.perform(post(tareaUrl + "/responsable").cookie(INGLES)
                        .param("desde", anaId.toString()).param("usuarioId", ""))
                .andExpect(flash().attribute("mensaje", "“Crear la API” is now unassigned"));
        this.mockMvc.perform(post(tareaUrl + "/responsables").cookie(INGLES).param("usuarioIds", anaId.toString()))
                .andExpect(flash().attribute("mensaje", "The change to “Crear la API” has been undone"));
        this.mockMvc.perform(post(tareaUrl + "/responsable").cookie(INGLES)
                        .param("desde", "").param("usuarioId", anaId.toString()))
                .andExpect(flash().attribute("error",
                        "The task could not be reassigned: that member is already on the task"));
    }

    @Test
    public void losAvisosDelTableroSalenEnIngles() throws Exception {
        // GIVEN
        // Un equipo con límite 1, una tarea en progreso y dos por hacer
        equipoService.cambiaLimiteEnProgreso(equipoId, 1);
        Long apiId = tarea(anaId, "Crear la API");
        tareaService.cambiaEstadoTarea(apiId, EstadoTareaEnum.IN_PROGRESS, anaId);
        Long webId = tarea(anaId, "Crear la web");
        Long docId = tarea(anaId, "Documentar");
        String mover = equipo + "/tareas/" + webId + "/mover";

        // WHEN, THEN
        // cambiar de estado, de sitio, pasarse del límite y no poder moverla dan sus avisos en inglés
        this.mockMvc.perform(post(mover).cookie(INGLES).param("estado", EstadoTareaEnum.DONE.name()))
                .andExpect(flash().attribute("mensaje", "“Crear la web” moved to Done"));
        this.mockMvc.perform(post(mover).cookie(INGLES).param("estado", EstadoTareaEnum.IN_PROGRESS.name()))
                .andExpect(flash().attribute("aviso", "The team already has 2 tasks in progress (limit 1)"));
        this.mockMvc.perform(post(mover).cookie(INGLES).param("ordenar", "true").param("despuesDe", ""))
                .andExpect(flash().attribute("mensaje", "“Crear la web” changed position"));
        this.mockMvc.perform(post(mover).cookie(INGLES).param("ordenar", "true").param("despuesDe", docId.toString()))
                .andExpect(flash().attribute("error",
                        "The task could not be moved: Task " + docId + " is not in that board column"));
    }

    @Test
    public void losAvisosDeLosHitosSalenEnIngles() throws Exception {
        // GIVEN
        // Un hito del equipo
        Long hitoId = hitoService.nuevoHito(equipoId, "Versión 1.0", null, null).getId();
        String hito = equipo + "/hitos/" + hitoId;

        // WHEN, THEN
        // crear, editar, cerrar, reabrir y borrar un hito dan sus avisos en inglés, y también los errores
        this.mockMvc.perform(post(equipo + "/hitos/nuevo").cookie(INGLES).param("nombre", "Versión 2.0"))
                .andExpect(flash().attribute("mensaje", "Milestone “Versión 2.0” created"));
        this.mockMvc.perform(post(equipo + "/hitos/nuevo").cookie(INGLES).param("nombre", " "))
                .andExpect(flash().attribute("error", "The milestone name cannot be empty"));
        this.mockMvc.perform(post(hito + "/editar").cookie(INGLES).param("nombre", "Versión 1.1"))
                .andExpect(flash().attribute("mensaje", "Milestone updated"));
        this.mockMvc.perform(post(hito + "/editar").cookie(INGLES).param("nombre", ""))
                .andExpect(flash().attribute("error", "The milestone name cannot be empty"));
        this.mockMvc.perform(post(hito + "/cerrado").cookie(INGLES).param("cerrado", "true"))
                .andExpect(flash().attribute("mensaje", "Milestone “Versión 1.1” closed"));
        this.mockMvc.perform(post(hito + "/cerrado").cookie(INGLES).param("cerrado", "false"))
                .andExpect(flash().attribute("mensaje", "Milestone “Versión 1.1” reopened"));
        this.mockMvc.perform(post(hito + "/borrar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Milestone “Versión 1.1” deleted; its tasks no longer have a milestone"));
    }

    @Test
    public void sinCookieElTrabajoEnEquipoSigueEnEspanyol() throws Exception {
        // GIVEN
        // Una tarea sin asignar
        Long apiId = tarea(null, "Crear la API");

        // WHEN, THEN
        // sin la cookie del idioma, las páginas y los avisos salen en español
        this.mockMvc.perform(get(equipo + "/estados"))
                .andExpect(content().string(allOf(
                        containsString("<title>Proyecto · Estados</title>"),
                        containsString("aria-label=\"Por hacer: 1 tarea\""))));
        this.mockMvc.perform(get(equipo + "/reparto"))
                .andExpect(content().string(containsString("aria-label=\"Sin asignar: 1 tarea\"")));
        this.mockMvc.perform(post(equipo + "/tareas/" + apiId + "/mover").param("estado", EstadoTareaEnum.DONE.name()))
                .andExpect(flash().attribute("mensaje", "«Crear la API» pasa a Hecha"));
        this.mockMvc.perform(post(equipo + "/hitos/nuevo").param("nombre", "Versión 1.0"))
                .andExpect(flash().attribute("mensaje", "Hito «Versión 1.0» creado"));
        this.mockMvc.perform(get(equipo + "/calendario"))
                .andExpect(content().string(containsString("<h1>Calendario del equipo</h1>")));
    }
}
