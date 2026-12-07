package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.EquipoService;
import madstodolist.service.RolEquipoService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class EquipoRolesWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private RolEquipoService rolEquipoService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuarioBD(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    private Long addAdministradorBD() {
        UsuarioData admin = new UsuarioData();
        admin.setEmail("admin@ua");
        admin.setNombre("Administrador");
        admin.setPassword("admin");
        admin.setAdmin(true);
        return usuarioService.registrar(admin).getId();
    }

    @Test
    public void elLiderVeElDistintivoYLasAccionesDeGestion() throws Exception {

        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        //Ve el distintivo, los botones y la sección de roles
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Líder"),
                        containsString("Hacer líder"),
                        containsString("Expulsar"),
                        containsString("Roles del equipo"),
                        containsString("Nuevo rol"))));
    }

    @Test
    public void unMiembroNormalNoVeLasAccionesDeGestion() throws Exception {

        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(luisId);

        //No ve ni botones de gestión ni la sección de roles
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        not(containsString("Hacer líder")),
                        not(containsString("Expulsar")),
                        not(containsString("Roles del equipo")))));
    }

    @Test
    public void unMiembroNormalRecibe401AlEntrarEnElFormularioDeNuevoRol() throws Exception {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(luisId);

        this.mockMvc.perform(get("/equipos/" + equipoId + "/roles/nuevo"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    public void elLiderCreaUnRolDesdeElFormulario() throws Exception {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/roles/nuevo")
                        .param("nombre", "Frontend"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/equipos/" + equipoId));

        assertThat(rolEquipoService.rolesEquipo(equipoId))
                .extracting("nombre")
                .containsExactly("Frontend");
    }

    @Test
    public void cederElLiderazgoCambiaQuienGestionaElEquipo() throws Exception {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/miembros/" + luisId + "/lider"))
                .andExpect(status().is3xxRedirection());

        assertThat(equipoService.esAdministradorDeEquipo(equipoId, luisId)).isTrue();
        assertThat(equipoService.esAdministradorDeEquipo(equipoId, anaId)).isFalse();
    }

    @Test
    public void elLiderExpulsaAUnMiembro() throws Exception {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/miembros/" + luisId + "/expulsar"))
                .andExpect(status().is3xxRedirection());

        assertThat(equipoService.esMiembroDeEquipo(equipoId, luisId)).isFalse();
    }

    @Test
    public void unMiembroNormalNoPuedeExpulsarAOtro() throws Exception {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(luisId);

        this.mockMvc.perform(post("/equipos/" + equipoId + "/miembros/" + anaId + "/expulsar"))
                .andExpect(status().isUnauthorized());

        assertThat(equipoService.esMiembroDeEquipo(equipoId, anaId)).isTrue();
    }

    @Test
    public void elAdministradorDeLaAplicacionPuedeEditarUnEquipoQueNoLidera() throws Exception {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long adminId = addAdministradorBD();
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(adminId);

        this.mockMvc.perform(get("/equipos/" + equipoId + "/editar"))
                .andExpect(status().isOk());
    }

    @Test
    public void noSePuedeBorrarUnRolDeOtroEquipo() throws Exception {

        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long uno = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        Long dos = equipoService.crearEquipo("App Móvil", anaId).getId();
        Long rolId = rolEquipoService.crearRol(uno, "Frontend").getId();
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        //Borrarlo desde el otro equipo da 404 y el rol sigue ahí
        this.mockMvc.perform(post("/equipos/" + dos + "/roles/" + rolId + "/borrar"))
                .andExpect(status().isNotFound());

        assertThat(rolEquipoService.rolesEquipo(uno)).hasSize(1);
    }
}