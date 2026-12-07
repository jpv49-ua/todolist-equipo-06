package madstodolist.service;

import madstodolist.dto.EquipoData;
import madstodolist.dto.SolicitudEquipoData;
import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class SolicitudEquipoServiceTest {

    @Autowired
    SolicitudEquipoService solicitudEquipoService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    UsuarioService usuarioService;

    private Long creaUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void solicitarAccesoAEquipoPrivadoDejaLaSolicitudPendiente() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");

        solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario);


        assertThat(solicitudEquipoService.tieneSolicitudPendiente(equipo.getId(), idUsuario)).isTrue();

        //Pedir acceso no te mete en el equipo
        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idUsuario)).isFalse();
    }

    @Test
    public void noSePuedeSolicitarAccesoDosVeces() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario);

        assertThatThrownBy(() -> solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario))
                .isInstanceOf(SolicitudEquipoServiceException.class);
    }

    @Test
    public void noSePuedeSolicitarAccesoAUnEquipoPublico() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, null);

        assertThatThrownBy(() -> solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario))
                .isInstanceOf(SolicitudEquipoServiceException.class);
    }

    @Test
    public void unMiembroNoPuedeSolicitarAccesoASuPropioEquipo() {

        Long idLider = creaUsuario("lider@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");

        assertThatThrownBy(() -> solicitudEquipoService.solicitarAcceso(equipo.getId(), idLider))
                .isInstanceOf(SolicitudEquipoServiceException.class);
    }

    @Test
    public void aceptarLaSolicitudMeteAlUsuarioEnElEquipo() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        SolicitudEquipoData solicitud = solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario);

        solicitudEquipoService.aceptarSolicitud(solicitud.getId());

        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idUsuario)).isTrue();

        //Y deja de estar pendiente
        assertThat(solicitudEquipoService.tieneSolicitudPendiente(equipo.getId(), idUsuario)).isFalse();
    }

    @Test
    public void rechazarLaSolicitudNoMeteAlUsuarioEnElEquipo() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        SolicitudEquipoData solicitud = solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario);

        solicitudEquipoService.rechazarSolicitud(solicitud.getId());

        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idUsuario)).isFalse();
        assertThat(solicitudEquipoService.tieneSolicitudPendiente(equipo.getId(), idUsuario)).isFalse();
    }

    @Test
    public void noSePuedeResolverDosVecesLaMismaSolicitud() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        SolicitudEquipoData solicitud = solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario);
        solicitudEquipoService.aceptarSolicitud(solicitud.getId());

        //El doble clic del líder no vuelve a procesarla
        assertThatThrownBy(() -> solicitudEquipoService.rechazarSolicitud(solicitud.getId()))
                .isInstanceOf(SolicitudEquipoServiceException.class);
    }

    @Test
    public void elLiderVeLasSolicitudesPendientesDeSuEquipo() {

        Long idLider = creaUsuario("lider@ua");
        Long idAna = creaUsuario("ana@ua");
        Long idBea = creaUsuario("bea@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        solicitudEquipoService.solicitarAcceso(equipo.getId(), idAna);
        SolicitudEquipoData deBea = solicitudEquipoService.solicitarAcceso(equipo.getId(), idBea);
        solicitudEquipoService.rechazarSolicitud(deBea.getId());

        List<SolicitudEquipoData> pendientes = solicitudEquipoService.solicitudesPendientes(equipo.getId());


        //La de Bea ya está resuelta, así que solo queda la de Ana
        assertThat(pendientes).hasSize(1);
        assertThat(pendientes.get(0).getUsuario().getEmail()).isEqualTo("ana@ua");
    }

    @Test
    public void equiposSolicitadosPorDevuelveSoloLosQueSiguenPendientes() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData uno = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        EquipoData dos = equipoService.crearEquipo("Proyecto 2", idLider, "secreta");
        solicitudEquipoService.solicitarAcceso(uno.getId(), idUsuario);
        SolicitudEquipoData enDos = solicitudEquipoService.solicitarAcceso(dos.getId(), idUsuario);
        solicitudEquipoService.aceptarSolicitud(enDos.getId());

        assertThat(solicitudEquipoService.equiposSolicitadosPor(idUsuario))
                .containsExactly(uno.getId());
    }

    @Test
    public void eliminarUnEquipoConSolicitudesNoFalla() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");
        solicitudEquipoService.solicitarAcceso(equipo.getId(), idUsuario);

        equipoService.eliminarEquipo(equipo.getId());

        assertThat(equipoService.findAllOrdenadoPorNombre()).isEmpty();
    }
}