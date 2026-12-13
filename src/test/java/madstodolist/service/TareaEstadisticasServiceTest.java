package madstodolist.service;

import madstodolist.dto.EstadisticasEquipo;
import madstodolist.dto.EstadisticasMiembro;
import madstodolist.dto.EstadisticasTareas;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Estadísticas de tareas pendientes, hechas y descartadas, personales y de equipo
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaEstadisticasServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    private Long tareaPersonal(Long usuario, String titulo, EstadoTareaEnum estado) {
        Long id = tareaService.nuevaTareaUsuario(usuario, titulo).getId();
        tareaService.cambiaEstadoTarea(id, estado);
        return id;
    }

    private Long tareaEquipo(Long equipo, Set<Long> responsables, String titulo, EstadoTareaEnum estado) {
        Long id = tareaService.nuevaTareaEquipo(equipo, responsables, titulo, null).getId();
        tareaService.cambiaEstadoTarea(id, estado);
        return id;
    }

    // Equipo con Marta, Ana y Luis (añadidos en ese orden, para comprobar que se ordenan)
    class Escenario {
        Long marta = addUsuario("marta@ua", "Marta López");
        Long ana = addUsuario("ana@ua", "Ana García");
        Long luis = addUsuario("luis@ua", "luis Pérez");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, marta);
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            equipoService.añadirUsuarioAEquipo(equipo, luis);
        }
    }

    @Test
    public void estadisticasUsuarioCuentaSusTareasPorEstado() {
        // GIVEN un usuario con tareas en todos los estados
        Long ana = addUsuario("ana@ua", "Ana García");
        tareaPersonal(ana, "Comprar pan", EstadoTareaEnum.TODO);
        tareaPersonal(ana, "Estudiar", EstadoTareaEnum.IN_PROGRESS);
        tareaPersonal(ana, "Lavar el coche", EstadoTareaEnum.DONE);
        tareaPersonal(ana, "Pintar", EstadoTareaEnum.DESCARTADA);

        // WHEN se piden sus estadísticas
        EstadisticasTareas estadisticas = tareaService.estadisticasUsuario(ana);

        // THEN cuentan todas, también las hechas y las descartadas
        assertThat(estadisticas.getPendientes()).isEqualTo(2);
        assertThat(estadisticas.getHechas()).isEqualTo(1);
        assertThat(estadisticas.getDescartadas()).isEqualTo(1);
        assertThat(estadisticas.getPorcentajeHechas()).isEqualTo(33);
    }

    @Test
    public void estadisticasUsuarioSoloCuentaSusTareasPersonales() {
        // GIVEN un usuario con una tarea personal y otra de equipo de la que es responsable
        Escenario e = new Escenario();
        tareaPersonal(e.ana, "Comprar pan", EstadoTareaEnum.DONE);
        tareaEquipo(e.equipo, Set.of(e.ana), "Crear la API", EstadoTareaEnum.TODO);
        // Y otro usuario con sus propias tareas
        tareaPersonal(e.luis, "Estudiar", EstadoTareaEnum.TODO);

        // WHEN se piden sus estadísticas
        EstadisticasTareas estadisticas = tareaService.estadisticasUsuario(e.ana);

        // THEN solo cuenta su tarea personal
        assertThat(estadisticas.getPendientes()).isZero();
        assertThat(estadisticas.getHechas()).isEqualTo(1);
        assertThat(estadisticas.getPorcentajeHechas()).isEqualTo(100);
    }

    @Test
    public void estadisticasUsuarioSinTareasEstaVacia() {
        // GIVEN un usuario sin tareas
        Long ana = addUsuario("ana@ua", "Ana García");

        // WHEN / THEN sus estadísticas están vacías
        assertThat(tareaService.estadisticasUsuario(ana).isVacia()).isTrue();
    }

    @Test
    public void estadisticasEquipoGlobalPorMiembroYSinAsignar() {
        // GIVEN un equipo con tareas de Ana, de Luis, compartidas y sin asignar
        Escenario e = new Escenario();
        tareaEquipo(e.equipo, Set.of(e.ana), "Crear la API", EstadoTareaEnum.DONE);
        tareaEquipo(e.equipo, Set.of(e.ana, e.luis), "Diseñar la BD", EstadoTareaEnum.IN_PROGRESS);
        tareaEquipo(e.equipo, Set.of(e.luis), "Documentar", EstadoTareaEnum.DESCARTADA);
        tareaEquipo(e.equipo, Set.of(), "Desplegar", EstadoTareaEnum.TODO);
        tareaEquipo(e.equipo, Set.of(), "Revisar", EstadoTareaEnum.DONE);

        // WHEN se piden sus estadísticas
        EstadisticasEquipo estadisticas = tareaService.estadisticasEquipo(e.equipo);

        // THEN el global cuenta cada tarea una sola vez
        assertThat(estadisticas.getGlobal().getPendientes()).isEqualTo(2);
        assertThat(estadisticas.getGlobal().getHechas()).isEqualTo(2);
        assertThat(estadisticas.getGlobal().getDescartadas()).isEqualTo(1);

        // Y la compartida cuenta en Ana y en Luis
        EstadisticasMiembro ana = miembro(estadisticas, e.ana);
        assertThat(ana.getEstadisticas().getPendientes()).isEqualTo(1);
        assertThat(ana.getEstadisticas().getHechas()).isEqualTo(1);
        EstadisticasMiembro luis = miembro(estadisticas, e.luis);
        assertThat(luis.getEstadisticas().getPendientes()).isEqualTo(1);
        assertThat(luis.getEstadisticas().getHechas()).isZero();
        assertThat(luis.getEstadisticas().getDescartadas()).isEqualTo(1);
        // Marta no tiene tareas
        assertThat(miembro(estadisticas, e.marta).getEstadisticas().isVacia()).isTrue();

        // Y las que no tienen responsable van a «Sin asignar»
        assertThat(estadisticas.getSinAsignar().getPendientes()).isEqualTo(1);
        assertThat(estadisticas.getSinAsignar().getHechas()).isEqualTo(1);
    }

    @Test
    public void lasTareasDeResponsablesSoloDeGitHubCuentanEnElGlobalPeroNoSonSinAsignar() {
        // GIVEN una tarea cuyo único responsable es un assignee de GitHub que no es del equipo
        Escenario e = new Escenario();
        Long idTarea = tareaEquipo(e.equipo, Set.of(), "Crear la API", EstadoTareaEnum.TODO);
        tareaService.ponResponsablesGitHub(idTarea, List.of("pepe-gh"));

        // WHEN se piden las estadísticas del equipo
        EstadisticasEquipo estadisticas = tareaService.estadisticasEquipo(e.equipo);

        // THEN cuenta en el global, pero no en «Sin asignar» (está asignada, como en el reparto)
        // ni en ningún miembro
        assertThat(estadisticas.getGlobal().getPendientes()).isEqualTo(1);
        assertThat(estadisticas.getSinAsignar().isVacia()).isTrue();
        assertThat(estadisticas.getMiembros())
                .allSatisfy(m -> assertThat(m.getEstadisticas().isVacia()).isTrue());
    }

    @Test
    public void losMiembrosVanPorNombreYElUsuarioIndicadoPrimero() {
        // GIVEN un equipo con Marta, Ana y luis (en minúscula)
        Escenario e = new Escenario();

        // WHEN se piden las estadísticas sin usuario y con Marta como usuario logeado
        List<EstadisticasMiembro> porNombre = tareaService.estadisticasEquipo(e.equipo).getMiembros();
        List<EstadisticasMiembro> conMarta = tareaService.estadisticasEquipo(e.equipo, e.marta).getMiembros();

        // THEN van por nombre sin distinguir mayúsculas, y Marta la primera cuando es ella
        assertThat(porNombre).extracting(m -> m.getUsuario().getId()).containsExactly(e.ana, e.luis, e.marta);
        assertThat(conMarta).extracting(m -> m.getUsuario().getId()).containsExactly(e.marta, e.ana, e.luis);
        assertThat(conMarta).extracting(EstadisticasMiembro::isTu).containsExactly(true, false, false);
    }

    @Test
    public void estadisticasDeUnUsuarioOEquipoQueNoExisteLanzanExcepcionConCodigo() {
        // GIVEN / WHEN / THEN un usuario o un equipo que no existen dan error con su código
        assertThatThrownBy(() -> tareaService.estadisticasUsuario(999L))
                .isInstanceOf(TareaServiceException.class)
                .extracting(ex -> ((TareaServiceException) ex).getCodigo())
                .isEqualTo("tarea.error.usuarioNoExisteEstadisticas");
        assertThatThrownBy(() -> tareaService.estadisticasEquipo(999L))
                .isInstanceOf(TareaServiceException.class)
                .extracting(ex -> ((TareaServiceException) ex).getCodigo())
                .isEqualTo("tarea.error.equipoNoExisteEstadisticas");
    }

    private static EstadisticasMiembro miembro(EstadisticasEquipo estadisticas, Long idUsuario) {
        return estadisticas.getMiembros().stream()
                .filter(m -> m.getUsuario().getId().equals(idUsuario))
                .findFirst().orElseThrow();
    }
}
