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
        // Proyecto Web tiene límite de tareas en progreso, y justo las alcanza
        assertThat(contar("SELECT COUNT(*) FROM equipos WHERE limite_en_progreso = 2")).isEqualTo(1);
        assertThat(contar("SELECT COUNT(*) FROM tareas t JOIN equipos e ON t.equipo_id = e.id "
                + "WHERE e.limite_en_progreso IS NOT NULL AND t.estado = 'IN_PROGRESS'")).isEqualTo(2);
        assertThat(contar("SELECT COUNT(*) FROM equipo_usuario")).isEqualTo(8);
        // Líderes como en sql/datos-prueba-1.4.0.sql: user lidera Proyecto Web, Marta App Móvil y Luis Marketing
        assertThat(contar("SELECT COUNT(*) FROM equipos e JOIN usuarios u ON e.administrador_id = u.id WHERE "
                + "(e.nombre = 'Proyecto Web' AND u.email = 'user@ua') OR (e.nombre = 'App Móvil' AND u.email = 'marta@ua') "
                + "OR (e.nombre = 'Marketing' AND u.email = 'luis@ua')")).isEqualTo(3);
        // Roles: dos por equipo, todos con alguien, y solo en miembros de su equipo
        assertThat(contar("SELECT COUNT(*) FROM roles_equipo")).isEqualTo(6);
        assertThat(contar("SELECT COUNT(DISTINCT equipo_id) FROM roles_equipo")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM rol_usuario")).isEqualTo(8);
        assertThat(contar("SELECT COUNT(*) FROM roles_equipo r WHERE NOT EXISTS "
                + "(SELECT 1 FROM rol_usuario ru WHERE ru.fk_rol = r.id)")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM rol_usuario ru JOIN roles_equipo r ON ru.fk_rol = r.id WHERE NOT EXISTS "
                + "(SELECT 1 FROM equipo_usuario eu WHERE eu.fk_equipo = r.equipo_id AND eu.fk_usuario = ru.fk_usuario)")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM categorias")).isEqualTo(9);
        assertThat(contar("SELECT COUNT(*) FROM tareas")).isEqualTo(50);

        // Tareas de equipo sin asignar (para la columna «Sin asignar» del reparto)
        assertThat(contar("SELECT COUNT(*) FROM tareas t WHERE equipo_id IS NOT NULL "
                + "AND NOT EXISTS (SELECT 1 FROM tarea_responsable r WHERE r.fk_tarea = t.id)")).isEqualTo(4);
        // Las de equipo tienen sus responsables en tarea_responsable (una, compartida, con dos),
        // y usuario_id solo lo tienen las personales
        assertThat(contar("SELECT COUNT(*) FROM tarea_responsable")).isEqualTo(16);
        // Tres hitos (uno cerrado) y nueve tareas en alguno
        assertThat(contar("SELECT COUNT(*) FROM hitos")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM hitos WHERE cerrado = TRUE")).isEqualTo(1);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE hito_id IS NOT NULL")).isEqualTo(9);
        // Todas las de equipo tienen su sitio en el tablero, sin repetirse dentro del equipo
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE equipo_id IS NOT NULL AND posicion IS NULL")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM (SELECT equipo_id, posicion FROM tareas WHERE equipo_id IS NOT NULL "
                + "GROUP BY equipo_id, posicion HAVING COUNT(*) > 1) r")).isZero();
        assertThat(contar("SELECT COUNT(DISTINCT fk_tarea) FROM tarea_responsable")).isEqualTo(15);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE equipo_id IS NOT NULL AND usuario_id IS NOT NULL")).isZero();
        // Tareas en los tres estados y destacadas
        assertThat(contar("SELECT COUNT(DISTINCT estado) FROM tareas")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE destacada = TRUE")).isEqualTo(11);
        // Tareas de las tres prioridades y sin prioridad, para ver las etiquetas de colores
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE prioridad = 'ALTA'")).isEqualTo(12);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE prioridad = 'MEDIA'")).isEqualTo(15);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE prioridad = 'BAJA'")).isEqualTo(9);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE prioridad IS NULL")).isEqualTo(14);
        // user ve las cuatro en su lista de tareas personales
        assertThat(contar("SELECT COUNT(DISTINCT COALESCE(t.prioridad, '-')) FROM tareas t JOIN usuarios u "
                + "ON t.usuario_id = u.id WHERE u.email = 'user@ua' AND t.equipo_id IS NULL")).isEqualTo(4);
        // Todas las tareas tienen fechas, con el fin igual o posterior al inicio:
        // las hechas ya acabaron, las que están en progreso siguen abiertas hoy y
        // las pendientes empiezan más adelante
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE fecha_inicio IS NULL OR fecha_fin IS NULL")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE creada_por_id IS NULL")).isEqualTo(4);
        // 24 tareas con categoría, dos de ellas con dos
        assertThat(contar("SELECT COUNT(*) FROM tarea_categoria")).isEqualTo(26);
        assertThat(contar("SELECT COUNT(DISTINCT fk_tarea) FROM tarea_categoria")).isEqualTo(24);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE fecha_fin < fecha_inicio")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE estado = 'DONE' AND fecha_fin >= CURRENT_DATE")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE estado = 'IN_PROGRESS' "
                + "AND (fecha_inicio > CURRENT_DATE OR fecha_fin < CURRENT_DATE)")).isZero();
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE estado = 'TODO' AND fecha_inicio <= CURRENT_DATE")).isZero();
        // Tareas con subtareas (casillas «- [ ]» en la descripción): nueve, de equipo y personales,
        // en los tres estados; una con todas hechas y tres sin ninguna
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE descripcion LIKE '%- [ ] %' OR descripcion LIKE '%- [x] %'"))
                .isEqualTo(9);
        assertThat(contar("SELECT COUNT(DISTINCT estado) FROM tareas WHERE descripcion LIKE '%- [x] %' "
                + "OR descripcion LIKE '%- [ ] %'")).isEqualTo(3);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE equipo_id IS NOT NULL AND descripcion LIKE '%- [%'"))
                .isEqualTo(4);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE descripcion LIKE '%- [x] %' "
                + "AND descripcion NOT LIKE '%- [ ] %'")).isEqualTo(1);
        assertThat(contar("SELECT COUNT(*) FROM tareas WHERE descripcion LIKE '%- [ ] %' "
                + "AND descripcion NOT LIKE '%- [x] %'")).isEqualTo(3);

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
