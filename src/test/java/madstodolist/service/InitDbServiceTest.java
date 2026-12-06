package madstodolist.service;

import madstodolist.model.Usuario;
import madstodolist.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.context.jdbc.Sql.ExecutionPhase.AFTER_TEST_METHOD;

// Comprueba que al arrancar con el perfil dev InitDbService carga los datos de prueba
// (los mismos que sql/datos-prueba-1.4.0.sql). Si alguien cambia una entidad y los datos
// de prueba dejan de ser válidos, la aplicación no arrancaría en dev y este test falla.
//
// Hay un solo método porque InitDbService carga los datos una vez, al crear el contexto.
// Después se limpia la base de datos para no dejar los datos a los demás tests.
@SpringBootTest
@ActiveProfiles("dev")
@Sql(scripts = "/clean-db.sql", executionPhase = AFTER_TEST_METHOD)
public class InitDbServiceTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private UsuarioRepository usuarioRepository;

    private int contar(String sql) {
        return jdbcTemplate.queryForObject(sql, Integer.class);
    }

    @Test
    public void elPerfilDevCargaLosDatosDePrueba() {
        // Cantidades
        assertThat(contar("SELECT COUNT(*) FROM usuarios")).isEqualTo(6);
        assertThat(contar("SELECT COUNT(*) FROM equipos")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM equipo_usuario")).isEqualTo(8);
        assertThat(contar("SELECT COUNT(*) FROM categorias")).isEqualTo(9);
        assertThat(contar("SELECT COUNT(*) FROM tareas")).isEqualTo(43);

        // Tareas de equipo sin asignar (para la columna «Sin asignar» del reparto)
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE equipo_id IS NOT NULL AND usuario_id IS NULL")).isEqualTo(4);
        // Tareas en los tres estados y destacadas
        assertThat(contar("SELECT COUNT(DISTINCT estado) FROM tareas")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE destacada = TRUE")).isEqualTo(10);

        // Usuarios con los que se entra en la aplicación
        Usuario user = usuarioRepository.findByEmail("user@ua").orElseThrow();
        assertThat(user.getPassword()).isEqualTo("123");
        assertThat(user.isAdmin()).isFalse();

        Usuario admin = usuarioRepository.findByEmail("admin@ua").orElseThrow();
        assertThat(admin.getPassword()).isEqualTo("admin");
        assertThat(admin.isAdmin()).isTrue();
        // El administrador también tiene tareas personales
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE usuario_id = " + admin.getId() + " AND equipo_id IS NULL"))
                .isEqualTo(5);

        assertThat(usuarioRepository.findByEmail("bloqueado@ua").orElseThrow().isBloqueado()).isTrue();
    }
}
