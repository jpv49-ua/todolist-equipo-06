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

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class AvataresWebTest {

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

    private Long addUsuarioBD(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    //La clase CSS de color que le corresponde a un usuario por su id
    private String claseColorDe(Long idUsuario) {

        return "avatar-color-" + (idUsuario % 10);
    }

    @Test
    public void laFichaDelEquipoMuestraElAvatarDeCadaMiembro() throws Exception {

        // Un equipo con dos miembros, uno de ellos logeado
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long luisId = addUsuarioBD("luis.perez@gmail.com", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        // Se pintan las iniciales de los dos, cada una con su clase de color
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("AG"),
                        containsString("LP"),
                        containsString(claseColorDe(anaId)),
                        containsString(claseColorDe(luisId)))));
    }

    @Test
    public void elAvatarTieneElMismoColorEnLaFichaDelEquipoYEnElReparto() throws Exception {

        // Un miembro de un equipo
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto Web").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        //La misma clase de color aparece en las dos vistas
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(content().string(containsString(claseColorDe(anaId))));

        this.mockMvc.perform(get("/equipos/" + equipoId + "/reparto"))
                .andExpect(content().string(containsString(claseColorDe(anaId))));
    }

    @Test
    public void lasTareasSinAsignarMuestranUnAvatarNeutro() throws Exception {

        //Un equipo con una tarea sin responsable
        Long anaId = addUsuarioBD("ana.garcia@gmail.com", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto Web").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura");
        when(managerUserSession.usuarioLogeado()).thenReturn(anaId);

        //Aparece el avatar neutro, distinto del de los miembros
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("avatar-sin-asignar"),
                        containsString("Sacar la basura"))));
    }

    @Test
    public void dosMiembrosConLasMismasInicialesSeDistinguenPorElColor() throws Exception {

        //Dos miembros cuyas iniciales coinciden: Lucía Martín y Luis Martínez
        Long luciaId = addUsuarioBD("lucia.martin@gmail.com", "Lucía Martín");
        Long luisId = addUsuarioBD("luis.martinez@gmail.com", "Luis Martínez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luciaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        when(managerUserSession.usuarioLogeado()).thenReturn(luciaId);

        //Las dos iniciales son "LM", pero las clases de color son distintas
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("LM"),
                        containsString(claseColorDe(luciaId)),
                        containsString(claseColorDe(luisId)))));
    }

    @Test
    public void unMiembroSinNombreMuestraLasDosPrimerasLetrasDeSuEmail() throws Exception {

        //Un miembro registrado sin nombre
        Long pedroId = addUsuarioBD("pedro.lopez@gmail.com", null);
        Long equipoId = equipoService.crearEquipo("Proyecto Web").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, pedroId);
        when(managerUserSession.usuarioLogeado()).thenReturn(pedroId);

        //El avatar muestra "PE"
        this.mockMvc.perform(get("/equipos/" + equipoId))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(">PE<")));
    }
}