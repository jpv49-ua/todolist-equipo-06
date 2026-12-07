package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.AvatarMiembro;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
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
import org.springframework.test.web.servlet.MockMvc;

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

// Tests web de la vista de reparto: un tablero con una columna por miembro donde
// se reasignan las tareas del equipo arrastrándolas o con el menú «Mover a…»
@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class RepartoEquipoWebTest {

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

    Long addUsuarioBD(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    // Equipo con Lucía Martín (logeada) y Luis Martínez, que tienen las mismas iniciales
    class Escenario {
        Long luciaId = addUsuarioBD("lucia@ua.es", "Lucía Martín");
        Long luisId = addUsuarioBD("luis@ua.es", "Luis Martínez");
        Long equipoId = equipoService.crearEquipo("MADS").getId();
        Long tareaLuis;
        Long tareaSinAsignar;

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipoId, luciaId);
            equipoService.añadirUsuarioAEquipo(equipoId, luisId);
            tareaLuis = tareaService.nuevaTareaEquipo(equipoId, luisId, "Actualizar el README").getId();
            tareaSinAsignar = tareaService.nuevaTareaEquipo(equipoId, null, "Revisar la PR").getId();
            when(managerUserSession.usuarioLogeado()).thenReturn(luciaId);
        }
    }

    @Test
    public void elDetalleDelEquipoTieneLasPestañasMiembrosYReparto() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("role=\"tablist\""),
                        containsString("href=\"/equipos/" + e.equipoId + "/reparto\""))));
    }

    @Test
    public void elRepartoMuestraUnaColumnaPorMiembroYOtraSinAsignar() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("class=\"tablero-reparto\""),
                        containsString("data-usuario-id=\"\""),
                        containsString("Sin asignar"),
                        containsString("data-usuario-id=\"" + e.luciaId + "\""),
                        containsString("Lucía Martín (tú)"),
                        containsString("data-usuario-id=\"" + e.luisId + "\""),
                        containsString("Luis Martínez"),
                        containsString("Actualizar el README"),
                        containsString("Revisar la PR"))));
    }

    @Test
    public void losAvataresLlevanDosInicialesYUnColorPropioDeCadaMiembro() throws Exception {
        Escenario e = new Escenario();

        // Los dos son «LM»: los distingue el color, y el nombre completo va en la etiqueta
        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString(">LM<"),
                        containsString("avatar-color-" + AvatarMiembro.color(e.luciaId)),
                        containsString("avatar-color-" + AvatarMiembro.color(e.luisId)),
                        containsString("aria-label=\"Luis Martínez: 1 tarea\""))));
    }

    @Test
    public void cadaTarjetaTieneElMenuMoverAConLosDemasMiembros() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("action=\"/equipos/" + e.equipoId + "/tareas/" + e.tareaLuis + "/responsable\""),
                        containsString("Mover a…"),
                        containsString("name=\"usuarioId\" value=\"" + e.luciaId + "\""))));
    }

    @Test
    public void elRepartoFiltraLasTareasDestacadas() throws Exception {
        Escenario e = new Escenario();
        tareaService.cambiaDestacada(e.tareaLuis, true);

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto").param("destacadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Actualizar el README"),
                        not(containsString("Revisar la PR")))));
    }

    @Test
    public void elRepartoPuedeMostrarSoloLosMiembrosConTareas() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto").param("conTareas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("data-usuario-id=\"" + e.luisId + "\""),
                        not(containsString("<section class=\"columna-reparto\" data-usuario-id=\"" + e.luciaId + "\"")))));
    }

    @Test
    public void elRepartoDevuelve401AQuienNoEsMiembroY404SiNoExisteElEquipo() throws Exception {
        Escenario e = new Escenario();
        Long pedroId = addUsuarioBD("pedro@ua.es", "Pedro López");
        when(managerUserSession.usuarioLogeado()).thenReturn(pedroId);

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto"))
                .andExpect(status().isUnauthorized());
        this.mockMvc.perform(get("/equipos/9999/reparto"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void cambiarElResponsableReasignaLaTareaYPermiteDeshacerlo() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(post("/equipos/" + e.equipoId + "/tareas/" + e.tareaLuis + "/responsable")
                        .param("desde", e.luisId.toString())
                        .param("usuarioId", e.luciaId.toString()))
                .andExpect(redirectedUrl("/equipos/" + e.equipoId + "/reparto"))
                .andExpect(flash().attribute("mensaje", "«Actualizar el README» asignada a Lucía Martín"))
                .andExpect(flash().attribute("deshacerTareaId", e.tareaLuis))
                .andExpect(flash().attribute("deshacerResponsableIds", List.of(e.luisId)));

        assertThat(tareaService.findById(e.tareaLuis).getResponsableIds()).containsExactly(e.luciaId);
    }

    @Test
    public void cambiarElResponsableSinUsuarioDejaLaTareaSinAsignar() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(post("/equipos/" + e.equipoId + "/tareas/" + e.tareaLuis + "/responsable")
                        .param("desde", e.luisId.toString())
                        .param("usuarioId", ""))
                .andExpect(redirectedUrl("/equipos/" + e.equipoId + "/reparto"))
                .andExpect(flash().attribute("mensaje", "«Actualizar el README» queda sin asignar"));

        assertThat(tareaService.findById(e.tareaLuis).getResponsableIds()).isEmpty();
    }

    @Test
    public void cambiarElResponsableConservaLosFiltros() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(post("/equipos/" + e.equipoId + "/tareas/" + e.tareaSinAsignar + "/responsable")
                        .param("usuarioId", e.luisId.toString())
                        .param("destacadas", "true")
                        .param("conTareas", "true"))
                .andExpect(redirectedUrl("/equipos/" + e.equipoId + "/reparto?destacadas=true&conTareas=true"));
    }

    @Test
    public void noSePuedeAsignarLaTareaAQuienNoEsDelEquipo() throws Exception {
        Escenario e = new Escenario();
        Long pedroId = addUsuarioBD("pedro@ua.es", "Pedro López");

        this.mockMvc.perform(post("/equipos/" + e.equipoId + "/tareas/" + e.tareaLuis + "/responsable")
                        .param("desde", e.luisId.toString())
                        .param("usuarioId", pedroId.toString()))
                .andExpect(redirectedUrl("/equipos/" + e.equipoId + "/reparto"))
                .andExpect(flash().attributeExists("error"));

        assertThat(tareaService.findById(e.tareaLuis).getResponsableIds()).containsExactly(e.luisId);
    }

    @Test
    public void cambiarElResponsableDevuelve401AQuienNoEsMiembroY404SiLaTareaNoEsDelEquipo() throws Exception {
        Escenario e = new Escenario();
        Long otroEquipo = equipoService.crearEquipo("Otro").getId();
        equipoService.añadirUsuarioAEquipo(otroEquipo, e.luciaId);
        Long tareaOtro = tareaService.nuevaTareaEquipo(otroEquipo, null, "De otro equipo").getId();

        this.mockMvc.perform(post("/equipos/" + e.equipoId + "/tareas/" + tareaOtro + "/responsable")
                        .param("usuarioId", e.luciaId.toString()))
                .andExpect(status().isNotFound());

        Long pedroId = addUsuarioBD("pedro@ua.es", "Pedro López");
        when(managerUserSession.usuarioLogeado()).thenReturn(pedroId);
        this.mockMvc.perform(post("/equipos/" + e.equipoId + "/tareas/" + e.tareaLuis + "/responsable")
                        .param("usuarioId", pedroId.toString()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void trasReasignarElRepartoMuestraElAvisoConDeshacer() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto")
                        .flashAttr("mensaje", "«Actualizar el README» asignada a Lucía Martín")
                        .flashAttr("deshacerTareaId", e.tareaLuis)
                        .flashAttr("deshacerResponsableIds", List.of(e.luisId)))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("class=\"aviso-reparto\""),
                        containsString("«Actualizar el README» asignada a Lucía Martín"),
                        containsString("Deshacer"),
                        containsString("name=\"usuarioIds\" value=\"" + e.luisId + "\""))));
    }

    @Test
    public void elRepartoOcultaLasCompletadasSalvoQueSePidanVer() throws Exception {
        Escenario e = new Escenario();
        tareaService.cambiaEstadoTarea(e.tareaLuis, EstadoTareaEnum.DONE);

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("Actualizar el README")),
                        containsString("Revisar la PR"),
                        containsString("Mostrar completadas"))));

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto").param("completadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Actualizar el README"),
                        containsString("Revisar la PR"),
                        containsString("name=\"completadas\" value=\"true\""))));
    }

    // Las descartadas no son trabajo de nadie: no salen en el reparto ni pidiendo ver las completadas
    @Test
    public void elRepartoNoMuestraLasDescartadas() throws Exception {
        Escenario e = new Escenario();
        tareaService.cambiaEstadoTarea(e.tareaLuis, EstadoTareaEnum.DESCARTADA);

        this.mockMvc.perform(get("/equipos/" + e.equipoId + "/reparto").param("completadas", "true"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("Actualizar el README")),
                        containsString("Revisar la PR"))));
    }

    @Test
    public void cambiarElResponsableConservaElFiltroDeCompletadas() throws Exception {
        Escenario e = new Escenario();

        this.mockMvc.perform(post("/equipos/" + e.equipoId + "/tareas/" + e.tareaSinAsignar + "/responsable")
                        .param("usuarioId", e.luisId.toString())
                        .param("completadas", "true"))
                .andExpect(redirectedUrl("/equipos/" + e.equipoId + "/reparto?completadas=true"));
    }
}
