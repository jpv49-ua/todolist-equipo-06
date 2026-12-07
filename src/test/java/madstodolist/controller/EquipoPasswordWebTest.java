package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.EquipoData;
import madstodolist.dto.SolicitudEquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.SolicitudEquipoService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EquipoPasswordWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private SolicitudEquipoService solicitudEquipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuarioBD(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void elListadoDistingueLosEquiposPrivados() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        when(managerUserSession.usuarioLogeado()).thenReturn(idLider);
        equipoService.crearEquipo("Proyecto Privado", idLider, "secreta");

        this.mockMvc.perform(get("/equipos"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Proyecto Privado"),
                        containsString("Privado"))));
    }

    @Test
    public void unirseAUnEquipoPrivadoPideLaContraseña() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        Long idUsuario = addUsuarioBD("user@ua", "Use Usuario");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        when(managerUserSession.usuarioLogeado()).thenReturn(idUsuario);

        this.mockMvc.perform(get("/equipos/" + equipo.getId() + "/unirse"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Contraseña del equipo")));
    }

    @Test
    public void elFormularioDeUnirseNoSaleEnLosEquiposPublicos() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        Long idUsuario = addUsuarioBD("user@ua", "Use Usuario");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, null);
        when(managerUserSession.usuarioLogeado()).thenReturn(idUsuario);

        this.mockMvc.perform(get("/equipos/" + equipo.getId() + "/unirse"))
                .andExpect(redirectedUrl("/equipos"));
    }

    @Test
    public void conLaContraseñaCorrectaSeEntraEnElEquipo() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        Long idUsuario = addUsuarioBD("user@ua", "Use Usuario");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        when(managerUserSession.usuarioLogeado()).thenReturn(idUsuario);

        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/unirse")
                        .param("password", "secreta"))
                .andExpect(redirectedUrl("/equipos/" + equipo.getId()));
    }

    @Test
    public void conLaContraseñaIncorrectaSeVuelveAlFormularioConUnError() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        Long idUsuario = addUsuarioBD("user@ua", "Use Usuario");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        when(managerUserSession.usuarioLogeado()).thenReturn(idUsuario);

        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/unirse")
                        .param("password", "otra"))
                .andExpect(redirectedUrl("/equipos/" + equipo.getId() + "/unirse"))
                .andExpect(flash().attributeExists("error"));
    }

    @Test
    public void solicitarAccesoAvisaDeQueLaSolicitudSeHaEnviado() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        Long idUsuario = addUsuarioBD("user@ua", "Use Usuario");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        when(managerUserSession.usuarioLogeado()).thenReturn(idUsuario);

        this.mockMvc.perform(post("/equipos/" + equipo.getId() + "/solicitar"))
                .andExpect(redirectedUrl("/equipos"))
                .andExpect(flash().attributeExists("mensaje"));
    }

    @Test
    public void elLiderVeLasSolicitudesEnLaFichaDelEquipo() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        Long idUsuario = addUsuarioBD("user@ua", "Use Usuario");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario);
        when(managerUserSession.usuarioLogeado()).thenReturn(idLider);

        this.mockMvc.perform(get("/equipos/" + equipo.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Solicitudes de acceso"),
                        containsString("Use Usuario"))));
    }

    @Test
    public void unMiembroNormalNoPuedeAceptarSolicitudes() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        Long idMiembro = addUsuarioBD("miembro@ua", "Mem Miembro");
        Long idUsuario = addUsuarioBD("user@ua", "Use Usuario");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        equipoService.añadirUsuarioAEquipo(equipo.getId(), idMiembro);
        SolicitudEquipoData solicitud = solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario);
        when(managerUserSession.usuarioLogeado()).thenReturn(idMiembro);

        this.mockMvc.perform(post("/equipos/" + equipo.getId()
                        + "/solicitudes/" + solicitud.getId() + "/aceptar"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void noSePuedeGestionarUnaSolicitudDeOtroEquipo() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        Long idUsuario = addUsuarioBD("user@ua", "Use Usuario");
        EquipoData uno = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        EquipoData dos = equipoService.crearEquipo("Proyecto 2", idLider, "secreta");
        SolicitudEquipoData enDos = solicitudEquipoService.solicitarAcceso(dos.getId(), idUsuario);
        when(managerUserSession.usuarioLogeado()).thenReturn(idLider);


        //Es líder de los dos equipos, pero la solicitud no es del equipo de la URL
        this.mockMvc.perform(post("/equipos/" + uno.getId()
                        + "/solicitudes/" + enDos.getId() + "/aceptar"))
                .andExpect(status().isNotFound());
    }

    @Test
    public void elFormularioDeEditarMarcaSiElEquipoEsPrivado() throws Exception {

        Long idLider = addUsuarioBD("lider@ua", "Line Líder");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        when(managerUserSession.usuarioLogeado()).thenReturn(idLider);


        //El radio «Privado» llega marcado, o al guardar el equipo se volvería público
        this.mockMvc.perform(get("/equipos/" + equipo.getId() + "/editar"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("value=\"true\" checked")));
    }
}