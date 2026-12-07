package madstodolist.service;

import madstodolist.dto.EquipoData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.Equipo;
import madstodolist.repository.EquipoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class EquipoPasswordServiceTest {

    @Autowired
    EquipoService equipoService;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoRepository equipoRepository;

    //Devuelve el id del usuario que se registra
    private Long creaUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private Long creaAdministrador(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        usuario.setAdmin(true);
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void equipoCreadoConPasswordEsPrivadoYLaGuardaHasheada() {

        Long idLider = creaUsuario("lider@ua");

        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");


        //El DTO dice que es privado, pero no expone la contraseña
        assertThat(equipo.isPrivado()).isTrue();

        //Y en la base de datos no está en claro, sino hasheada con BCrypt
        Equipo equipoBd = equipoRepository.findById(equipo.getId()).orElse(null);
        assertThat(equipoBd.getPassword()).isNotEqualTo("secreta");
        assertThat(equipoBd.getPassword()).startsWith("$2a$");
    }

    @Test
    public void equipoCreadoSinPasswordEsPublico() {

        Long idLider = creaUsuario("lider@ua");

        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, null);

        assertThat(equipo.isPrivado()).isFalse();
    }

    @Test
    public void crearEquipoPrivadoConPasswordVaciaLanzaExcepcion() {

        Long idLider = creaUsuario("lider@ua");

        assertThatThrownBy(() -> equipoService.crearEquipo("Proyecto 1", idLider, "   "))
                .isInstanceOf(EquipoServiceException.class);
    }

    @Test
    public void unirseAEquipoPrivadoConLaPasswordCorrecta() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");

        equipoService.unirseAEquipo(equipo.getId(), idUsuario, "secreta");

        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idUsuario)).isTrue();
    }

    @Test
    public void unirseAEquipoPrivadoConPasswordIncorrectaLanzaExcepcion() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");

        assertThatThrownBy(() -> equipoService.unirseAEquipo(equipo.getId(), idUsuario, "otra"))
                .isInstanceOf(EquipoServiceException.class);
        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idUsuario)).isFalse();
    }

    @Test
    public void unirseAEquipoPublicoNoNecesitaPassword() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, null);

        equipoService.unirseAEquipo(equipo.getId(), idUsuario, null);

        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idUsuario)).isTrue();
    }

    @Test
    public void administradorDeLaAplicacionEntraEnEquipoPrivadoSinPassword() {

        Long idLider = creaUsuario("lider@ua");
        Long idAdmin = creaAdministrador("admin@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");

        equipoService.unirseAEquipo(equipo.getId(), idAdmin, null);

        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idAdmin)).isTrue();
    }

    @Test
    public void editarEquipoPrivadoSinEscribirPasswordMantieneLaAnterior() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");

        //El líder edita el equipo dejando el campo de la contraseña en blanco
        equipoService.actualizarPrivacidadEquipo(equipo.getId(), true, "");

        //La contraseña de antes sigue sirviendo
        equipoService.unirseAEquipo(equipo.getId(), idUsuario, "secreta");
        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idUsuario)).isTrue();
    }

    @Test
    public void pasarEquipoAPublicoQuitaLaPassword() {

        Long idLider = creaUsuario("lider@ua");
        Long idUsuario = creaUsuario("user@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, "secreta");

        equipoService.actualizarPrivacidadEquipo(equipo.getId(), false, null);

        assertThat(equipoService.recuperarEquipo(equipo.getId()).isPrivado()).isFalse();
        equipoService.unirseAEquipo(equipo.getId(), idUsuario, null);
        assertThat(equipoService.esMiembroDeEquipo(equipo.getId(), idUsuario)).isTrue();
    }

    @Test
    public void pasarEquipoPublicoAPrivadoSinPasswordLanzaExcepcion() {

        Long idLider = creaUsuario("lider@ua");
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1", idLider, null);

        assertThatThrownBy(() -> equipoService.actualizarPrivacidadEquipo(equipo.getId(), true, null))
                .isInstanceOf(EquipoServiceException.class);
    }
}