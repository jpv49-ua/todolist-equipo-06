package madstodolist.service;

import madstodolist.dto.UsuarioData;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import madstodolist.dto.EquipoData;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Set;
import java.util.List;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class EquipoServiceTest {

    @Autowired
    EquipoService equipoService;

    @Autowired
    UsuarioService usuarioService;

    @Test
    public void crearRecuperarEquipo() {
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");
        assertThat(equipo.getId()).isNotNull();

        EquipoData equipoBd = equipoService.recuperarEquipo(equipo.getId());
        assertThat(equipoBd).isNotNull();
        assertThat(equipoBd.getNombre()).isEqualTo("Proyecto 1");
    }

    @Test
    public void listadoEquiposOrdenAlfabetico() {
        // GIVEN
        // Dos equipos en la base de datos
        equipoService.crearEquipo("Proyecto BBB");
        equipoService.crearEquipo("Proyecto AAA");

        // WHEN
        // Recuperamos los equipos
        List<EquipoData> equipos = equipoService.findAllOrdenadoPorNombre();

        // THEN
        // Los equipos están ordenados por nombre
        assertThat(equipos).hasSize(2);
        assertThat(equipos.get(0).getNombre()).isEqualTo("Proyecto AAA");
        assertThat(equipos.get(1).getNombre()).isEqualTo("Proyecto BBB");
    }

    @Test
    public void añadirUsuarioAEquipo() {
        // GIVEN
        // Un usuario y un equipo en la base de datos
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");

        // WHEN
        // Añadimos el usuario al equipo
        equipoService.añadirUsuarioAEquipo(equipo.getId(), usuario.getId());

        // THEN
        // El usuario pertenece al equipo
        List<UsuarioData> usuarios = equipoService.usuariosEquipo(equipo.getId());
        assertThat(usuarios).hasSize(1);
        assertThat(usuarios.get(0).getEmail()).isEqualTo("user@ua");
    }

    @Test
    public void recuperarEquiposDeUsuario() {
        // GIVEN
        // Un usuario y dos equipos en la base de datos
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);
        EquipoData equipo1 = equipoService.crearEquipo("Proyecto 1");
        EquipoData equipo2 = equipoService.crearEquipo("Proyecto 2");
        equipoService.añadirUsuarioAEquipo(equipo1.getId(), usuario.getId());
        equipoService.añadirUsuarioAEquipo(equipo2.getId(), usuario.getId());

        // WHEN
        // Recuperamos los equipos del usuario
        List<EquipoData> equipos = equipoService.equiposUsuario(usuario.getId());

        // THEN
        // El usuario pertenece a los dos equipos
        assertThat(equipos).hasSize(2);
        assertThat(equipos.get(0).getNombre()).isEqualTo("Proyecto 1");
        assertThat(equipos.get(1).getNombre()).isEqualTo("Proyecto 2");
    }

    @Test
    public void eliminarUsuarioDeEquipo() {
        // GIVEN
        // Un usuario que pertenece a un equipo
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");
        equipoService.añadirUsuarioAEquipo(equipo.getId(), usuario.getId());

        // WHEN
        // Eliminamos el usuario del equipo
        equipoService.eliminarUsuarioDeEquipo(equipo.getId(), usuario.getId());

        // THEN
        // El usuario ya no pertenece al equipo y el equipo ya no aparece en los del usuario
        assertThat(equipoService.usuariosEquipo(equipo.getId())).isEmpty();
        assertThat(equipoService.equiposUsuario(usuario.getId())).isEmpty();
    }

    @Test
    public void crearEquipoConNombreVacioLanzaExcepcion() {
        assertThatThrownBy(() -> equipoService.crearEquipo(""))
                .isInstanceOf(EquipoServiceException.class);
        assertThatThrownBy(() -> equipoService.crearEquipo("   "))
                .isInstanceOf(EquipoServiceException.class);
        assertThatThrownBy(() -> equipoService.crearEquipo(null))
                .isInstanceOf(EquipoServiceException.class);
    }

    @Test
    public void añadirUsuarioQueYaPerteneceAlEquipoLanzaExcepcion() {
        // GIVEN
        // Un usuario que ya pertenece a un equipo
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        UsuarioData usuarioBd = usuarioService.registrar(usuario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");
        equipoService.añadirUsuarioAEquipo(equipo.getId(), usuarioBd.getId());

        // WHEN, THEN
        // Añadirlo de nuevo lanza una excepción y sigue habiendo un solo usuario
        assertThatThrownBy(() -> equipoService.añadirUsuarioAEquipo(equipo.getId(), usuarioBd.getId()))
                .isInstanceOf(EquipoServiceException.class);
        assertThat(equipoService.usuariosEquipo(equipo.getId())).hasSize(1);
    }

    @Test
    public void eliminarUsuarioQueNoPerteneceAlEquipoLanzaExcepcion() {
        // GIVEN
        // Un usuario y un equipo sin relación entre ellos
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        UsuarioData usuarioBd = usuarioService.registrar(usuario);
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");

        // WHEN, THEN
        // Eliminar al usuario del equipo lanza una excepción
        assertThatThrownBy(() -> equipoService.eliminarUsuarioDeEquipo(equipo.getId(), usuarioBd.getId()))
                .isInstanceOf(EquipoServiceException.class);
    }

    @Test
    public void modificarNombreEquipo() {
        // GIVEN
        // Un equipo en la base de datos
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");

        // WHEN
        // Modificamos su nombre
        EquipoData modificado = equipoService.modificarNombreEquipo(equipo.getId(), "Proyecto 2");

        // THEN
        // El equipo recuperado tiene el nuevo nombre
        assertThat(modificado.getNombre()).isEqualTo("Proyecto 2");
        assertThat(equipoService.recuperarEquipo(equipo.getId()).getNombre()).isEqualTo("Proyecto 2");
    }

    @Test
    public void modificarNombreEquipoConNombreVacioLanzaExcepcion() {
        // GIVEN
        // Un equipo en la base de datos
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");

        // WHEN, THEN
        // Modificar su nombre por uno vacío lanza una excepción y el nombre no cambia
        assertThatThrownBy(() -> equipoService.modificarNombreEquipo(equipo.getId(), ""))
                .isInstanceOf(EquipoServiceException.class);
        assertThatThrownBy(() -> equipoService.modificarNombreEquipo(equipo.getId(), "   "))
                .isInstanceOf(EquipoServiceException.class);
        assertThatThrownBy(() -> equipoService.modificarNombreEquipo(equipo.getId(), null))
                .isInstanceOf(EquipoServiceException.class);
        assertThat(equipoService.recuperarEquipo(equipo.getId()).getNombre()).isEqualTo("Proyecto 1");
    }

    @Test
    public void modificarNombreEquipoInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> equipoService.modificarNombreEquipo(1L, "Proyecto 2"))
                .isInstanceOf(EquipoServiceException.class);
    }

    @Test
    public void eliminarEquipo() {
        // GIVEN
        // Dos equipos en la base de datos
        EquipoData equipo1 = equipoService.crearEquipo("Proyecto 1");
        equipoService.crearEquipo("Proyecto 2");

        // WHEN
        // Eliminamos el primero
        equipoService.eliminarEquipo(equipo1.getId());

        // THEN
        // Solo queda el segundo y el primero ya no se puede recuperar
        List<EquipoData> equipos = equipoService.findAllOrdenadoPorNombre();
        assertThat(equipos).hasSize(1);
        assertThat(equipos.get(0).getNombre()).isEqualTo("Proyecto 2");
        assertThatThrownBy(() -> equipoService.recuperarEquipo(equipo1.getId()))
                .isInstanceOf(EquipoServiceException.class);
    }

    @Test
    public void eliminarEquipoConMiembrosNoEliminaALosUsuarios() {
        // GIVEN
        // Un usuario que pertenece a dos equipos
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        usuario = usuarioService.registrar(usuario);
        EquipoData equipo1 = equipoService.crearEquipo("Proyecto 1");
        EquipoData equipo2 = equipoService.crearEquipo("Proyecto 2");
        equipoService.añadirUsuarioAEquipo(equipo1.getId(), usuario.getId());
        equipoService.añadirUsuarioAEquipo(equipo2.getId(), usuario.getId());

        // WHEN
        // Eliminamos el primer equipo
        equipoService.eliminarEquipo(equipo1.getId());

        // THEN
        // El usuario sigue existiendo y solo pertenece al segundo equipo
        assertThat(usuarioService.findById(usuario.getId())).isNotNull();
        List<EquipoData> equipos = equipoService.equiposUsuario(usuario.getId());
        assertThat(equipos).hasSize(1);
        assertThat(equipos.get(0).getNombre()).isEqualTo("Proyecto 2");
    }

    @Test
    public void eliminarEquipoInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> equipoService.eliminarEquipo(1L))
                .isInstanceOf(EquipoServiceException.class);
    }

    @Test
    public void comprobarExcepciones() {
        // Comprobamos las excepciones lanzadas por los métodos
        // recuperarEquipo, añadirUsuarioAEquipo, usuariosEquipo y equiposUsuario
        assertThatThrownBy(() -> equipoService.recuperarEquipo(1L))
                .isInstanceOf(EquipoServiceException.class);
        assertThatThrownBy(() -> equipoService.añadirUsuarioAEquipo(1L, 1L))
                .isInstanceOf(EquipoServiceException.class);
        assertThatThrownBy(() -> equipoService.usuariosEquipo(1L))
                .isInstanceOf(EquipoServiceException.class);
        assertThatThrownBy(() -> equipoService.equiposUsuario(1L))
                .isInstanceOf(EquipoServiceException.class);

        // Creamos un equipo pero no un usuario y comprobamos que también se lanza una excepción
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");
        assertThatThrownBy(() -> equipoService.añadirUsuarioAEquipo(equipo.getId(), 1L))
                .isInstanceOf(EquipoServiceException.class);
    }

    @Autowired
    CategoriaService categoriaService;

    @Test
    public void eliminarEquipoConCategoriasEliminaTambienSusCategorias() {
        // GIVEN un equipo con una categoría
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");
        categoriaService.nuevaCategoriaEquipo(equipo.getId(), "Backend");

        // WHEN se elimina el equipo
        equipoService.eliminarEquipo(equipo.getId());

        // THEN el equipo ya no existe
        assertThat(equipoService.findAllOrdenadoPorNombre()).isEmpty();
    }

    @Autowired
    TareaService tareaService;

    @Test
    public void eliminarEquipoConTareasEliminaTambienSusTareas() {
        // GIVEN un equipo con dos tareas (una con categoría) y un miembro con una tarea personal
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");
        Long usuarioId = usuarioService.registrar(usuario).getId();
        EquipoData equipo = equipoService.crearEquipo("Proyecto 1");
        equipoService.añadirUsuarioAEquipo(equipo.getId(), usuarioId);
        Long tarea1 = tareaService.nuevaTareaEquipo(equipo.getId(), usuarioId, "Diseño").getId();
        Long tarea2 = tareaService.nuevaTareaEquipo(equipo.getId(), null, "Pruebas").getId();
        Long categoriaId = categoriaService.nuevaCategoriaEquipo(equipo.getId(), "Backend").getId();
        tareaService.asignaCategorias(tarea2, Set.of(categoriaId));
        Long personal = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();

        // WHEN se elimina el equipo
        equipoService.eliminarEquipo(equipo.getId());

        // THEN el equipo y sus tareas ya no existen, pero la tarea personal sí
        assertThat(equipoService.findAllOrdenadoPorNombre()).isEmpty();
        assertThat(tareaService.findById(tarea1)).isNull();
        assertThat(tareaService.findById(tarea2)).isNull();
        assertThat(tareaService.findById(personal)).isNotNull();
    }

    // ---------- Buscar equipos por nombre ----------

    @Test
    public void buscarEquiposPorNombreSinDistinguirMayusculasNiTildes() {
        equipoService.crearEquipo("Proyecto Web");
        equipoService.crearEquipo("App Móvil");
        equipoService.crearEquipo("Marketing");

        assertThat(equipoService.buscarEquipos("MOVIL")).extracting(EquipoData::getNombre).containsExactly("App Móvil");
        assertThat(equipoService.buscarEquipos("e")).extracting(EquipoData::getNombre)
                .containsExactly("Marketing", "Proyecto Web");
        // Sin texto, todos, ordenados por nombre
        assertThat(equipoService.buscarEquipos("  ")).extracting(EquipoData::getNombre)
                .containsExactly("App Móvil", "Marketing", "Proyecto Web");
        assertThat(equipoService.buscarEquipos(null)).hasSize(3);
        assertThat(equipoService.buscarEquipos("diseño")).isEmpty();
    }
}
