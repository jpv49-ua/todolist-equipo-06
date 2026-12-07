package madstodolist.service;

import madstodolist.dto.RolEquipoData;
import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Tests de los roles de equipo (issue #36)
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class RolEquipoServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    RolEquipoService rolEquipoService;

    private Long addUsuarioBD(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void crearRolLoAsociaAlEquipo() {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();

        RolEquipoData rol = rolEquipoService.crearRol(equipoId, "Frontend");

        assertThat(rol.getId()).isNotNull();
        assertThat(rol.getNombre()).isEqualTo("Frontend");
        assertThat(rol.getEquipoId()).isEqualTo(equipoId);
        assertThat(rolEquipoService.rolesEquipo(equipoId)).hasSize(1);
    }

    @Test
    public void noSePuedenCrearDosRolesConElMismoNombreEnUnEquipo() {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        rolEquipoService.crearRol(equipoId, "Frontend");

        //Da igual cómo se escriba: no distingue mayúsculas
        assertThatThrownBy(() -> rolEquipoService.crearRol(equipoId, "frontend"))
                .isInstanceOf(RolEquipoServiceException.class);
    }

    @Test
    public void elMismoNombreDeRolSePuedeRepetirEnOtroEquipo() {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long uno = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        Long dos = equipoService.crearEquipo("App Móvil", anaId).getId();

        rolEquipoService.crearRol(uno, "Frontend");
        RolEquipoData otro = rolEquipoService.crearRol(dos, "Frontend");

        assertThat(otro.getEquipoId()).isEqualTo(dos);
    }

    @Test
    public void elNombreDelRolNoPuedeEstarVacio() {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();

        assertThatThrownBy(() -> rolEquipoService.crearRol(equipoId, "   "))
                .isInstanceOf(RolEquipoServiceException.class);
    }

    @Test
    public void asignarYQuitarUnRolAUnMiembro() {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        Long rolId = rolEquipoService.crearRol(equipoId, "Frontend").getId();

        rolEquipoService.asignarRol(rolId, luisId);
        assertThat(rolEquipoService.rolesPorMiembro(equipoId).get(luisId))
                .extracting(RolEquipoData::getNombre)
                .containsExactly("Frontend");

        rolEquipoService.quitarRol(rolId, luisId);
        assertThat(rolEquipoService.rolesPorMiembro(equipoId)).doesNotContainKey(luisId);
    }

    @Test
    public void noSePuedeAsignarUnRolAQuienNoEsMiembroDelEquipo() {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long ajenoId = addUsuarioBD("ajeno@ua", "Juan Ajeno");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        Long rolId = rolEquipoService.crearRol(equipoId, "Frontend").getId();

        assertThatThrownBy(() -> rolEquipoService.asignarRol(rolId, ajenoId))
                .isInstanceOf(RolEquipoServiceException.class);
    }

    @Test
    public void unRolPuedeEstarEnVariosMiembros() {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        Long rolId = rolEquipoService.crearRol(equipoId, "Backend").getId();

        rolEquipoService.asignarRol(rolId, anaId);
        rolEquipoService.asignarRol(rolId, luisId);

        List<RolEquipoData> roles = rolEquipoService.rolesEquipo(equipoId);
        assertThat(roles).hasSize(1);
        assertThat(roles.get(0).getMiembros())
                .extracting(UsuarioData::getId)
                .containsExactlyInAnyOrder(anaId, luisId);
    }

    @Test
    public void borrarUnRolNoExpulsaAlMiembroDelEquipo() {
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        Long rolId = rolEquipoService.crearRol(equipoId, "Frontend").getId();
        rolEquipoService.asignarRol(rolId, anaId);

        rolEquipoService.eliminarRol(rolId);

        assertThat(rolEquipoService.rolesEquipo(equipoId)).isEmpty();
        assertThat(equipoService.esMiembroDeEquipo(equipoId, anaId)).isTrue();
    }
}