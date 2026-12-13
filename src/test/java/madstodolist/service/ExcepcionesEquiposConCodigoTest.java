package madstodolist.service;

import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

// Los servicios de equipos, roles y solicitudes lanzan sus excepciones con código de mensaje
// (para traducirlas en el controlador), y getMessage() sigue siendo el mismo texto en español de antes
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class ExcepcionesEquiposConCodigoTest {

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private RolEquipoService rolEquipoService;

    @Autowired
    private SolicitudEquipoService solicitudEquipoService;

    @Autowired
    private UsuarioService usuarioService;

    private Long anaId;
    private Long beaId;

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @BeforeEach
    public void usuarios() {
        anaId = registra("ana@ua");
        beaId = registra("bea@ua");
    }

    private static void compruebaCodigo(ExcepcionConCodigo e, String codigo, String textoEspanyol) {
        assertThat(e).isNotNull();
        assertThat(e.getCodigo()).isEqualTo(codigo);
        assertThat(e.getMessage()).isEqualTo(textoEspanyol);
    }

    @Test
    public void losErroresDeEquiposLlevanCodigo() {
        // GIVEN
        // Un equipo privado de Ana
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId, "secreta").getId();

        // WHEN, THEN
        // cada error lleva su código y el texto en español de siempre
        compruebaCodigo(catchThrowableOfType(() -> equipoService.crearEquipo(" ", anaId),
                        EquipoServiceException.class),
                "equipo.error.nombreVacio", "El nombre del equipo no puede estar vacío");
        compruebaCodigo(catchThrowableOfType(() -> equipoService.crearEquipo("Otro", anaId, " "),
                        EquipoServiceException.class),
                "equipo.error.privadoSinPassword", "Un equipo privado necesita una contraseña");
        compruebaCodigo(catchThrowableOfType(() -> equipoService.crearEquipo("Otro", 12345L, null),
                        EquipoServiceException.class),
                "equipo.error.usuarioNoExiste", "Usuario 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> equipoService.compruebaLimiteEnProgreso(0),
                        EquipoServiceException.class),
                "equipo.error.limiteMinimo", "El límite de tareas en progreso tiene que ser al menos 1");
        compruebaCodigo(catchThrowableOfType(() -> equipoService.recuperarEquipo(12345L),
                        EquipoServiceException.class),
                "equipo.error.noExiste", "Equipo 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> equipoService.unirseAEquipo(equipoId, beaId, "mala"),
                        EquipoServiceException.class),
                "equipo.error.passwordIncorrecta", "Contraseña incorrecta");
        compruebaCodigo(catchThrowableOfType(() -> equipoService.añadirUsuarioAEquipo(equipoId, anaId),
                        EquipoServiceException.class),
                "equipo.error.yaPertenece", "Usuario " + anaId + " ya pertenece al equipo " + equipoId);
        compruebaCodigo(catchThrowableOfType(() -> equipoService.eliminarUsuarioDeEquipo(equipoId, beaId),
                        EquipoServiceException.class),
                "equipo.error.noPertenece", "Usuario " + beaId + " no pertenece al equipo " + equipoId);
        compruebaCodigo(catchThrowableOfType(() -> equipoService.eliminarUsuarioDeEquipo(equipoId, anaId),
                        EquipoServiceException.class),
                "equipo.error.liderNoPuedeSalir", "El líder no puede salir del equipo sin ceder antes el liderazgo");
        compruebaCodigo(catchThrowableOfType(() -> equipoService.cambiarAdministrador(equipoId, beaId),
                        EquipoServiceException.class),
                "equipo.error.noPertenece", "Usuario " + beaId + " no pertenece al equipo " + equipoId);
    }

    @Test
    public void losErroresDeRolesLlevanCodigo() {
        // GIVEN
        // Un equipo de Ana con el rol Frontend
        Long equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();
        Long rolId = rolEquipoService.crearRol(equipoId, "Frontend").getId();
        Long otroRolId = rolEquipoService.crearRol(equipoId, "Backend").getId();

        // WHEN, THEN
        // cada error lleva su código y el texto en español de siempre
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.crearRol(12345L, "QA"),
                        RolEquipoServiceException.class),
                "equipo.error.noExiste", "Equipo 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.renombrarRol(12345L, "QA"),
                        RolEquipoServiceException.class),
                "rol.error.noExiste", "Rol 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.crearRol(equipoId, " "),
                        RolEquipoServiceException.class),
                "rol.error.nombreVacio", "El nombre del rol no puede estar vacío");
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.renombrarRol(rolId, ""),
                        RolEquipoServiceException.class),
                "rol.error.nombreVacio", "El nombre del rol no puede estar vacío");
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.crearRol(equipoId, "frontend"),
                        RolEquipoServiceException.class),
                "rol.error.repetidoEnEquipo", "El equipo " + equipoId + " ya tiene un rol llamado frontend");
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.renombrarRol(otroRolId, "Frontend"),
                        RolEquipoServiceException.class),
                "rol.error.repetido", "El equipo ya tiene un rol llamado Frontend");
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.asignarRol(rolId, 12345L),
                        RolEquipoServiceException.class),
                "equipo.error.usuarioNoExiste", "Usuario 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.asignarRol(rolId, beaId),
                        RolEquipoServiceException.class),
                "equipo.error.noPertenece", "Usuario " + beaId + " no pertenece al equipo " + equipoId);
        compruebaCodigo(catchThrowableOfType(() -> rolEquipoService.quitarRol(rolId, 12345L),
                        RolEquipoServiceException.class),
                "equipo.error.usuarioNoExiste", "Usuario 12345 no existe");
    }

    @Test
    public void losErroresDeSolicitudesLlevanCodigo() {
        // GIVEN
        // Un equipo público y uno privado de Ana, y una solicitud de Bea al privado ya aceptada
        Long publicoId = equipoService.crearEquipo("Público", anaId).getId();
        Long privadoId = equipoService.crearEquipo("Privado", anaId, "secreta").getId();
        Long otroPrivadoId = equipoService.crearEquipo("Otro", anaId, "secreta").getId();
        Long solicitudId = solicitudEquipoService.solicitarAcceso(privadoId, beaId).getId();
        solicitudEquipoService.solicitarAcceso(otroPrivadoId, beaId);
        solicitudEquipoService.aceptarSolicitud(solicitudId);

        // WHEN, THEN
        // cada error lleva su código y el texto en español de siempre
        compruebaCodigo(catchThrowableOfType(() -> solicitudEquipoService.solicitarAcceso(12345L, beaId),
                        SolicitudEquipoServiceException.class),
                "equipo.error.noExiste", "Equipo 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> solicitudEquipoService.solicitarAcceso(privadoId, 12345L),
                        SolicitudEquipoServiceException.class),
                "equipo.error.usuarioNoExiste", "Usuario 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> solicitudEquipoService.solicitarAcceso(publicoId, beaId),
                        SolicitudEquipoServiceException.class),
                "solicitud.error.equipoPublico",
                "El equipo " + publicoId + " es público, no hace falta solicitar acceso");
        compruebaCodigo(catchThrowableOfType(() -> solicitudEquipoService.solicitarAcceso(privadoId, beaId),
                        SolicitudEquipoServiceException.class),
                "solicitud.error.yaMiembro", "Ya perteneces a este equipo");
        compruebaCodigo(catchThrowableOfType(() -> solicitudEquipoService.solicitarAcceso(otroPrivadoId, beaId),
                        SolicitudEquipoServiceException.class),
                "solicitud.error.yaPendiente", "Ya tienes una solicitud pendiente en este equipo");
        compruebaCodigo(catchThrowableOfType(() -> solicitudEquipoService.rechazarSolicitud(12345L),
                        SolicitudEquipoServiceException.class),
                "solicitud.error.noExiste", "Solicitud 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> solicitudEquipoService.rechazarSolicitud(solicitudId),
                        SolicitudEquipoServiceException.class),
                "solicitud.error.yaResuelta", "La solicitud " + solicitudId + " ya está resuelta");
    }
}
