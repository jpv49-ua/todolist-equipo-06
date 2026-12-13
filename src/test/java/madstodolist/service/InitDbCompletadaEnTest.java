package madstodolist.service;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_METHOD;

// Las tareas hechas de los datos de prueba (InitDbService, perfil dev) tienen fecha de completado.
// La propiedad de más hace que Spring cree un contexto propio, así que InitDbService carga los datos
// otra vez aunque InitDbServiceTest ya los haya borrado. Al acabar se limpia la base de datos.
@SpringBootTest(properties = "spring.application.name=initdb-completada-en")
@ActiveProfiles("dev")
@Sql(scripts = "/clean-db.sql", executionPhase = AFTER_TEST_METHOD)
public class InitDbCompletadaEnTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private int contar(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }

    @Test
    public void lasTareasHechasDeLosDatosDePruebaTienenFechaDeCompletadoYLasDemasNo() {
        // GIVEN / WHEN los datos de prueba del perfil dev
        // THEN hay tareas hechas, todas con fecha de completado, y ninguna otra la tiene
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE estado = 'DONE'")).isPositive();
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE estado = 'DONE' AND completada_en IS NULL")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE estado <> 'DONE' AND completada_en IS NOT NULL")).isZero();
    }
}
