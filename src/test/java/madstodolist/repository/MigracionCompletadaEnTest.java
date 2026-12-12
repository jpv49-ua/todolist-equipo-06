package madstodolist.repository;

import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// Migración de completada_en en sql/schema-1.3.0-1.4.0.sql: añade la columna y da a las tareas
// que ya estaban hechas la fecha de su última modificación
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class MigracionCompletadaEnTest {

    private static final Path MIGRACION = Path.of("sql", "schema-1.3.0-1.4.0.sql");
    private static final String ALTER = "ALTER TABLE public.tareas ADD COLUMN completada_en timestamp;";
    private static final String UPDATE = "UPDATE public.tareas SET completada_en = actualizada_en WHERE estado = 'DONE';";

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    private List<String> lineas() throws Exception {
        return Files.readAllLines(MIGRACION, StandardCharsets.UTF_8);
    }

    @Test
    public void laMigracionAnadeLaColumnaEnUnApartadoNuevoApuntadoEnLaCabecera() throws Exception {
        // GIVEN el script de migración
        List<String> lineas = lineas();
        String texto = String.join("\n", lineas);

        // WHEN / THEN tiene el apartado 25, apuntado en la cabecera, con las dos sentencias al final
        assertThat(lineas).anyMatch(l -> l.matches("--\\s+25\\. .*completad.*"));
        int apartado = texto.indexOf("\n-- 25. ");
        assertThat(apartado).isPositive();
        String final25 = texto.substring(apartado);
        assertThat(final25).contains(ALTER, UPDATE);
        assertThat(final25.indexOf(ALTER)).isLessThan(final25.indexOf(UPDATE));
        // Y no hay ningún apartado después
        assertThat(final25.substring(1)).doesNotContain("\n-- 26. ");
    }

    @Test
    public void elUpdateDeLaMigracionSoloRellenaLasTareasHechas() throws Exception {
        // GIVEN una tarea hecha y otra por hacer, las dos sin fecha de completado (como antes de migrar)
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana@ua");
        usuario.setPassword("123");
        Long ana = usuarioService.registrar(usuario).getId();
        Long hecha = tareaService.nuevaTareaUsuario(ana, "Hecha").getId();
        tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);
        Long porHacer = tareaService.nuevaTareaUsuario(ana, "Por hacer").getId();
        jdbc.update("UPDATE tareas SET completada_en = NULL");

        // WHEN se ejecuta el UPDATE del script
        String update = lineas().stream().map(String::trim).filter(UPDATE::equals)
                .collect(Collectors.joining());
        jdbc.update(update);

        // THEN la hecha queda completada en su última modificación y la otra no
        assertThat(jdbc.queryForObject("SELECT completada_en = actualizada_en FROM tareas WHERE id = ?",
                Boolean.class, hecha)).isTrue();
        assertThat(jdbc.queryForObject("SELECT completada_en FROM tareas WHERE id = ?",
                Object.class, porHacer)).isNull();
    }
}
