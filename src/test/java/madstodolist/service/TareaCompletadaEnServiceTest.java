package madstodolist.service;

import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

// Cuándo se completó cada tarea (completadaEn): se rellena al pasar a Hecha y se borra al reabrirla
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaCompletadaEnServiceTest {

    private static final LocalDateTime HACE_TIEMPO = LocalDateTime.of(2026, 1, 15, 10, 30);

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    JdbcTemplate jdbc;

    private Long addUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre("Ana García");
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void unaTareaNuevaNoEstaCompletada() {
        // GIVEN / WHEN se crea una tarea
        Long ana = addUsuario("ana@ua");
        Long id = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();

        // THEN no tiene fecha de completado
        assertThat(tareaService.findById(id).getCompletadaEn()).isNull();
    }

    @Test
    public void alPasarAHechaConCambiaEstadoTareaTomaLaFechaDelCambio() {
        // GIVEN una tarea por hacer
        Long ana = addUsuario("ana@ua");
        Long id = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();

        // WHEN pasa a Hecha
        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.DONE);

        // THEN se completó cuando cambió por última vez
        TareaData tarea = tareaService.findById(id);
        assertThat(tarea.getCompletadaEn()).isNotNull();
        assertThat(tarea.getCompletadaEn()).isEqualTo(tarea.getActualizadaEn());
    }

    @Test
    public void alPasarAHechaDesdeElTableroConMueveTareaTambien() {
        // GIVEN una tarea de equipo por hacer
        Long ana = addUsuario("ana@ua");
        Long equipo = equipoService.crearEquipo("Proyecto", ana).getId();
        Long id = tareaService.nuevaTareaEquipo(equipo, Set.of(ana), "Crear la API", ana).getId();

        // WHEN se arrastra a la columna Hecha del tablero
        tareaService.mueveTarea(id, EstadoTareaEnum.DONE, null);

        // THEN tiene fecha de completado
        TareaData tarea = tareaService.findById(id);
        assertThat(tarea.getCompletadaEn()).isNotNull();
        assertThat(tarea.getCompletadaEn()).isEqualTo(tarea.getActualizadaEn());
    }

    @Test
    public void alReabrirlaVuelveANull() {
        // GIVEN una tarea hecha
        Long ana = addUsuario("ana@ua");
        Long id = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.DONE);

        // WHEN pasa a En progreso, y otra vez a Hecha y luego a Descartada
        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.IN_PROGRESS);

        // THEN deja de estar completada
        assertThat(tareaService.findById(id).getCompletadaEn()).isNull();

        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.DONE);
        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.DESCARTADA);
        assertThat(tareaService.findById(id).getCompletadaEn()).isNull();
    }

    @Test
    public void siYaEstabaHechaNoCambiaAunqueSeEditeLaTarea() {
        // GIVEN una tarea hecha hace tiempo
        Long ana = addUsuario("ana@ua");
        Long id = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.DONE);
        jdbc.update("UPDATE tareas SET completada_en = ? WHERE id = ?", HACE_TIEMPO, id);

        // WHEN se le cambia el título y se vuelve a marcar como hecha
        tareaService.modificaTarea(id, "Comprar pan integral");
        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.DONE);

        // THEN sigue completada en la misma fecha, aunque haya cambiado después
        TareaData tarea = tareaService.findById(id);
        assertThat(tarea.getCompletadaEn()).isEqualTo(HACE_TIEMPO);
        assertThat(tarea.getActualizadaEn()).isAfter(HACE_TIEMPO);
    }

    @Test
    public void laSiguienteRepeticionDeUnaTareaRecurrenteNoEstaCompletada() {
        // GIVEN una tarea semanal
        Long ana = addUsuario("ana@ua");
        Long id = tareaService.nuevaTareaUsuario(ana, "Regar las plantas").getId();
        tareaService.asignaFechas(id, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1));
        tareaService.asignaRecurrencia(id, RecurrenciaTareaEnum.SEMANAL);

        // WHEN se completa (y se crea la siguiente repetición)
        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.DONE);

        // THEN la completada tiene fecha y la nueva no
        assertThat(tareaService.findById(id).getCompletadaEn()).isNotNull();
        TareaData nueva = tareaService.allTareasUsuario(ana).stream()
                .filter(t -> !t.getId().equals(id)).findFirst().orElseThrow();
        assertThat(nueva.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(nueva.getCompletadaEn()).isNull();
    }

    @Test
    public void restauraTareaConservaLaFechaDeCompletado() {
        // GIVEN una tarea hecha hace tiempo, que se borra
        Long ana = addUsuario("ana@ua");
        Long id = tareaService.nuevaTareaUsuario(ana, "Comprar pan").getId();
        tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.DONE);
        jdbc.update("UPDATE tareas SET completada_en = ? WHERE id = ?", HACE_TIEMPO, id);
        TareaData copia = tareaService.findById(id);
        tareaService.borraTarea(id);

        // WHEN se deshace el borrado
        TareaData restaurada = tareaService.restauraTarea(copia);

        // THEN conserva su fecha de completado
        assertThat(tareaService.findById(restaurada.getId()).getCompletadaEn()).isEqualTo(HACE_TIEMPO);
    }
}
