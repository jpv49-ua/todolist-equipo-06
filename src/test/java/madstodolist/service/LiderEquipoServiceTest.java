package madstodolist.service;

import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class LiderEquipoServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    TareaService tareaService;

    private Long addUsuarioBD(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void elCreadorDelEquipoEsSuLiderYSuPrimerMiembro() {

        Long anaId = addUsuarioBD("ana@ua", "Ana García");

        EquipoData equipo = equipoService.crearEquipo("Proyecto Web", anaId);

        //Queda como líder y como miembro
        assertThat(equipo.getAdministradorId()).isEqualTo(anaId);
        assertThat(equipoService.esAdministradorDeEquipo(equipo.getId(), anaId)).isTrue();
        assertThat(equipoService.usuariosEquipo(equipo.getId())).hasSize(1);
    }

    @Test
    public void unMiembroNormalNoEsLider() {

        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);

        //Solo es lider quien lo creó
        assertThat(equipoService.esAdministradorDeEquipo(equipoId, luisId)).isFalse();
    }

    @Test
    public void cambiarAdministradorCedeElLiderazgo() {

        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);

        //Ana cede el liderazgo a Luis
        equipoService.cambiarAdministrador(equipoId, luisId);

        //Luis es el líder y Ana ya no
        assertThat(equipoService.esAdministradorDeEquipo(equipoId, luisId)).isTrue();
        assertThat(equipoService.esAdministradorDeEquipo(equipoId, anaId)).isFalse();
    }

    @Test
    public void noSePuedeCederElLiderazgoAQuienNoEsMiembro() {

        //Un equipo y alguien de fuera
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long ajenoId = addUsuarioBD("ajeno@ua", "Juan Ajeno");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();

        assertThatThrownBy(() -> equipoService.cambiarAdministrador(equipoId, ajenoId))
                .isInstanceOf(EquipoServiceException.class);
    }

    @Test
    public void elLiderNoPuedeSalirDelEquipo() {

        //Un equipo con su líder dentro
        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();

        assertThatThrownBy(() -> equipoService.eliminarUsuarioDeEquipo(equipoId, anaId))
                .isInstanceOf(EquipoServiceException.class);
        assertThat(equipoService.usuariosEquipo(equipoId)).hasSize(1);
    }

    @Test
    public void trasCederElLiderazgoElAnteriorLiderYaPuedeSalir() {

        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);

        //Cede y sale
        equipoService.cambiarAdministrador(equipoId, luisId);
        equipoService.eliminarUsuarioDeEquipo(equipoId, anaId);

        //El equipo se queda con Luis
        assertThat(equipoService.usuariosEquipo(equipoId)).hasSize(1);
        assertThat(equipoService.esMiembroDeEquipo(equipoId, anaId)).isFalse();
    }

    @Test
    public void alSalirDelEquipoSusTareasQuedanSinAsignar() {

        Long anaId = addUsuarioBD("ana@ua", "Ana García");
        Long luisId = addUsuarioBD("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto Web", anaId).getId();
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        tareaService.nuevaTareaEquipo(equipoId, luisId, "Cortar la cebolla");

        //Luis sale del equipo
        equipoService.eliminarUsuarioDeEquipo(equipoId, luisId);

        //La tarea sigue en el equipo, pero sin responsable
        List<TareaData> tareas = tareaService.allTareasEquipo(equipoId);
        assertThat(tareas).hasSize(1);
        assertThat(tareas.get(0).getUsuarioId()).isNull();
    }
}