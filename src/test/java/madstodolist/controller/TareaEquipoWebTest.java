package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import madstodolist.service.CategoriaService;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;

import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.Set;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Tests web del issue "Añadir tareas al equipo"
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class TareaEquipoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private TareaService tareaService;

    @Autowired
    private CategoriaService categoriaService;

    @MockBean
    private ManagerUserSession managerUserSession;

    Long addUsuarioBD(String email, String nombre) {

        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void detalleEquipoMuestraLasTareasDelEquipoAUnMiembro() throws Exception {

        // Un equipo con una tarea asignada y un miembro logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        //La vista muestra la tarea, su responsable y el botón de nueva tarea
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Cortar la cebolla"),
                        containsString("Ana García"),
                        containsString("Nueva tarea"))));
    }

    @Test
    public void detalleEquipoMuestraLasTareasSinAsignar() throws Exception {

        //Un equipo con una tarea sin responsable y un miembro logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        //La tarea aparece en el apartado de tareas sin asignar
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Tareas sin asignar"),
                        containsString("Limpiar los platos"),
                        containsString("Cogerla"))));
    }

    @Test
    public void detalleEquipoNoMuestraLasTareasAQuienNoEsMiembro() throws Exception {

        //Un equipo con tareas y un usuario logeado que no es miembro
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long pedroId = addUsuarioBD("pedro.lopez@gmail.com", "Pedro López");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla");
        when(managerUserSession.usuarioLogeado()).thenReturn(pedroId);

        //No ve ni las tareas ni el apartado de sin asignar
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("Cortar la cebolla")),
                        not(containsString("Tareas sin asignar")))));
    }

    @Test
    public void formNuevaTareaEquipoDevuelve401AQuienNoEsMiembro() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long pedroId = addUsuarioBD("pedro.lopez@gmail.com", "Pedro López");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(pedroId);

        this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/nueva"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void formNuevaTareaEquipoDevuelve404SiElEquipoNoExiste() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(get("/equipos/999/tareas/nueva"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void nuevaTareaEquipoConResponsableLaCreaYRedirige() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long pedroId = addUsuarioBD("pedro.lopez@gmail.com", "Pedro López");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, pedroId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);


        //Ana crea una tarea y se la asigna a Pedro
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Limpiar los platos")
                        .param("responsableIds", pedroId.toString()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));

        //La tarea existe en el equipo con Pedro como responsable
        assertThat(tareaService.allTareasEquipo(equipoId)).hasSize(1);
        assertThat(tareaService.allTareasEquipo(equipoId).get(0).getResponsableIds()).containsExactly(pedroId);
    }

    @Test
    public void nuevaTareaEquipoSinResponsableLaDejaSinAsignar() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Sacar la basura")
                        .param("responsableIds", ""))
                .andExpect(status().is3xxRedirection());

        assertThat(tareaService.allTareasEquipo(equipoId).get(0).getResponsableIds()).isEmpty();
    }

    @Test
    public void asignarmeTareaEquipoAsignaLaTareaAlUsuarioLogeado() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/asignarme"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));


        assertThat(tareaService.findById(tareaId).getResponsableIds()).containsExactly(anaId);
    }

    @Test
    public void borrarTareaDeEquipoLaEliminaDeLaBaseDeDatos() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/borrar"))
                .andExpect(status().is3xxRedirection());

        // La tarea ya no existe
        assertThat(tareaService.findById(tareaId)).isNull();
        assertThat(tareaService.allTareasEquipo(equipoId)).isEmpty();
    }

    @Test
    public void borrarTareaDeOtroEquipoDevuelve404() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipo1 = equipoService.crearEquipo("Piso compartido").getId();
        Long equipo2 = equipoService.crearEquipo("Trabajo").getId();
        equipoService.añadirUsuarioAEquipo(equipo1, anaId);
        equipoService.añadirUsuarioAEquipo(equipo2, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipo1, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // Intentar borrarla desde el equipo 2 da 404
        this.mockMvc.perform(post("/equipos/" + equipo2 + "/tareas/" + tareaId + "/borrar"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void lasTareasDeEquipoNoAparecenEnElListadoPersonal() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaUsuario(anaId, "Renovar el DNI");
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        //El listado personal solo muestra la tarea personal
        this.mockMvc.perform(get("/usuarios/" + anaId + "/tareas"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Renovar el DNI"),
                        not(containsString("Cortar la cebolla")))));
    }

    @Test
    public void destacarTareaEquipoLaMarcaYRedirigeAlEquipo() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));
        assertThat(tareaService.findById(tareaId).isDestacada()).isTrue();

        // Conserva los filtros al volver
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/destacada")
                        .param("destacada", "false")
                        .param("destacadas", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?destacadas=true"));
        assertThat(tareaService.findById(tareaId).isDestacada()).isFalse();
    }

    @Test
    public void destacarTareaEquipoDevuelve401AQuienNoEsMiembro() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true"))
                .andExpect(status().isUnauthorized());
        assertThat(tareaService.findById(tareaId).isDestacada()).isFalse();
    }

    @Test
    public void destacarTareaDeOtroEquipoDevuelve404() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipo1 = equipoService.crearEquipo("Piso compartido").getId();
        Long equipo2 = equipoService.crearEquipo("Trabajo").getId();
        equipoService.añadirUsuarioAEquipo(equipo1, anaId);
        equipoService.añadirUsuarioAEquipo(equipo2, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipo1, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipo2 + "/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void detalleEquipoMuestraLaEstrellaYFiltraLasDestacadas() throws Exception {

        // Un equipo con una tarea asignada destacada y otra sin asignar sin destacar
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long cebolla = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos");
        tareaService.cambiaDestacada(cebolla, true);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // Sin filtro: las dos, con su estrella, y la casilla del filtro
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Quitar de destacadas"),
                        containsString("Destacar tarea"),
                        containsString("Solo destacadas"),
                        containsString("Limpiar los platos"))));

        // Con el filtro: solo la destacada
        this.mockMvc.perform(get("/equipos/" + equipoId).param("destacadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Cortar la cebolla"),
                        not(containsString("Limpiar los platos")))));
    }

    @Test
    public void detalleEquipoOcultaLasCompletadasSalvoQueSePidanVer() throws Exception {

        // Un equipo con una tarea hecha y otra pendiente
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long cebolla = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos");
        tareaService.cambiaEstadoTarea(cebolla, EstadoTareaEnum.DONE);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // Por defecto solo la pendiente, y la casilla para ver las completadas
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("Cortar la cebolla")),
                        containsString("Limpiar los platos"),
                        containsString("Mostrar completadas"))));

        // Marcando la casilla, las dos
        this.mockMvc.perform(get("/equipos/" + equipoId).param("completadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Cortar la cebolla"),
                        containsString("Limpiar los platos"))));

        // Destacar conserva el filtro al volver
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + cebolla + "/destacada")
                        .param("destacada", "true")
                        .param("completadas", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?completadas=true"));
    }

    @Test
    public void borrarTareaDeEquipoSePuedeDeshacerSoloDesdeEseEquipo() throws Exception {

        // Ana es miembro de dos equipos y borra una tarea del primero
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipo1 = equipoService.crearEquipo("Piso compartido").getId();
        Long equipo2 = equipoService.crearEquipo("Trabajo").getId();
        equipoService.añadirUsuarioAEquipo(equipo1, anaId);
        equipoService.añadirUsuarioAEquipo(equipo2, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipo1, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
        MockHttpSession sesion = new MockHttpSession();

        MvcResult borrado = this.mockMvc.perform(post("/equipos/" + equipo1 + "/tareas/" + tareaId + "/borrar")
                        .session(sesion).param("destacadas", "true"))
                .andExpect(redirectedUrl("/equipos/" + equipo1 + "?destacadas=true"))
                .andExpect(flash().attribute("tareaBorrada", "Cortar la cebolla"))
                .andReturn();

        // El detalle muestra el aviso para deshacer
        this.mockMvc.perform(get("/equipos/" + equipo1).session(sesion).flashAttrs(borrado.getFlashMap()))
                .andExpect(content().string(allOf(
                        containsString("Tarea «Cortar la cebolla» borrada"),
                        containsString("action=\"/equipos/" + equipo1 + "/tareas/deshacer-borrado\""))));

        // Desde el otro equipo y desde el listado personal no se recupera
        this.mockMvc.perform(post("/equipos/" + equipo2 + "/tareas/deshacer-borrado").session(sesion))
                .andExpect(flash().attribute("error", "No hay ninguna tarea borrada que recuperar"));
        this.mockMvc.perform(post("/usuarios/" + anaId + "/tareas/deshacer-borrado").session(sesion))
                .andExpect(flash().attribute("error", "No hay ninguna tarea borrada que recuperar"));

        // Desde su equipo sí, con su responsable
        this.mockMvc.perform(post("/equipos/" + equipo1 + "/tareas/deshacer-borrado").session(sesion))
                .andExpect(redirectedUrl("/equipos/" + equipo1))
                .andExpect(flash().attribute("mensaje", "Tarea «Cortar la cebolla» recuperada"));
        assertThat(tareaService.allTareasEquipo(equipo1)).singleElement()
                .extracting(TareaData::getResponsableIds).isEqualTo(List.of(anaId));
    }

    @Test
    public void deshacerBorradoEnEquipoDevuelve401AQuienNoEsMiembro() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/deshacer-borrado"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void cambiarEstadoTareaEquipoGuardaYRedirigeAlEquipo() throws Exception {

        // Una tarea asignada a Luis; quien la cambia es Ana, que no es la responsable
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long luisId = addUsuarioBD("luis.perez@gmail.com", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, luisId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado")
                        .param("estado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
    }

    @Test
    public void cambiarEstadoTareaEquipoSinAsignarConservaFiltros() throws Exception {

        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE")
                        .param("destacadas", "true")
                        .param("completadas", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?destacadas=true&completadas=true"));
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void cambiarEstadoTareaEquipoDevuelve401ANoMiembro() throws Exception {

        // Ana está registrada y logeada, pero no pertenece al equipo
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE"))
                .andExpect(status().isUnauthorized());
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.TODO);
    }

    @Test
    public void cambiarEstadoTareaDeOtroEquipoDevuelve404() throws Exception {

        // Ana es miembro de los dos equipos, pero la tarea es del primero y la pide por el segundo
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipo1 = equipoService.crearEquipo("Piso compartido").getId();
        Long equipo2 = equipoService.crearEquipo("Trabajo").getId();
        equipoService.añadirUsuarioAEquipo(equipo1, anaId);
        equipoService.añadirUsuarioAEquipo(equipo2, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipo1, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipo2 + "/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE"))
                .andExpect(status().isNotFound());
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.TODO);
    }

    @Test
    public void detalleEquipoMuestraSelectorDeEstadoEnTareasAsignadas() throws Exception {

        // Una tarea asignada a Ana y en progreso
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // El selector envía el cambio al endpoint de la tarea y ofrece los tres estados en español
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado"),
                        containsString("Por hacer"),
                        containsString("En progreso"),
                        containsString("Hecha"))));
    }

    @Test
    public void detalleEquipoMuestraSelectorDeEstadoEnTareasSinAsignar() throws Exception {

        // Una tarea sin asignar y en progreso, sin ninguna tarea asignada a un miembro
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // El selector de la tarea sin asignar envía el cambio al endpoint de la tarea
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Sacar la basura"),
                        containsString("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado"))));
    }

    @Test
    public void detalleEquipoFiltraTareasPorEstado() throws Exception {
        // GIVEN un equipo con una tarea asignada en progreso y otra sin asignar por hacer
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long cebolla = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaEstadoTarea(cebolla, EstadoTareaEnum.IN_PROGRESS);
        tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se pide la ficha filtrada por En progreso
        // THEN solo sale la tarea en progreso
        this.mockMvc.perform(get("/equipos/" + equipoId)
                        .param("estado", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Cortar la cebolla"),
                        not(containsString("Sacar la basura")))));
    }

    @Test
    public void detalleEquipoMuestraDesplegableDeEstadoConEstadoElegido() throws Exception {
        // GIVEN un equipo con una tarea en progreso
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long cebolla = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaEstadoTarea(cebolla, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se pide la ficha filtrada por En progreso
        String html = this.mockMvc.perform(get("/equipos/" + equipoId)
                        .param("estado", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN hay un desplegable de estado (distinto de los selectores de cada tarea)
        // con la opción de todos los estados y con En progreso elegido
        assertThat(html).contains("id=\"filtroEstado\"");
        String filtro = html.substring(html.indexOf("id=\"filtroEstado\""));
        filtro = filtro.substring(0, filtro.indexOf("</select>"));
        assertThat(filtro).contains("<option value=\"\">Todos los estados</option>");
        assertThat(filtro).contains("<option value=\"IN_PROGRESS\" selected=\"selected\">En progreso</option>");
    }

    @Test
    public void cambiarEstadoDeTareaEquipoConservaElFiltroDeEstado() throws Exception {
        // GIVEN la ficha del equipo filtrada por En progreso, con una tarea en progreso
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se pasa a Hecha desde esa ficha; el filtro viaja como filtroEstado
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE")
                        .param("filtroEstado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
        // THEN vuelve a la ficha con el mismo filtro de estado
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?estado=IN_PROGRESS"));
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void destacarTareaEquipoConservaElFiltroDeEstado() throws Exception {
        // GIVEN la ficha del equipo filtrada por En progreso, con una tarea en progreso
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se destaca la tarea desde esa ficha
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true")
                        .param("filtroEstado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
        // THEN vuelve a la ficha con el mismo filtro de estado
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?estado=IN_PROGRESS"));
        assertThat(tareaService.findById(tareaId).isDestacada()).isTrue();
    }

    @Test
    public void borrarTareaEquipoConservaElFiltroDeEstado() throws Exception {
        // GIVEN la ficha del equipo filtrada por En progreso, con una tarea en progreso
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
        MockHttpSession sesion = new MockHttpSession();

        // WHEN se borra la tarea desde esa ficha
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/borrar").session(sesion)
                        .param("filtroEstado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
        // THEN vuelve a la ficha con el mismo filtro de estado
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?estado=IN_PROGRESS"));
        assertThat(tareaService.findById(tareaId)).isNull();
    }

    @Test
    public void deshacerBorradoTareaEquipoConservaElFiltroDeEstado() throws Exception {
        // GIVEN una tarea en progreso borrada desde la ficha del equipo filtrada por En progreso
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
        MockHttpSession sesion = new MockHttpSession();
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/borrar").session(sesion)
                .param("filtroEstado", "IN_PROGRESS"));

        // WHEN se deshace el borrado desde esa ficha
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/deshacer-borrado").session(sesion)
                        .param("filtroEstado", "IN_PROGRESS"))
                .andExpect(status().is3xxRedirection())
        // THEN vuelve a la ficha con el mismo filtro de estado y la tarea recuperada
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?estado=IN_PROGRESS"))
                .andExpect(flash().attribute("mensaje", "Tarea «Cortar la cebolla» recuperada"));
    }

    @Test
    public void detalleEquipoFiltradoPorEstadoEnviaElFiltroEnLosFormulariosDeCadaTarea() throws Exception {
        // GIVEN un equipo con una tarea en progreso
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se pide la ficha filtrada por En progreso
        String html = this.mockMvc.perform(get("/equipos/" + equipoId)
                        .param("estado", "IN_PROGRESS"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN el formulario del selector de estado de la tarea lleva el filtro como filtroEstado
        String selector = html.substring(html.indexOf("action=\"/equipos/" + equipoId + "/tareas/" + tareaId + "/estado\""));
        selector = selector.substring(0, selector.indexOf("</form>"));
        assertThat(selector).contains("name=\"filtroEstado\" value=\"IN_PROGRESS\"");
        // y también el de la estrella
        String estrella = html.substring(html.indexOf("name=\"destacada\""));
        estrella = estrella.substring(0, estrella.indexOf("</form>"));
        assertThat(estrella).contains("name=\"filtroEstado\" value=\"IN_PROGRESS\"");
    }

    @Test
    public void detalleEquipoFiltradoPorUnEstadoSinTareasSinAsignarMuestraUnMensajeConEseEstado() throws Exception {
        // GIVEN un equipo con una tarea sin asignar por hacer y ninguna hecha
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se filtra la ficha por Hecha
        // THEN el bloque de tareas sin asignar dice que no hay ninguna en ese estado
        this.mockMvc.perform(get("/equipos/" + equipoId)
                        .param("estado", "DONE"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("No hay tareas sin asignar en estado «Hecha»."),
                        not(containsString("No hay tareas pendientes de asignar.")))));
    }

    //
    // Prioridad de las tareas de equipo
    //

    @Test
    public void formNuevaTareaEquipoMuestraLasPrioridadesConMediaSeleccionada() throws Exception {

        // GIVEN
        // Un equipo con un miembro logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN
        // el formulario de nueva tarea tiene el selector de prioridad con MEDIA seleccionada.
        this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("name=\"prioridad\""),
                        containsString("<option value=\"BAJA\">Baja</option>"),
                        containsString("<option value=\"MEDIA\" selected=\"selected\">Media</option>"),
                        containsString("<option value=\"ALTA\">Alta</option>"))));
    }

    @Test
    public void nuevaTareaEquipoConPrioridadLaGuarda() throws Exception {

        // GIVEN
        // Un equipo con un miembro logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        // se crea una tarea del equipo con prioridad ALTA,
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Pagar la luz")
                        .param("prioridad", "ALTA"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));

        // THEN
        // la tarea queda guardada con esa prioridad.
        assertThat(tareaService.allTareasEquipo(equipoId))
                .extracting(TareaData::getPrioridad)
                .containsExactly(PrioridadTareaEnum.ALTA);
    }

    @Test
    public void formEditarTareaEquipoMuestraLaPrioridadActualSeleccionada() throws Exception {

        // GIVEN
        // Un equipo con una tarea de prioridad BAJA y un miembro logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaPrioridad(tareaId, PrioridadTareaEnum.BAJA);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN
        // el formulario de edición tiene el selector de prioridad con BAJA seleccionada.
        this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("name=\"prioridad\""),
                        containsString("<option value=\"BAJA\" selected=\"selected\">Baja</option>"),
                        containsString("<option value=\"MEDIA\">Media</option>"),
                        containsString("<option value=\"ALTA\">Alta</option>"))));
    }

    @Test
    public void editarTareaEquipoCambiaLaPrioridad() throws Exception {

        // GIVEN
        // Un equipo con una tarea con la prioridad por defecto y un miembro logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        // se edita la tarea eligiendo la prioridad ALTA,
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                        .param("titulo", "Cortar la cebolla")
                        .param("responsableIds", anaId.toString())
                        .param("prioridad", "ALTA"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));

        // THEN
        // la tarea queda guardada con la nueva prioridad.
        assertThat(tareaService.findById(tareaId).getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
    }

    @Test
    public void detalleEquipoMuestraLaPrioridadDeCadaTarea() throws Exception {

        // GIVEN
        // Un equipo con una tarea asignada de prioridad ALTA, otra sin asignar
        // de prioridad BAJA y un miembro logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long asignadaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        Long sinAsignarId = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();
        tareaService.asignaPrioridad(asignadaId, PrioridadTareaEnum.ALTA);
        tareaService.asignaPrioridad(sinAsignarId, PrioridadTareaEnum.BAJA);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN
        // las dos tareas muestran la etiqueta de su prioridad con su color.
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("style=\"background-color: " + PrioridadTareaEnum.ALTA.getHex() + "\">Alta</span>"),
                        containsString("style=\"background-color: " + PrioridadTareaEnum.BAJA.getHex() + "\">Baja</span>"))));
    }

    @Test
    public void tareaEquipoSinPrioridad() throws Exception {

        // GIVEN
        // Un equipo con una tarea de prioridad ALTA y un miembro logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaPrioridad(tareaId, PrioridadTareaEnum.ALTA);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        // se edita eligiendo «Sin prioridad» y se crea otra tarea sin prioridad,
        this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar"))
                .andExpect(content().string(containsString("<option value=\"\">Sin prioridad</option>")));
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                        .param("titulo", "Cortar la cebolla")
                        .param("responsableIds", anaId.toString())
                        .param("prioridad", ""))
                .andExpect(status().is3xxRedirection());
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Fregar")
                        .param("prioridad", ""))
                .andExpect(status().is3xxRedirection());

        // THEN
        // las dos quedan sin prioridad y el equipo se ve sin etiquetas de prioridad.
        assertThat(tareaService.allTareasEquipo(equipoId)).extracting(TareaData::getPrioridad)
                .containsOnlyNulls().hasSize(2);
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString(">Alta</span>"))));
    }

    //
    // Fechas de inicio y de fin de las tareas de equipo
    //

    @Test
    public void nuevaTareaEquipoConFechasLasGuarda() throws Exception {
        // GIVEN un miembro del equipo logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN crea una tarea del equipo con fecha de inicio y de fin
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Sacar la basura")
                        .param("fechaInicio", "2026-12-01")
                        .param("fechaFin", "2026-12-15"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));

        // THEN la tarea queda guardada con las dos fechas
        TareaData tarea = tareaService.allTareasEquipo(equipoId).get(0);
        assertThat(tarea.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tarea.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    public void nuevaTareaEquipoConFinAnteriorAlInicioNoSeCreaYAvisaDelError() throws Exception {
        // GIVEN un miembro del equipo logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN intenta crear una tarea con la fecha de fin anterior a la de inicio
        // THEN vuelve al formulario con el error, como el resto de errores de las tareas de equipo
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Sacar la basura")
                        .param("fechaInicio", "2026-12-15")
                        .param("fechaFin", "2026-12-01"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "/tareas/nueva"))
                .andExpect(flash().attribute("error", "La fecha de fin no puede ser anterior a la de inicio"));

        // y la tarea no se ha creado
        assertThat(tareaService.allTareasEquipo(equipoId)).isEmpty();
    }

    @Test
    public void getNuevaTareaEquipoMuestraLosCamposDeFechaDeInicioYDeFin() throws Exception {
        // GIVEN un miembro del equipo logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN el formulario de nueva tarea del equipo tiene los dos campos de fecha
        String html = this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("<input[^>]*type=\"date\"[^>]*name=\"fechaInicio\"");
        assertThat(html).containsPattern("<input[^>]*type=\"date\"[^>]*name=\"fechaFin\"");
    }

    @Test
    public void getEditarTareaEquipoMuestraLasFechasActuales() throws Exception {
        // GIVEN una tarea del equipo con fecha de inicio y de fin
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN el formulario de edición muestra las dos fechas en sus campos
        String html = this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("<input[^>]*type=\"date\"[^>]*name=\"fechaInicio\"[^>]*value=\"2026-12-01\"");
        assertThat(html).containsPattern("<input[^>]*type=\"date\"[^>]*name=\"fechaFin\"[^>]*value=\"2026-12-15\"");
    }

    @Test
    public void editarTareaEquipoCambiaYQuitaLasFechas() throws Exception {
        // GIVEN una tarea del equipo con fecha de inicio y de fin
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se edita cambiando la fecha de inicio y dejando vacía la de fin
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                        .param("titulo", "Cortar la cebolla")
                        .param("responsableIds", anaId.toString())
                        .param("fechaInicio", "2026-12-05")
                        .param("fechaFin", ""))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));

        // THEN la tarea tiene la nueva fecha de inicio y ninguna de fin
        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 5));
        assertThat(tarea.getFechaFin()).isNull();
    }

    @Test
    public void editarTareaEquipoConFinAnteriorAlInicioNoCambiaNadaYAvisaDelError() throws Exception {
        // GIVEN una tarea del equipo con fecha de inicio y de fin
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se edita con un título nuevo y una fecha de fin anterior a la de inicio
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                        .param("titulo", "Pelar patatas")
                        .param("responsableIds", anaId.toString())
                        .param("fechaInicio", "2026-12-10")
                        .param("fechaFin", "2026-12-05"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar"))
                .andExpect(flash().attribute("error", "La fecha de fin no puede ser anterior a la de inicio"));

        // THEN la tarea no ha cambiado
        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getTitulo()).isEqualTo("Cortar la cebolla");
        assertThat(tarea.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tarea.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    public void paginaDelEquipoMuestraLasFechasDeSusTareas() throws Exception {
        // GIVEN una tarea asignada y otra sin asignar, cada una con sus fechas
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long asignadaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaFechas(asignadaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        Long sinAsignarId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        tareaService.asignaFechas(sinAsignarId, null, LocalDate.of(2026, 12, 20));
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN la página del equipo muestra las fechas de las dos
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("01/12/2026 → 15/12/2026"),
                        containsString("Hasta 20/12/2026"))));
    }

    //
    // Tareas recurrentes del equipo
    //

    @Test
    public void formulariosDeTareaEquipoMuestranElDesplegableDeRecurrenciaConLaActual() throws Exception {
        // GIVEN una tarea del equipo que se repite cada mes
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Pagar el alquiler").getId();
        tareaService.asignaFechas(tareaId, null, LocalDate.of(2026, 12, 5));
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.MENSUAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN el formulario de nueva tarea tiene el desplegable, sin ninguna recurrencia elegida
        String nueva = this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/nueva"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(nueva).containsPattern("<select[^>]*name=\"recurrencia\"");
        assertThat(nueva).containsPattern("<option value=\"\"[^>]*>No se repite</option>");
        assertThat(nueva).doesNotContainPattern("<option[^>]*selected=\"selected\"[^>]*>(Diaria|Semanal|Mensual)</option>");

        // y el de edición tiene elegida la recurrencia de la tarea
        this.mockMvc.perform(get("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(
                        containsString("<option value=\"MENSUAL\" selected=\"selected\">Mensual</option>")));
    }

    @Test
    public void nuevaTareaEquipoRecurrenteConFechaLaGuarda() throws Exception {
        // GIVEN un miembro del equipo logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN crea una tarea del equipo que se repite cada semana, con fecha de inicio
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Sacar la basura")
                        .param("fechaInicio", "2026-12-01")
                        .param("recurrencia", "SEMANAL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));

        // THEN la tarea queda guardada como semanal
        TareaData tarea = tareaService.allTareasEquipo(equipoId).get(0);
        assertThat(tarea.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        assertThat(tarea.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
    }

    @Test
    public void nuevaTareaEquipoRecurrenteSinFechasNoSeCreaYAvisaDelError() throws Exception {
        // GIVEN un miembro del equipo logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN intenta crear una tarea diaria sin fechas
        // THEN vuelve al formulario con el error, como el resto de errores de las tareas de equipo
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/nueva")
                        .param("titulo", "Sacar la basura")
                        .param("recurrencia", "DIARIA"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "/tareas/nueva"))
                .andExpect(flash().attribute("error", "Una tarea recurrente necesita una fecha de inicio o de fin"));

        // y la tarea no se ha creado
        assertThat(tareaService.allTareasEquipo(equipoId)).isEmpty();
    }

    @Test
    public void editarTareaEquipoCambiaYQuitaLaRecurrencia() throws Exception {
        // GIVEN una tarea del equipo con fecha de fin
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaFechas(tareaId, null, LocalDate.of(2026, 12, 15));
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se edita para que se repita cada mes
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                        .param("titulo", "Cortar la cebolla")
                        .param("responsableIds", anaId.toString())
                        .param("fechaFin", "2026-12-15")
                        .param("recurrencia", "MENSUAL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));

        // THEN la tarea pasa a ser mensual
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.MENSUAL);

        // WHEN se edita eligiendo «No se repite» (valor vacío)
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                        .param("titulo", "Cortar la cebolla")
                        .param("responsableIds", anaId.toString())
                        .param("fechaFin", "2026-12-15")
                        .param("recurrencia", ""))
                .andExpect(status().is3xxRedirection());

        // THEN deja de repetirse
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isNull();
    }

    @Test
    public void editarTareaEquipoRecurrenteQuitandoLasFechasNoCambiaNadaYAvisaDelError() throws Exception {
        // GIVEN una tarea del equipo semanal con fecha de fin
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaFechas(tareaId, null, LocalDate.of(2026, 12, 15));
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.SEMANAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se edita con otro título, sin fechas y manteniendo la recurrencia
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar")
                        .param("titulo", "Pelar patatas")
                        .param("responsableIds", anaId.toString())
                        .param("fechaFin", "")
                        .param("recurrencia", "SEMANAL"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId + "/tareas/" + tareaId + "/editar"))
                .andExpect(flash().attribute("error", "Una tarea recurrente necesita una fecha de inicio o de fin"));

        // THEN la tarea no ha cambiado: ni el título, ni la fecha, ni la recurrencia
        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getTitulo()).isEqualTo("Cortar la cebolla");
        assertThat(tarea.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(tarea.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
    }

    @Test
    public void paginaDelEquipoMuestraElIndicadorDeRecurrencia() throws Exception {
        // GIVEN una tarea asignada diaria y otra sin asignar semanal
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long asignadaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Fregar los platos").getId();
        tareaService.asignaFechas(asignadaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(asignadaId, RecurrenciaTareaEnum.DIARIA);
        Long sinAsignarId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        tareaService.asignaFechas(sinAsignarId, null, LocalDate.of(2026, 12, 20));
        tareaService.asignaRecurrencia(sinAsignarId, RecurrenciaTareaEnum.SEMANAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN la página del equipo muestra cada cuánto se repite cada una
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("title=\"Se repite cada día\""),
                        containsString("↻ Diaria"),
                        containsString("title=\"Se repite cada semana\""),
                        containsString("↻ Semanal"))));
    }

    @Test
    public void completarDesdeElEquipoUnaTareaRecurrenteCreaLaSiguienteYLoAvisa() throws Exception {
        // GIVEN una tarea semanal del equipo creada por Ana y asignada a los dos, y Luis logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long luisId = addUsuarioBD("luis@gmail.com", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, List.of(anaId, luisId), "Sacar la basura", anaId).getId();
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.SEMANAL);
        when(managerUserSession.usuarioLogeado()).thenReturn(luisId);

        // WHEN Luis la marca como hecha desde el desplegable de estado
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId))
                .andExpect(flash().attribute("mensaje", "Se ha creado la siguiente repetición de «Sacar la basura»"));

        // THEN la original queda hecha y sin recurrencia
        TareaData original = tareaService.findById(tareaId);
        assertThat(original.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(original.getRecurrencia()).isNull();

        // y hay una nueva por hacer una semana después, de los dos, semanal y creada por quien la completó
        TareaData siguiente = tareaService.allTareasEquipo(equipoId).stream()
                .filter(t -> !t.getId().equals(tareaId))
                .findFirst().orElseThrow();
        assertThat(siguiente.getTitulo()).isEqualTo("Sacar la basura");
        assertThat(siguiente.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(siguiente.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(siguiente.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        assertThat(siguiente.getResponsableIds()).containsExactlyInAnyOrder(anaId, luisId);
        assertThat(siguiente.getCreadaPorId()).isEqualTo(luisId);
    }

    @Test
    public void cambiarEstadoDeUnaTareaEquipoNoRecurrenteNoDejaMensajeNiCreaOtra() throws Exception {
        // GIVEN una tarea del equipo que no se repite
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN se marca como hecha
        // THEN no hay mensaje (como hasta ahora) y no se crea otra tarea
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado")
                        .param("estado", "DONE"))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeCount(0));
        assertThat(tareaService.allTareasEquipo(equipoId)).hasSize(1);
    }

    //
    // Buscador de tareas del equipo
    //

    @Test
    public void detalleEquipoFiltraPorElTextoBuscadoYLoMuestraEnLaCaja() throws Exception {

        // GIVEN
        // Un equipo con "Cortar la cebolla" (de Ana), "Comprar cebollas" (sin asignar)
        // y "Sacar la basura" (sin asignar), y Ana logeada
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla");
        tareaService.nuevaTareaEquipo(equipoId, null, "Comprar cebollas");
        tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        // se pide la página del equipo buscando "Cebolla",
        // THEN
        // salen las dos tareas con ese texto, asignadas o no, y la caja tiene el texto buscado.
        this.mockMvc.perform(get("/equipos/" + equipoId)
                        .param("buscar", "Cebolla"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Cortar la cebolla"),
                        containsString("Comprar cebollas"),
                        not(containsString("Sacar la basura")),
                        containsString("type=\"search\""),
                        containsString("aria-label=\"Buscar tareas\""),
                        containsString("name=\"buscar\" value=\"Cebolla\""))));
    }

    // Devuelve el formulario del HTML cuyo action es la url indicada (desde <form hasta </form>)
    private String formularioConAction(String html, String url) {
        int i = html.indexOf("action=\"" + url + "\"");
        assertThat(i).as("formulario con action " + url).isGreaterThanOrEqualTo(0);
        int inicio = html.lastIndexOf("<form", i);
        return html.substring(inicio, html.indexOf("</form>", i));
    }

    @Test
    public void detalleEquipoConBusquedaLaEnviaEnLosFormulariosDeCadaTareaYEnDeshacer() throws Exception {

        // GIVEN
        // Un equipo con "Cortar la cebolla" (de Ana) y "Comprar cebollas" (sin asignar),
        // y una tarea borrada (así la página tiene el formulario de Deshacer)
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long asignada = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        Long sinAsignar = tareaService.nuevaTareaEquipo(equipoId, null, "Comprar cebollas").getId();
        Long borrada = tareaService.nuevaTareaEquipo(equipoId, null, "Tarea borrada").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
        MockHttpSession sesion = new MockHttpSession();
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + borrada + "/borrar").session(sesion));

        // WHEN
        // se pide la página del equipo buscando "cebolla",
        String html = this.mockMvc.perform(get("/equipos/" + equipoId).session(sesion)
                        .param("buscar", "cebolla"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN
        // los formularios de las tareas (estado, estrella y borrar), asignadas o no,
        // y el de Deshacer llevan la búsqueda como campo oculto.
        String oculto = "type=\"hidden\" name=\"buscar\" value=\"cebolla\"";
        for (Long tareaId : List.of(asignada, sinAsignar)) {
            String url = "/equipos/" + equipoId + "/tareas/" + tareaId;
            assertThat(formularioConAction(html, url + "/estado")).contains(oculto);
            assertThat(formularioConAction(html, url + "/destacada")).contains(oculto);
            assertThat(formularioConAction(html, url + "/borrar")).contains(oculto);
        }
        assertThat(formularioConAction(html, "/equipos/" + equipoId + "/tareas/deshacer-borrado")).contains(oculto);
    }

    @Test
    public void cambiarEstadoDeTareaEquipoConservaLaBusqueda() throws Exception {

        // GIVEN
        // La página del equipo buscando "cebolla", con "Cortar la cebolla"
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        // se pasa la tarea a En progreso desde esa página,
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/estado")
                        .param("estado", "IN_PROGRESS")
                        .param("buscar", "cebolla"))
                .andExpect(status().is3xxRedirection())
                // THEN
                // vuelve a la página del equipo con la misma búsqueda.
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?buscar=cebolla"));
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
    }

    @Test
    public void destacarTareaEquipoConservaLaBusquedaYElFiltroDeEstado() throws Exception {

        // GIVEN
        // La página del equipo filtrada por Por hacer y buscando "cebolla"
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        // se destaca la tarea desde esa página,
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/destacada")
                        .param("destacada", "true")
                        .param("filtroEstado", "TODO")
                        .param("buscar", "cebolla"))
                .andExpect(status().is3xxRedirection())
                // THEN
                // vuelve con el mismo estado y la misma búsqueda.
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?estado=TODO&buscar=cebolla"));
        assertThat(tareaService.findById(tareaId).isDestacada()).isTrue();
    }

    @Test
    public void borrarYDeshacerTareaEquipoConservanLaBusqueda() throws Exception {

        // GIVEN
        // La página del equipo buscando "cebolla", con "Cortar la cebolla"
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);
        MockHttpSession sesion = new MockHttpSession();

        // WHEN
        // se borra la tarea desde esa página,
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/" + tareaId + "/borrar").session(sesion)
                        .param("buscar", "cebolla"))
                .andExpect(status().is3xxRedirection())
                // THEN
                // vuelve con la misma búsqueda,
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?buscar=cebolla"));

        // WHEN
        // y al deshacer el borrado desde esa página,
        this.mockMvc.perform(post("/equipos/" + equipoId + "/tareas/deshacer-borrado").session(sesion)
                        .param("buscar", "cebolla"))
                .andExpect(status().is3xxRedirection())
                // THEN
                // también vuelve con la misma búsqueda y la tarea recuperada.
                .andExpect(redirectedUrl("/equipos/" + equipoId + "?buscar=cebolla"))
                .andExpect(flash().attribute("mensaje", "Tarea «Cortar la cebolla» recuperada"));
    }

    @Test
    public void detalleEquipoBuscandoSinResultadosMuestraElMensajeYQuitarBusqueda() throws Exception {

        // GIVEN
        // Un equipo con "Cortar la cebolla" (de Ana, destacada) y Ana logeada
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.cambiaDestacada(tareaId, true);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        // se busca un texto que no tiene ninguna tarea, filtrando también por
        // Por hacer y solo destacadas,
        String html = this.mockMvc.perform(get("/equipos/" + equipoId)
                        .param("estado", "TODO")
                        .param("destacadas", "true")
                        .param("buscar", "piscina"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN
        // sale el mensaje de la búsqueda, encima de la tabla de miembros, con el enlace
        // Quitar búsqueda, que vuelve a la página del equipo con el resto de filtros activos.
        String mensaje = "No hay tareas que coincidan con «piscina».";
        assertThat(html).contains(mensaje)
                .contains("href=\"/equipos/" + equipoId + "?destacadas=true&amp;estado=TODO\">Quitar búsqueda</a>");
        assertThat(html.indexOf(mensaje)).isLessThan(html.indexOf("<table"));
    }

    @Test
    public void detalleEquipoBuscandoConResultadosNoMuestraElMensaje() throws Exception {

        // GIVEN
        // Un equipo con "Cortar la cebolla" y Ana logeada
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN
        // buscando un texto que sí está, no sale el mensaje de sin resultados.
        this.mockMvc.perform(get("/equipos/" + equipoId)
                        .param("buscar", "cebolla"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Cortar la cebolla"),
                        not(containsString("No hay tareas que coincidan")))));
    }

    @Test
    public void calendarioDelEquipoMuestraElMesYSusTareasConFechas() throws Exception {
        // GIVEN un equipo con una tarea asignada y otra sin asignar en diciembre
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long asignadaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaFechas(asignadaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2));
        Long sinAsignarId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        tareaService.asignaFechas(sinAsignarId, null, LocalDate.of(2026, 12, 20));
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN el calendario del equipo de diciembre muestra el mes y las dos tareas
        this.mockMvc.perform(get("/equipos/" + equipoId + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Diciembre de 2026"),
                        containsString("Cortar la cebolla"),
                        containsString("Sacar la basura"),
                        containsString("/equipos/" + equipoId + "/tareas/" + asignadaId + "/editar"))));
    }

    @Test
    public void calendarioDelEquipoMuestraElAvatarDelResponsableEnCadaTarea() throws Exception {
        // GIVEN un equipo con una tarea de Ana en diciembre, y Luis, otro miembro, logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long luisId = addUsuarioBD("luis.perez@gmail.com", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        when(managerUserSession.usuarioLogeado()).thenReturn(luisId);

        // WHEN
        String html = this.mockMvc.perform(get("/equipos/" + equipoId + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN la tarea del calendario lleva el avatar de Ana, con su nombre al pasar el ratón
        assertThat(html).containsPattern("(?s)class=\"calendario-tarea[^\"]*\"[^>]*>(?:(?!</a>).)*"
                + "class=\"avatar avatar-pequeno[^\"]*\"\\s+title=\"Ana García\"[^>]*>AG</span>");
    }

    @Test
    public void calendarioDelEquipoMuestraElAvatarNeutroEnLasTareasSinAsignar() throws Exception {
        // GIVEN un equipo con una tarea sin asignar en diciembre
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 20), null);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        String html = this.mockMvc.perform(get("/equipos/" + equipoId + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN la tarea lleva el avatar neutro de las tareas sin asignar
        assertThat(html).containsPattern("(?s)class=\"calendario-tarea[^\"]*\"[^>]*>(?:(?!</a>).)*"
                + "class=\"avatar avatar-sin-asignar[^\"]*\"");
    }

    @Test
    public void calendarioDelEquipoColoreaCadaTareaConElColorDeSuCategoria() throws Exception {
        // GIVEN una tarea del equipo en diciembre con la categoría «Cocina», verde
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long cocinaId = categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina", ColorCategoriaEnum.VERDE).getId();
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();
        tareaService.asignaCategorias(tareaId, Set.of(cocinaId));
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN
        String html = this.mockMvc.perform(get("/equipos/" + equipoId + "/calendario").param("mes", "2026-12"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        // THEN la tarea lleva el color de su categoría, como en el calendario personal
        assertThat(html).containsPattern("class=\"calendario-tarea[^\"]*\"[^>]*style=\"--color-categoria: "
                + ColorCategoriaEnum.VERDE.getHex() + "\"");
    }

    @Test
    public void calendarioDelEquipoDeUnNoMiembroDevuelveUnauthorized() throws Exception {
        // GIVEN un equipo del que el usuario logeado no es miembro
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN no puede ver su calendario
        this.mockMvc.perform(get("/equipos/" + equipoId + "/calendario"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void laPaginaDelEquipoTieneElBotonParaCambiarAlCalendario() throws Exception {
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // El selector de vista marca «Lista» y enlaza con el calendario del equipo
        String html = this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(html).containsPattern("<a[^>]*aria-current=\"page\"[^>]*>Lista</a>");
        assertThat(html).containsPattern("<a[^>]*class=\"[^\"]*selector-vista-opcion[^\"]*\"[^>]*href=\"/equipos/"
                + equipoId + "/calendario\"[^>]*>Calendario</a>");
    }

    @Test
    public void quienNoEsMiembroNoVeElBotonDelCalendarioDelEquipo() throws Exception {
        // GIVEN un equipo público del que el usuario logeado no es miembro
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // WHEN, THEN ve el equipo pero no el enlace a su calendario
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("/equipos/" + equipoId + "/calendario"))));
    }
}
