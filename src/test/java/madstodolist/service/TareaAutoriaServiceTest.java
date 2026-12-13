package madstodolist.service;

import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

// Quién creó cada tarea y cuándo, y cuándo se cambió por última vez (como el autor y las
// fechas de una issue de GitHub; la última sirve para resolver conflictos al sincronizar)
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaAutoriaServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    JdbcTemplate jdbcTemplate;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void unaTareaPersonalLaCreaSuDuenoYTieneFechas() {
        LocalDateTime antes = LocalDateTime.now().minusSeconds(1);
        Long anaId = addUsuario("ana@ua", "Ana García");

        TareaData tarea = tareaService.nuevaTareaUsuario(anaId, "Lavar coche");

        TareaData guardada = tareaService.findById(tarea.getId());
        assertThat(guardada.getCreadaPorId()).isEqualTo(anaId);
        assertThat(guardada.getCreadaPorNombre()).isEqualTo("Ana García");
        assertThat(guardada.getCreadaEn()).isAfter(antes);
        assertThat(guardada.getActualizadaEn()).isAfter(antes);
    }

    @Test
    public void unaTareaDeEquipoLaCreaQuienLaCreaAunqueSeaParaOtro() {
        Long anaId = addUsuario("ana@ua", "Ana García");
        Long luisId = addUsuario("luis@ua", "Luis Pérez");
        Long equipoId = equipoService.crearEquipo("Proyecto").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);

        // Ana crea una tarea para Luis
        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, luisId, "Crear la API", anaId);

        assertThat(tareaService.findById(tarea.getId()).getCreadaPorId()).isEqualTo(anaId);
        assertThat(tareaService.findById(tarea.getId()).getResponsableIds()).containsExactly(luisId);
    }

    @Test
    public void cambiarUnaTareaActualizaSuFechaDeModificacionPeroNoLaDeCreacion() {
        Long anaId = addUsuario("ana@ua", "Ana García");
        Long tareaId = tareaService.nuevaTareaUsuario(anaId, "Lavar coche").getId();
        // La tarea se creó y se cambió por última vez hace un día
        LocalDateTime ayer = LocalDateTime.now().minusDays(1).withNano(0);
        jdbcTemplate.update("UPDATE tareas SET creada_en = ?, actualizada_en = ? WHERE id = ?", ayer, ayer, tareaId);

        tareaService.modificaTarea(tareaId, "Lavar el coche");

        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getActualizadaEn()).isAfter(LocalDateTime.now().minusMinutes(1));
        assertThat(tarea.getCreadaEn()).isEqualTo(ayer);
    }

    @Test
    public void deshacerElBorradoConservaElCreadorYLaFechaDeCreacion() {
        Long anaId = addUsuario("ana@ua", "Ana García");
        Long tareaId = tareaService.nuevaTareaUsuario(anaId, "Lavar coche").getId();
        LocalDateTime ayer = LocalDateTime.now().minusDays(1).withNano(0);
        jdbcTemplate.update("UPDATE tareas SET creada_en = ? WHERE id = ?", ayer, tareaId);

        TareaData copia = tareaService.borraTarea(tareaId);
        TareaData recuperada = tareaService.restauraTarea(copia);

        assertThat(recuperada.getCreadaPorId()).isEqualTo(anaId);
        assertThat(recuperada.getCreadaEn()).isEqualTo(ayer);
    }
}
