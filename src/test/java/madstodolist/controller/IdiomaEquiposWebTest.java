package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.RolEquipoService;
import madstodolist.service.SolicitudEquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import javax.servlet.http.Cookie;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;

// Equipos en inglés (cookie «idioma» = en): listado, detalle, formularios, miembros, roles y solicitudes
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaEquiposWebTest {

    private static final Cookie INGLES = new Cookie("idioma", "en");

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private RolEquipoService rolEquipoService;

    @Autowired
    private SolicitudEquipoService solicitudEquipoService;

    @Autowired
    private TareaService tareaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long anaId;
    private Long beaId;
    private Long carlaId;

    private Long registra(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private void logea(Long idUsuario) {
        when(managerUserSession.usuarioLogeado()).thenReturn(idUsuario);
    }

    @BeforeEach
    public void usuarios() {
        anaId = registra("ana@ua", "Ana");
        beaId = registra("bea@ua", "Bea");
        carlaId = registra("carla@ua", "Carla");
        logea(anaId);
    }

    @Test
    public void elListadoDeEquiposSaleEnIngles() throws Exception {
        // GIVEN
        // Un equipo de Ana y otro privado de Bea, al que Ana ha pedido entrar
        equipoService.crearEquipo("Proyecto", anaId);
        Long privadoId = equipoService.crearEquipo("Secreto", beaId, "clave").getId();
        solicitudEquipoService.solicitarAcceso(privadoId, anaId);

        // WHEN, THEN
        // el listado sale en inglés
        this.mockMvc.perform(get("/equipos").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Teams</title>"),
                        containsString(">Team list</h2>"),
                        containsString(">Create team</a>"),
                        containsString("<th>Name</th>"),
                        containsString("<th>Actions</th>"),
                        containsString(">Private</span>"),
                        containsString(">View members</a>"),
                        containsString(">Leave</button>"),
                        containsString(">Request sent</span>"),
                        not(containsString("Listado de equipos")))));
    }

    @Test
    public void elListadoDeUnAdministradorTraduceEditarYEliminar() throws Exception {
        // GIVEN
        // Un administrador de la aplicación y un equipo de Bea
        UsuarioData admin = new UsuarioData();
        admin.setEmail("admin@ua");
        admin.setPassword("123");
        admin.setAdmin(true);
        logea(usuarioService.registrar(admin).getId());
        equipoService.crearEquipo("Proyecto", beaId);

        // WHEN, THEN
        // los botones de editar y eliminar y la confirmación salen en inglés
        this.mockMvc.perform(get("/equipos").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("title=\"Edit team\""),
                        containsString("title=\"Delete team\""),
                        containsString("data-confirmar=\"Are you sure you want to delete the team?\""),
                        containsString(">Join</button>"))));
    }

    @Test
    public void elDetalleDelEquipoParaSuLiderSaleEnIngles() throws Exception {
        // GIVEN
        // Un equipo privado de Ana con Bea, el rol Frontend sin nadie, una solicitud de Carla
        // y una tarea sin asignar
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId, "clave").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, beaId);
        rolEquipoService.crearRol(equipoId, "Frontend");
        solicitudEquipoService.solicitarAcceso(equipoId, carlaId);
        tareaService.nuevaTareaEquipo(equipoId, (Long) null, "Diseñar la base de datos");

        // WHEN, THEN
        // la página del equipo sale en inglés
        this.mockMvc.perform(get("/equipos/" + equipoId).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Team</title>"),
                        containsString(">Team Proyecto</h2>"),
                        containsString(" Edit team</a>"),
                        containsString(">Members</h4>"),
                        containsString(">+ New role</a>"),
                        containsString(">+ New task</a>"),
                        containsString("aria-label=\"Filter team tasks\""),
                        containsString(">Team categories</a>"),
                        containsString(">Tasks</th>"),
                        containsString(">(you)</span>"),
                        containsString(">Leader</span>"),
                        containsString(">No tasks</span>"),
                        containsString(">Make leader</button>"),
                        containsString("data-confirmar=\"Hand over leadership? You will no longer be the team leader.\""),
                        containsString(">Remove</button>"),
                        containsString(">Join requests"),
                        containsString(">Accept</button>"),
                        containsString(">Reject</button>"))))
                .andExpect(content().string(allOf(
                        containsString("Team roles"),
                        containsString(">Assign to…</option>"),
                        containsString(">Assign</button>"),
                        containsString("title=\"Edit role\""),
                        containsString("data-confirmar=\"Delete the role? Members who have it will lose it.\""),
                        containsString("Not assigned to anyone yet."),
                        containsString("Unassigned tasks"),
                        containsString(">Take it</button>"),
                        containsString("Back to the list</a>"),
                        containsString(">Leave team</button>"),
                        containsString(" Delete team</button>"),
                        not(containsString("Miembros")),
                        not(containsString("Roles del equipo")))));
    }

    @Test
    public void elDetalleSinRolesNiTareasSinAsignarSaleEnIngles() throws Exception {
        // GIVEN
        // Un equipo de Ana sin roles ni tareas
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();

        // WHEN, THEN
        // los textos de «no hay» salen en inglés, también con un filtro de estado
        this.mockMvc.perform(get("/equipos/" + equipoId).cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("This team has no roles yet."),
                        containsString("No tasks waiting to be assigned."))));
        this.mockMvc.perform(get("/equipos/" + equipoId).cookie(INGLES).param("estado", EstadoTareaEnum.DONE.name()))
                .andExpect(content().string(containsString("No unassigned tasks in status “Done”.")));
    }

    @Test
    public void elDetalleParaQuienNoEsMiembroSaleEnIngles() throws Exception {
        // GIVEN
        // Un equipo público de Bea y otro privado al que Ana ha pedido entrar
        Long publicoId = equipoService.crearEquipo("Abierto", beaId).getId();
        Long privadoId = equipoService.crearEquipo("Secreto", beaId, "clave").getId();
        solicitudEquipoService.solicitarAcceso(privadoId, anaId);

        // WHEN, THEN
        // Ana ve el botón para unirse o que su solicitud está enviada
        this.mockMvc.perform(get("/equipos/" + publicoId).cookie(INGLES))
                .andExpect(content().string(containsString(">Join team</button>")));
        this.mockMvc.perform(get("/equipos/" + privadoId).cookie(INGLES))
                .andExpect(content().string(containsString(">Request sent</span>")));
    }

    @Test
    public void losFormulariosDeEquipoSalenEnIngles() throws Exception {
        // GIVEN
        // Un equipo de Ana
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();

        // WHEN, THEN
        // el formulario de nuevo equipo sale en inglés
        this.mockMvc.perform(get("/equipos/nuevo").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>New team</title>"),
                        containsString(">Team name:</label>"),
                        containsString(">Team access:</label>"),
                        containsString("anyone can join"),
                        containsString("a password is needed"),
                        containsString(">Team password:</label>"),
                        containsString(">Create team</button>"),
                        containsString(">Cancel</a>"))));

        // y también el de editarlo
        this.mockMvc.perform(get("/equipos/" + equipoId + "/editar").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Edit team</title>"),
                        containsString("Leave it blank to keep the current password."),
                        containsString(">In-progress task limit:</label>"),
                        containsString("<em>In progress</em>"),
                        containsString("Leave it blank for no limit."),
                        containsString(">Save changes</button>"))));
    }

    @Test
    public void laConfirmacionDeEliminarUnEquipoSaleEnIngles() throws Exception {
        // GIVEN
        // Un equipo de Ana con una tarea y otro con dos
        Long unaId = equipoService.crearEquipo("Uno", anaId).getId();
        tareaService.nuevaTareaEquipo(unaId, (Long) null, "Tarea 1");
        Long dosId = equipoService.crearEquipo("Dos", anaId).getId();
        tareaService.nuevaTareaEquipo(dosId, (Long) null, "Tarea 1");
        tareaService.nuevaTareaEquipo(dosId, (Long) null, "Tarea 2");

        // WHEN, THEN
        // el aviso sale en inglés, en singular y en plural
        this.mockMvc.perform(get("/equipos/" + unaId + "/eliminar").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Delete team</title>"),
                        containsString(">Delete the team Uno</h2>"),
                        containsString("Warning:"),
                        containsString("the team Uno has 1 task."),
                        containsString("all its tasks will be deleted too"),
                        containsString(">Delete team and its tasks</button>"))));
        this.mockMvc.perform(get("/equipos/" + dosId + "/eliminar").cookie(INGLES))
                .andExpect(content().string(containsString("the team Dos has 2 tasks.")));
    }

    @Test
    public void elFormularioParaUnirseSaleEnIngles() throws Exception {
        // GIVEN
        // Un equipo privado de Bea
        Long equipoId = equipoService.crearEquipo("Secreto", beaId, "clave").getId();

        // WHEN, THEN
        // el formulario con la contraseña sale en inglés
        this.mockMvc.perform(get("/equipos/" + equipoId + "/unirse").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Join team</title>"),
                        containsString(">Join Secreto</h2>"),
                        containsString("This team is private. Ask its leader for the password."),
                        containsString(">Join</button>"),
                        containsString("Don&#39;t have it? Ask the leader to let you in."),
                        containsString(">Request access</button>"))));
    }

    @Test
    public void losFormulariosDeRolesSalenEnIngles() throws Exception {
        // GIVEN
        // Un equipo de Ana con el rol Frontend
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();
        Long rolId = rolEquipoService.crearRol(equipoId, "Frontend").getId();

        // WHEN, THEN
        // el formulario de nuevo rol sale en inglés
        this.mockMvc.perform(get("/equipos/" + equipoId + "/roles/nuevo").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>New role</title>"),
                        containsString(">Team Proyecto</p>"),
                        containsString(">Role details</strong>"),
                        containsString(">What is the role called?</label>"),
                        containsString("placeholder=\"e.g. Designer\""),
                        containsString(">Create role</button>"),
                        containsString(">← Back to the team</a>"))));

        // y también el de editarlo
        this.mockMvc.perform(get("/equipos/" + equipoId + "/roles/" + rolId + "/editar").cookie(INGLES))
                .andExpect(content().string(allOf(
                        containsString("<title>Edit role</title>"),
                        containsString("It can&#39;t be repeated within the team."),
                        containsString(">Save changes</button>"))));
    }

    @Test
    public void losMensajesDeEquiposSalenEnIngles() throws Exception {
        // GIVEN
        // Un equipo de Ana con Bea, y un equipo público de Carla
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, beaId);
        Long deCarlaId = equipoService.crearEquipo("De Carla", carlaId).getId();

        // WHEN, THEN
        // crear, unirse, salir, editar, ceder el liderazgo, expulsar y eliminar dan su mensaje en inglés
        this.mockMvc.perform(post("/equipos/nuevo").cookie(INGLES).param("nombre", "Nuevo"))
                .andExpect(flash().attribute("mensaje", "Team created"));
        this.mockMvc.perform(post("/equipos/" + deCarlaId + "/unirse").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "You have joined the team"));
        this.mockMvc.perform(post("/equipos/" + deCarlaId + "/salir").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "You have left the team"));
        this.mockMvc.perform(post("/equipos/" + equipoId + "/editar").cookie(INGLES)
                        .param("nombre", "Proyecto 2").param("privado", "false"))
                .andExpect(flash().attribute("mensaje", "Team updated"));
        Long otroId = equipoService.crearEquipo("Otro", anaId).getId();
        equipoService.añadirUsuarioAEquipo(otroId, beaId);
        this.mockMvc.perform(post("/equipos/" + otroId + "/miembros/" + beaId + "/expulsar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Member removed from the team"));
        this.mockMvc.perform(post("/equipos/" + otroId + "/eliminar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Team deleted"));
        this.mockMvc.perform(post("/equipos/" + equipoId + "/miembros/" + beaId + "/lider").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Leadership handed over"));
    }

    @Test
    public void losMensajesDeRolesYSolicitudesSalenEnIngles() throws Exception {
        // GIVEN
        // Un equipo privado de Ana con Bea y el rol Frontend, y solicitudes de Carla
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId, "clave").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, beaId);
        Long rolId = rolEquipoService.crearRol(equipoId, "Frontend").getId();

        // WHEN, THEN
        // asignar, quitar, renombrar y borrar un rol dan su mensaje en inglés
        String rol = "/equipos/" + equipoId + "/roles/" + rolId;
        this.mockMvc.perform(post(rol + "/asignar").cookie(INGLES).param("usuarioId", beaId.toString()))
                .andExpect(flash().attribute("mensaje", "Role assigned"));
        this.mockMvc.perform(post(rol + "/quitar").cookie(INGLES).param("usuarioId", beaId.toString()))
                .andExpect(flash().attribute("mensaje", "Role removed"));
        this.mockMvc.perform(post(rol + "/renombrar").cookie(INGLES).param("nombre", "Backend"))
                .andExpect(flash().attribute("mensaje", "Role updated"));
        this.mockMvc.perform(post(rol + "/editar").cookie(INGLES).param("nombre", "Diseño"))
                .andExpect(flash().attribute("mensaje", "Role updated"));
        this.mockMvc.perform(post(rol + "/borrar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Role deleted"));

        // y también pedir entrar, aceptar y rechazar una solicitud
        logea(carlaId);
        this.mockMvc.perform(post("/equipos/" + equipoId + "/solicitar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Request sent to the team leader"));
        logea(anaId);
        Long aceptadaId = solicitudEquipoService.solicitudesPendientes(equipoId).get(0).getId();
        this.mockMvc.perform(post("/equipos/" + equipoId + "/solicitudes/" + aceptadaId + "/aceptar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Request accepted: they are now a team member"));
        Long rechazadaId = solicitudEquipoService.solicitarAcceso(
                equipoService.crearEquipo("Otro", anaId, "clave").getId(), beaId).getId();
        Long otroId = solicitudEquipoService.equipoDeSolicitud(rechazadaId);
        this.mockMvc.perform(post("/equipos/" + otroId + "/solicitudes/" + rechazadaId + "/rechazar").cookie(INGLES))
                .andExpect(flash().attribute("mensaje", "Request rejected"));
    }

    @Test
    public void losErroresDelServicioSalenEnIngles() throws Exception {
        // GIVEN
        // Un equipo privado de Bea, otro de Ana con el rol Frontend y un equipo privado de Carla
        // al que Ana ya ha pedido entrar
        Long privadoId = equipoService.crearEquipo("Secreto", beaId, "clave").getId();
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();
        rolEquipoService.crearRol(equipoId, "Frontend");
        Long deCarlaId = equipoService.crearEquipo("De Carla", carlaId, "clave").getId();
        solicitudEquipoService.solicitarAcceso(deCarlaId, anaId);

        // WHEN, THEN
        // los errores que vienen de los servicios se muestran en inglés
        this.mockMvc.perform(post("/equipos/nuevo").cookie(INGLES).param("nombre", " "))
                .andExpect(model().attribute("error", "The team name can't be empty"));
        this.mockMvc.perform(post("/equipos/nuevo").cookie(INGLES).param("nombre", "Nuevo")
                        .param("privado", "true").param("password", " "))
                .andExpect(model().attribute("error", "A private team needs a password"));
        this.mockMvc.perform(post("/equipos/" + equipoId + "/editar").cookie(INGLES)
                        .param("nombre", "Proyecto").param("privado", "false").param("limiteEnProgreso", "0"))
                .andExpect(model().attribute("error", "The in-progress task limit must be at least 1"));
        this.mockMvc.perform(post("/equipos/" + privadoId + "/unirse").cookie(INGLES).param("password", "mala"))
                .andExpect(flash().attribute("error", "Wrong password"));
        this.mockMvc.perform(post("/equipos/" + equipoId + "/salir").cookie(INGLES))
                .andExpect(flash().attribute("error",
                        "The leader can't leave the team without handing over the leadership first"));
        this.mockMvc.perform(post("/equipos/" + equipoId + "/roles/nuevo").cookie(INGLES).param("nombre", "frontend"))
                .andExpect(flash().attribute("error",
                        "Team " + equipoId + " already has a role called frontend"));
        this.mockMvc.perform(post("/equipos/" + deCarlaId + "/solicitar").cookie(INGLES))
                .andExpect(flash().attribute("error", "You already have a pending request for this team"));
    }

    @Test
    public void sinCookieLosMensajesSiguenEnEspanyol() throws Exception {
        // GIVEN
        // Un equipo privado de Bea
        Long privadoId = equipoService.crearEquipo("Secreto", beaId, "clave").getId();

        // WHEN, THEN
        // sin la cookie del idioma, los mensajes y errores salen en español
        this.mockMvc.perform(post("/equipos/nuevo").param("nombre", "Nuevo"))
                .andExpect(flash().attribute("mensaje", "Equipo creado correctamente"));
        this.mockMvc.perform(post("/equipos/" + privadoId + "/unirse").param("password", "mala"))
                .andExpect(flash().attribute("error", "Contraseña incorrecta"));
        this.mockMvc.perform(get("/equipos"))
                .andExpect(content().string(allOf(
                        containsString(">Listado de equipos</h2>"),
                        containsString(">Crear equipo</a>"))));
    }
}
