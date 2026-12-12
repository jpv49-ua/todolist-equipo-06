package madstodolist.service;

import madstodolist.dto.CategoriaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.util.Set;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Hemos eliminado todos los @Transactional de los tests
// y usado un script para limpiar la BD de test después de
// cada test
// https://dev.to/henrykeys/don-t-use-transactional-in-tests-40eb

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    // Método para inicializar los datos de prueba en la BD
    // Devuelve un mapa con los identificadores del usuario y de la primera tarea añadida
    Map<String, Long> addUsuarioTareasBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("user@ua");
        usuario.setPassword("123");

        // Añadimos un usuario a la base de datos
        UsuarioData usuarioNuevo = usuarioService.registrar(usuario);

        // Y añadimos dos tareas asociadas a ese usuario
        TareaData tarea1 = tareaService.nuevaTareaUsuario(usuarioNuevo.getId(), "Lavar coche");
        tareaService.nuevaTareaUsuario(usuarioNuevo.getId(), "Renovar DNI");

        // Devolvemos los ids del usuario y de la primera tarea añadida
        Map<String, Long> ids = new HashMap<>();
        ids.put("usuarioId", usuarioNuevo.getId());
        ids.put("tareaId", tarea1.getId());
        return ids;
    }

    @Test
    public void testNuevaTareaUsuario() {
        // GIVEN
        // Un usuario en la BD

        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN
        // creamos una nueva tarea asociada al usuario,
        TareaData nuevaTarea = tareaService.nuevaTareaUsuario(usuarioId, "Práctica 1 de MADS");

        // THEN
        // al recuperar la lista de tareas del usuario, la nueva tarea
        // está en la lista de tareas del usuario.

        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);

        assertThat(tareas).hasSize(3);
        assertThat(tareas).contains(nuevaTarea);
    }

    @Test
    public void testBuscarTarea() {
        // GIVEN
        // Una tarea en la BD

        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN
        // recuperamos una tarea de la base de datos a partir de su ID,

        TareaData lavarCoche = tareaService.findById(tareaId);

        // THEN
        // los datos de la tarea recuperada son correctos.

        assertThat(lavarCoche).isNotNull();
        assertThat(lavarCoche.getTitulo()).isEqualTo("Lavar coche");
    }

    @Test
    public void testModificarTarea() {
        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN
        // modificamos la tarea correspondiente al identificador,

        tareaService.modificaTarea(tareaId, "Limpiar los cristales del coche");

        // THEN
        // al buscar por el identificador en la base de datos se devuelve la tarea modificada

        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getTitulo()).isEqualTo("Limpiar los cristales del coche");

        // y el usuario tiene también esa tarea modificada.
        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);
        assertThat(tareas).contains(tareaBD);
    }

    @Test
    public void testBorrarTarea() {
        // GIVEN
        // Un usuario y una tarea en la BD

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        // WHEN
        // borramos la tarea correspondiente al identificador,

        tareaService.borraTarea(tareaId);

        // THEN
        // la tarea ya no está en la base de datos ni en las tareas del usuario.

        assertThat(tareaService.findById(tareaId)).isNull();

        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);
        assertThat(tareas).hasSize(1);
    }

    @Test
    public void asignarEtiquetaATarea(){

        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");

        assertThat(tareaService.usuarioContieneTarea(usuarioId,tareaId)).isTrue();
    }

    @Test
    public void guardaDescripcionAñadeYSustituyeLaDescripcion() {
        // GIVEN
        // Una tarea sin descripción en la BD,

        Long tareaId = addUsuarioTareasBD().get("tareaId");
        assertThat(tareaService.findById(tareaId).getDescripcion()).isNull();

        // WHEN
        // se guarda una descripción y después otra,

        tareaService.guardaDescripcion(tareaId, "Comprar jabón");
        tareaService.guardaDescripcion(tareaId, "Ir al túnel de lavado");

        // THEN
        // la tarea solo tiene la última descripción.

        assertThat(tareaService.findById(tareaId).getDescripcion()).isEqualTo("Ir al túnel de lavado");
    }

    @Test
    public void guardaDescripcionVaciaLanzaExcepcion() {
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        assertThatThrownBy(() -> tareaService.guardaDescripcion(tareaId, "   "))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void borraDescripcionDejaLaTareaSinDescripcion() {
        // GIVEN
        // Una tarea con descripción en la BD,

        Long tareaId = addUsuarioTareasBD().get("tareaId");
        tareaService.guardaDescripcion(tareaId, "Comprar jabón");

        // WHEN
        // se borra la descripción,

        tareaService.borraDescripcion(tareaId);

        // THEN
        // la tarea sigue existiendo pero ya no tiene descripción.

        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea).isNotNull();
        assertThat(tarea.getDescripcion()).isNull();
    }

    @Test
    public void laTareaRecuperadaDelServicioTieneEstadoPorDefecto() {
        // GIVEN
        // Una tarea nueva en la BD,
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN
        // la recuperamos con el servicio,
        TareaData tarea = tareaService.findById(tareaId);

        // THEN
        // el DTO incluye el estado por defecto.
        assertThat(tarea.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
    }

    @Test
    public void cambiaEstadoTareaActualizaElEstado() {
        // GIVEN
        // Una tarea en la BD con el estado por defecto,
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN
        // se cambia su estado a DONE,
        TareaData tareaModificada = tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DONE);

        // THEN
        // el DTO devuelto y la tarea guardada tienen el nuevo estado.
        assertThat(tareaModificada.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(tareaService.findById(tareaId).getEstado()).isEqualTo(EstadoTareaEnum.DONE);
    }

    @Test
    public void cambiaEstadoDeTareaInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> tareaService.cambiaEstadoTarea(999999L, EstadoTareaEnum.DONE))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void cambiaEstadoConEstadoNuloLanzaExcepcion() {
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        assertThatThrownBy(() -> tareaService.cambiaEstadoTarea(tareaId, null))
                .isInstanceOf(TareaServiceException.class);
    }

    //
    // Categorías de las tareas personales
    //

    @Autowired
    CategoriaService categoriaService;

    @Test
    public void asignaCategoriaPropiaATarea() {
        // GIVEN una tarea y una categoría del mismo usuario
        Map<String, Long> ids = addUsuarioTareasBD();
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(ids.get("usuarioId"), "Casa").getId();

        // WHEN se asigna la categoría a la tarea
        TareaData tarea = tareaService.asignaCategorias(ids.get("tareaId"), Set.of(categoriaId));

        // THEN la tarea tiene la categoría, con su nombre
        assertThat(tarea.getCategoriaIds()).containsExactly(categoriaId);
        TareaData tareaBD = tareaService.findById(ids.get("tareaId"));
        assertThat(tareaBD.getCategoriaIds()).containsExactly(categoriaId);
        assertThat(tareaBD.getCategorias()).extracting(CategoriaData::getNombre).containsExactly("Casa");
    }

    @Test
    public void asignaCategoriaNullQuitaLaCategoria() {
        Map<String, Long> ids = addUsuarioTareasBD();
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(ids.get("usuarioId"), "Casa").getId();
        tareaService.asignaCategorias(ids.get("tareaId"), Set.of(categoriaId));

        tareaService.asignaCategorias(ids.get("tareaId"), Set.of());

        assertThat(tareaService.findById(ids.get("tareaId")).getCategoriaIds()).isEmpty();
    }

    @Test
    public void asignaCategoriaDeOtroUsuarioLanzaExcepcion() {
        // GIVEN una tarea de un usuario y una categoría de otro
        Map<String, Long> ids = addUsuarioTareasBD();
        UsuarioData otro = new UsuarioData();
        otro.setEmail("otro@ua");
        otro.setPassword("123");
        Long otroId = usuarioService.registrar(otro).getId();
        Long categoriaAjena = categoriaService.nuevaCategoriaUsuario(otroId, "Casa").getId();

        // WHEN, THEN no se puede asignar
        assertThatThrownBy(() -> tareaService.asignaCategorias(ids.get("tareaId"), Set.of(categoriaAjena)))
                .isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.asignaCategorias(ids.get("tareaId"), Set.of(999999L)))
                .isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.asignaCategorias(999999L, Set.of()))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void allTareasUsuarioFiltraPorCategoria() {
        // GIVEN un usuario con dos tareas, una de ellas en la categoría Casa
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        tareaService.asignaCategorias(ids.get("tareaId"), Set.of(categoriaId));

        // WHEN se listan sus tareas filtrando por la categoría, o sin filtro
        List<TareaData> filtradas = tareaService.allTareasUsuario(usuarioId, categoriaId);
        List<TareaData> todas = tareaService.allTareasUsuario(usuarioId, null);

        // THEN
        assertThat(filtradas).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
        assertThat(todas).hasSize(2);
    }

    @Test
    public void laTareaRecuperadaDelServicioNoEstaDestacada() {
        // GIVEN una tarea recién creada
        Map<String, Long> ids = addUsuarioTareasBD();

        // THEN no está destacada
        assertThat(tareaService.findById(ids.get("tareaId")).isDestacada()).isFalse();
    }

    @Test
    public void cambiaDestacadaMarcaYDesmarcaLaTarea() {
        // GIVEN una tarea
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN se destaca, THEN queda destacada
        TareaData tarea = tareaService.cambiaDestacada(tareaId, true);
        assertThat(tarea.isDestacada()).isTrue();
        assertThat(tareaService.findById(tareaId).isDestacada()).isTrue();

        // y si se vuelve a destacar sigue destacada
        tareaService.cambiaDestacada(tareaId, true);
        assertThat(tareaService.findById(tareaId).isDestacada()).isTrue();

        // WHEN se quita, THEN deja de estar destacada
        tareaService.cambiaDestacada(tareaId, false);
        assertThat(tareaService.findById(tareaId).isDestacada()).isFalse();
    }

    @Test
    public void cambiaDestacadaDeTareaInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> tareaService.cambiaDestacada(999999L, true))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void allTareasUsuarioFiltraPorDestacadas() {
        // GIVEN un usuario con dos tareas, la primera destacada y en la categoría Casa
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaDestacada(ids.get("tareaId"), true);
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        tareaService.asignaCategorias(ids.get("tareaId"), Set.of(categoriaId));
        Long otraCategoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Trabajo").getId();

        // WHEN, THEN
        // solo destacadas
        assertThat(tareaService.allTareasUsuario(usuarioId, null, true))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
        // sin filtro de destacadas, todas
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false)).hasSize(2);
        // destacadas de una categoría
        assertThat(tareaService.allTareasUsuario(usuarioId, categoriaId, true))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
        assertThat(tareaService.allTareasUsuario(usuarioId, otraCategoriaId, true)).isEmpty();
    }

    @Test
    public void allTareasFiltraLasCompletadasSalvoQueSePidanVer() {
        // GIVEN un usuario con dos tareas, la primera hecha y destacada,
        // y un equipo con una tarea hecha y otra en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.DONE);
        tareaService.cambiaDestacada(ids.get("tareaId"), true);

        Long equipoId = equipoService.crearEquipo("MADS").getId();
        Long hecha = tareaService.nuevaTareaEquipo(equipoId, null, "Hecha").getId();
        Long enProgreso = tareaService.nuevaTareaEquipo(equipoId, null, "En progreso").getId();
        tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);
        tareaService.cambiaEstadoTarea(enProgreso, EstadoTareaEnum.IN_PROGRESS);

        // WHEN, THEN
        // por defecto solo las pendientes (por hacer y en progreso)
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false))
                .extracting(TareaData::getTitulo).containsExactly("Renovar DNI");
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, false))
                .extracting(TareaData::getTitulo).containsExactly("En progreso");
        // pidiendo verlas, todas
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, true)).hasSize(2);
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, true)).hasSize(2);
        // se combina con el filtro de destacadas
        assertThat(tareaService.allTareasUsuario(usuarioId, null, true, false)).isEmpty();
        assertThat(tareaService.allTareasUsuario(usuarioId, null, true, true))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    // «Descartada» es una tarea que no se va a hacer (en GitHub, una issue cerrada como
    // «not planned»): no se borra, pero se oculta como las hechas
    @Test
    public void lasTareasDescartadasSeOcultanComoLasCompletadas() {
        // GIVEN un usuario con una tarea descartada y otra por hacer,
        // y un equipo con una tarea descartada y otra en progreso
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.DESCARTADA);

        Long equipoId = equipoService.crearEquipo("MADS").getId();
        Long descartada = tareaService.nuevaTareaEquipo(equipoId, null, "Descartada").getId();
        Long enProgreso = tareaService.nuevaTareaEquipo(equipoId, null, "En progreso").getId();
        tareaService.cambiaEstadoTarea(descartada, EstadoTareaEnum.DESCARTADA);
        tareaService.cambiaEstadoTarea(enProgreso, EstadoTareaEnum.IN_PROGRESS);

        // WHEN, THEN por defecto no salen
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false))
                .extracting(TareaData::getTitulo).containsExactly("Renovar DNI");
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, false))
                .extracting(TareaData::getTitulo).containsExactly("En progreso");
        // salen al pedir ver las completadas y descartadas
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, true)).hasSize(2);
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, true)).hasSize(2);
        // y filtrando por ese estado, aunque no se pida verlas
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, EstadoTareaEnum.DESCARTADA))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
        assertThat(tareaService.findById(ids.get("tareaId")).getEstado().getDescripcion()).isEqualTo("Descartada");
    }

    @Test
    public void allTareasUsuarioFiltraPorEstado() {
        // GIVEN un usuario con tres tareas: por hacer, en progreso y hecha
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.IN_PROGRESS);
        Long hecha = tareaService.nuevaTareaUsuario(usuarioId, "Pagar la luz").getId();
        tareaService.cambiaEstadoTarea(hecha, EstadoTareaEnum.DONE);

        // WHEN, THEN solo salen las tareas del estado pedido
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, true, EstadoTareaEnum.TODO))
                .extracting(TareaData::getTitulo).containsExactly("Renovar DNI");
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, true, EstadoTareaEnum.IN_PROGRESS))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void allTareasUsuarioFiltraHechasSinVerCompletadas() {
        // GIVEN un usuario con una tarea hecha y otras pendientes
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.DONE);

        // WHEN se filtra por Hecha sin marcar "Mostrar completadas"
        // THEN sale la tarea hecha, porque es lo que se ha pedido ver
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, EstadoTareaEnum.DONE))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void allTareasUsuarioCombinaFiltroDeEstadoConCategoriaYDestacadas() {
        // GIVEN tres tareas en progreso: dos de la categoría Casa (una destacada) y una destacada sin categoría
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();

        Long lavar = ids.get("tareaId");
        tareaService.asignaCategorias(lavar, Set.of(casa));
        tareaService.cambiaDestacada(lavar, true);
        tareaService.cambiaEstadoTarea(lavar, EstadoTareaEnum.IN_PROGRESS);

        Long dni = tareaService.allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals("Renovar DNI")).findFirst().get().getId();
        tareaService.asignaCategorias(dni, Set.of(casa));
        tareaService.cambiaEstadoTarea(dni, EstadoTareaEnum.IN_PROGRESS);

        Long luz = tareaService.nuevaTareaUsuario(usuarioId, "Pagar la luz").getId();
        tareaService.cambiaDestacada(luz, true);
        tareaService.cambiaEstadoTarea(luz, EstadoTareaEnum.IN_PROGRESS);

        // WHEN, THEN estado + categoría: las dos de Casa
        assertThat(tareaService.allTareasUsuario(usuarioId, casa, false, false, EstadoTareaEnum.IN_PROGRESS))
                .extracting(TareaData::getTitulo).containsExactlyInAnyOrder("Lavar coche", "Renovar DNI");
        // estado + destacadas: las dos destacadas
        assertThat(tareaService.allTareasUsuario(usuarioId, null, true, false, EstadoTareaEnum.IN_PROGRESS))
                .extracting(TareaData::getTitulo).containsExactlyInAnyOrder("Lavar coche", "Pagar la luz");
        // los tres filtros a la vez: solo la de Casa destacada
        assertThat(tareaService.allTareasUsuario(usuarioId, casa, true, false, EstadoTareaEnum.IN_PROGRESS))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
        // con otro estado no sale ninguna
        assertThat(tareaService.allTareasUsuario(usuarioId, casa, true, false, EstadoTareaEnum.TODO)).isEmpty();
    }

    @Test
    public void restauraTareaRecuperaUnaTareaPersonalBorradaConTodosSusDatos() {
        // GIVEN una tarea personal con descripción, en progreso, destacada y con categoría
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        tareaService.guardaDescripcion(tareaId, "Con agua caliente");
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        tareaService.cambiaDestacada(tareaId, true);
        tareaService.asignaCategorias(tareaId, Set.of(categoriaId));

        // WHEN se borra y se restaura la copia
        TareaData copia = tareaService.borraTarea(tareaId);
        assertThat(tareaService.findById(tareaId)).isNull();
        TareaData recuperada = tareaService.restauraTarea(copia);

        // THEN vuelve a estar en las tareas del usuario con todos sus datos
        assertThat(recuperada.getId()).isNotNull();
        assertThat(recuperada.getTitulo()).isEqualTo("Lavar coche");
        assertThat(recuperada.getUsuarioId()).isEqualTo(usuarioId);
        assertThat(recuperada.getEquipoId()).isNull();
        assertThat(recuperada.getDescripcion()).isEqualTo("Con agua caliente");
        assertThat(recuperada.getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
        assertThat(recuperada.isDestacada()).isTrue();
        assertThat(recuperada.getCategoriaIds()).containsExactly(categoriaId);
        assertThat(tareaService.allTareasUsuario(usuarioId)).extracting(TareaData::getTitulo)
                .containsExactlyInAnyOrder("Lavar coche", "Renovar DNI");
    }

    @Test
    public void restauraTareaSinSuCategoriaSiSeHaBorrado() {
        // GIVEN una tarea borrada cuya categoría se ha borrado después
        Map<String, Long> ids = addUsuarioTareasBD();
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(ids.get("usuarioId"), "Casa").getId();
        tareaService.asignaCategorias(ids.get("tareaId"), Set.of(categoriaId));
        TareaData copia = tareaService.borraTarea(ids.get("tareaId"));
        categoriaService.borraCategoria(categoriaId);

        // WHEN, THEN se recupera sin categoría
        assertThat(tareaService.restauraTarea(copia).getCategoriaIds()).isEmpty();
    }

    //
    // Prioridad de las tareas
    //

    @Test
    public void laTareaRecuperadaDelServicioNoTienePrioridad() {
        // GIVEN
        // Una tarea nueva en la BD,
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN
        // la recuperamos con el servicio,
        TareaData tarea = tareaService.findById(tareaId);

        // THEN
        // el DTO no tiene prioridad: una tarea nueva empieza sin ella.
        assertThat(tarea.getPrioridad()).isNull();
    }

    @Test
    public void asignaPrioridadCambiaLaPrioridadDeLaTarea() {
        // GIVEN
        // Una tarea en la BD con la prioridad por defecto,
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN
        // se le asigna la prioridad ALTA,
        TareaData tareaModificada = tareaService.asignaPrioridad(tareaId, PrioridadTareaEnum.ALTA);

        // THEN
        // el DTO devuelto y la tarea guardada tienen la nueva prioridad.
        assertThat(tareaModificada.getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
        assertThat(tareaService.findById(tareaId).getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
    }

    @Test
    public void asignaPrioridadATareaInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> tareaService.asignaPrioridad(999999L, PrioridadTareaEnum.ALTA))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void asignaPrioridadNulaDejaLaTareaSinPrioridad() {
        // Una tarea con prioridad ALTA
        Long tareaId = addUsuarioTareasBD().get("tareaId");
        tareaService.asignaPrioridad(tareaId, PrioridadTareaEnum.ALTA);

        // se queda sin prioridad (como una issue de GitHub sin prioridad)
        TareaData tareaModificada = tareaService.asignaPrioridad(tareaId, null);

        assertThat(tareaModificada.getPrioridad()).isNull();
        assertThat(tareaService.findById(tareaId).getPrioridad()).isNull();
    }

    @Test
    public void restauraTareaConservaQueNoTienePrioridad() {
        Long tareaId = addUsuarioTareasBD().get("tareaId");
        tareaService.asignaPrioridad(tareaId, null);
        TareaData copia = tareaService.borraTarea(tareaId);

        TareaData recuperada = tareaService.restauraTarea(copia);

        assertThat(tareaService.findById(recuperada.getId()).getPrioridad()).isNull();
    }

    @Test
    public void restauraTareaConservaLaPrioridad() {
        // GIVEN
        // Una tarea con prioridad ALTA que se ha borrado,
        Long tareaId = addUsuarioTareasBD().get("tareaId");
        tareaService.asignaPrioridad(tareaId, PrioridadTareaEnum.ALTA);
        TareaData copia = tareaService.borraTarea(tareaId);

        // WHEN
        // se restaura la copia,
        TareaData recuperada = tareaService.restauraTarea(copia);

        // THEN
        // la tarea recuperada mantiene la prioridad ALTA.
        assertThat(recuperada.getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
        assertThat(tareaService.findById(recuperada.getId()).getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
    }

    @Test
    public void asignaFechasGuardaLaFechaDeInicioYLaDeFin() {
        // GIVEN
        // Una tarea en la BD sin fechas,
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN
        // se le asignan una fecha de inicio y una de fin,
        TareaData tareaModificada = tareaService.asignaFechas(tareaId,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));

        // THEN
        // el DTO devuelto y la tarea guardada tienen las dos fechas.
        assertThat(tareaModificada.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tareaModificada.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tareaBD.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    public void asignaFechasConFinAnteriorAlInicioLanzaExcepcionYNoLasGuarda() {
        // GIVEN una tarea sin fechas
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN, THEN
        // asignarle una fecha de fin anterior a la de inicio lanza una excepción
        assertThatThrownBy(() -> tareaService.asignaFechas(tareaId,
                LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(TareaServiceException.class);
        // y la tarea sigue sin fechas
        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getFechaInicio()).isNull();
        assertThat(tareaBD.getFechaFin()).isNull();
    }

    @Test
    public void asignaFechasAdmiteSoloUnaFechaONingunaParaQuitarlas() {
        // GIVEN una tarea con las dos fechas
        Long tareaId = addUsuarioTareasBD().get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));

        // WHEN se deja solo la fecha de fin
        TareaData soloFin = tareaService.asignaFechas(tareaId, null, LocalDate.of(2026, 12, 20));
        // THEN se guarda sin fecha de inicio
        assertThat(soloFin.getFechaInicio()).isNull();
        assertThat(soloFin.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 20));

        // WHEN se deja solo la fecha de inicio
        TareaData soloInicio = tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 3), null);
        // THEN se guarda sin fecha de fin
        assertThat(soloInicio.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(soloInicio.getFechaFin()).isNull();

        // WHEN se quitan las dos
        tareaService.asignaFechas(tareaId, null, null);
        // THEN la tarea queda sin fechas
        TareaData tareaBD = tareaService.findById(tareaId);
        assertThat(tareaBD.getFechaInicio()).isNull();
        assertThat(tareaBD.getFechaFin()).isNull();
    }

    @Test
    public void asignaFechasATareaInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> tareaService.asignaFechas(999999L,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15)))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void restauraTareaConservaLasFechas() {
        // GIVEN
        // Una tarea con fecha de inicio y de fin que se ha borrado,
        Long tareaId = addUsuarioTareasBD().get("tareaId");
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        TareaData copia = tareaService.borraTarea(tareaId);

        // WHEN
        // se restaura la copia (deshacer el borrado),
        TareaData recuperada = tareaService.restauraTarea(copia);

        // THEN
        // la tarea recuperada mantiene las dos fechas.
        TareaData tareaBD = tareaService.findById(recuperada.getId());
        assertThat(tareaBD.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tareaBD.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    //
    // Buscador de tareas
    //

    @Test
    public void allTareasUsuarioBuscaEnElTitulo() {
        // GIVEN
        // Un usuario con las tareas "Lavar coche" y "Renovar DNI",
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN
        // se buscan las tareas con el texto "coche",
        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId, null, false, false, null, "coche");

        // THEN
        // solo sale la tarea cuyo título lo contiene.
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void allTareasUsuarioBuscaEnElComentario() {
        // GIVEN
        // Un usuario con las tareas "Lavar coche" y "Renovar DNI", y esta
        // última con el comentario "Llevar la foto",
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        Long dni = tareaService.allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals("Renovar DNI")).findFirst().get().getId();
        tareaService.guardaDescripcion(dni, "Llevar la foto");

        // WHEN
        // se buscan las tareas con el texto "foto",
        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId, null, false, false, null, "foto");

        // THEN
        // sale la tarea cuyo comentario lo contiene.
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Renovar DNI");
    }

    @Test
    public void allTareasUsuarioBuscaSinDistinguirMayusculasNiTildes() {
        // GIVEN
        // Un usuario con las tareas "Lavar coche", "Renovar DNI" y "Revisar el Camión",
        // y "Lavar coche" con el comentario "Con agua y JABÓN",
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.nuevaTareaUsuario(usuarioId, "Revisar el Camión");
        tareaService.guardaDescripcion(ids.get("tareaId"), "Con agua y JABÓN");

        // WHEN, THEN
        // el texto se encuentra aunque cambien las mayúsculas o las tildes,
        // tanto en el título como en el comentario.
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, "camion"))
                .extracting(TareaData::getTitulo).containsExactly("Revisar el Camión");
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, "CAMIÓN"))
                .extracting(TareaData::getTitulo).containsExactly("Revisar el Camión");
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, "jabon"))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, "dni"))
                .extracting(TareaData::getTitulo).containsExactly("Renovar DNI");
    }

    @Test
    public void allTareasUsuarioConBusquedaVaciaONulaNoFiltra() {
        // GIVEN
        // Un usuario con las tareas "Lavar coche" y "Renovar DNI",
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN, THEN
        // si el texto es null, está vacío o solo tiene espacios, salen todas,
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, null)).hasSize(2);
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, "")).hasSize(2);
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, "   ")).hasSize(2);
        // y los espacios del principio y del final no cuentan.
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, "  coche "))
                .extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void allTareasUsuarioBuscaSinRomperseConComentariosNulos() {
        // GIVEN
        // Un usuario con dos tareas sin comentario,
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");

        // WHEN
        // se busca un texto que no está en ningún título,
        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId, null, false, false, null, "foto");

        // THEN
        // no salta ninguna excepción y no sale ninguna tarea.
        assertThat(tareas).isEmpty();
    }

    @Test
    public void allTareasUsuarioCombinaLaBusquedaConCategoriaYEstado() {
        // GIVEN
        // Tres tareas con "pagar" en el título: "Pagar la luz" (Casa, en progreso),
        // "Pagar el agua" (Casa, por hacer) y "Pagar el gimnasio" (sin categoría, en progreso),
        Long usuarioId = addUsuarioTareasBD().get("usuarioId");
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        Long luz = tareaService.nuevaTareaUsuario(usuarioId, "Pagar la luz").getId();
        tareaService.asignaCategorias(luz, List.of(casa));
        tareaService.cambiaEstadoTarea(luz, EstadoTareaEnum.IN_PROGRESS);
        Long agua = tareaService.nuevaTareaUsuario(usuarioId, "Pagar el agua").getId();
        tareaService.asignaCategorias(agua, List.of(casa));
        Long gimnasio = tareaService.nuevaTareaUsuario(usuarioId, "Pagar el gimnasio").getId();
        tareaService.cambiaEstadoTarea(gimnasio, EstadoTareaEnum.IN_PROGRESS);

        // WHEN, THEN
        // búsqueda sola: las tres,
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, null, "pagar")).hasSize(3);
        // búsqueda + categoría: las dos de Casa,
        assertThat(tareaService.allTareasUsuario(usuarioId, casa, false, false, null, "pagar"))
                .extracting(TareaData::getTitulo).containsExactlyInAnyOrder("Pagar la luz", "Pagar el agua");
        // búsqueda + estado: las dos en progreso,
        assertThat(tareaService.allTareasUsuario(usuarioId, null, false, false, EstadoTareaEnum.IN_PROGRESS, "pagar"))
                .extracting(TareaData::getTitulo).containsExactlyInAnyOrder("Pagar la luz", "Pagar el gimnasio");
        // y las tres cosas a la vez: solo la luz.
        assertThat(tareaService.allTareasUsuario(usuarioId, casa, false, false, EstadoTareaEnum.IN_PROGRESS, "pagar"))
                .extracting(TareaData::getTitulo).containsExactly("Pagar la luz");
    }

    @Test
    public void tareasUsuarioEnPeriodoDevuelveLasTareasConFechasDentroDelPeriodo() {
        // GIVEN un usuario con una tarea con fechas dentro de diciembre y otra sin fechas
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5));

        // WHEN se piden sus tareas de diciembre
        List<TareaData> tareas = tareaService.tareasUsuarioEnPeriodo(usuarioId,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        // THEN solo sale la que tiene fechas
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    @Test
    public void tareasUsuarioEnPeriodoNoDevuelveLasTareasConFechasFueraDelPeriodo() {
        // GIVEN una tarea de noviembre y otra de enero
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 11, 10), LocalDate.of(2026, 11, 20));
        Long eneroId = tareaService.nuevaTareaUsuario(usuarioId, "Pagar el seguro").getId();
        tareaService.asignaFechas(eneroId, LocalDate.of(2027, 1, 2), LocalDate.of(2027, 1, 3));

        // WHEN se piden sus tareas de diciembre
        List<TareaData> tareas = tareaService.tareasUsuarioEnPeriodo(usuarioId,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        // THEN no sale ninguna
        assertThat(tareas).isEmpty();
    }

    @Test
    public void tareasUsuarioEnPeriodoIncluyeLasQueCruzanElPeriodoYLasDeUnaSolaFecha() {
        // GIVEN una tarea de noviembre a enero y otra con solo fecha de fin el 31 de diciembre
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 11, 20), LocalDate.of(2027, 1, 10));
        Long soloFinId = tareaService.nuevaTareaUsuario(usuarioId, "Pagar el seguro").getId();
        tareaService.asignaFechas(soloFinId, null, LocalDate.of(2026, 12, 31));

        // WHEN se piden sus tareas de diciembre
        List<TareaData> tareas = tareaService.tareasUsuarioEnPeriodo(usuarioId,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        // THEN salen las dos
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Lavar coche", "Pagar el seguro");
    }

    //
    // Tareas recurrentes
    //

    @Test
    public void asignaRecurrenciaGuardaLaRecurrenciaYConNullLaQuita() {
        // GIVEN
        // Una tarea con fecha de fin,
        Long tareaId = addUsuarioTareasBD().get("tareaId");
        tareaService.asignaFechas(tareaId, null, LocalDate.of(2026, 12, 15));

        // WHEN
        // se hace semanal,
        TareaData semanal = tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.SEMANAL);

        // THEN
        // el DTO devuelto y la tarea guardada son semanales,
        assertThat(semanal.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);

        // WHEN
        // y con null deja de repetirse.
        tareaService.asignaRecurrencia(tareaId, null);

        // THEN
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isNull();
    }

    @Test
    public void asignaRecurrenciaSinFechasLanzaExcepcionYNoLaGuarda() {
        // GIVEN
        // Una tarea sin fechas,
        Long tareaId = addUsuarioTareasBD().get("tareaId");

        // WHEN, THEN
        // hacerla recurrente lanza una excepción con el motivo,
        assertThatThrownBy(() -> tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.DIARIA))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Una tarea recurrente necesita una fecha de inicio o de fin");
        // y la tarea sigue sin repetirse.
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isNull();
    }

    @Test
    public void asignaRecurrenciaATareaInexistenteLanzaExcepcion() {
        assertThatThrownBy(() -> tareaService.asignaRecurrencia(999999L, null))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void compruebaRecurrenciaExigeUnaFechaSoloSiLaTareaSeRepite() {
        // GIVEN, WHEN, THEN
        // sin recurrencia no hace falta ninguna fecha,
        tareaService.compruebaRecurrencia(null, null, null);
        // con recurrencia basta una de las dos,
        tareaService.compruebaRecurrencia(RecurrenciaTareaEnum.MENSUAL, LocalDate.of(2026, 12, 1), null);
        tareaService.compruebaRecurrencia(RecurrenciaTareaEnum.MENSUAL, null, LocalDate.of(2026, 12, 1));
        // y sin ninguna lanza la excepción.
        assertThatThrownBy(() -> tareaService.compruebaRecurrencia(RecurrenciaTareaEnum.MENSUAL, null, null))
                .isInstanceOf(TareaServiceException.class)
                .hasMessage("Una tarea recurrente necesita una fecha de inicio o de fin");
    }

    // Las tareas del usuario con ese título que no son la indicada (la repetición creada al completarla)
    private List<TareaData> otrasConTitulo(Long usuarioId, String titulo, Long idOriginal) {
        return tareaService.allTareasUsuario(usuarioId).stream()
                .filter(t -> t.getTitulo().equals(titulo) && !t.getId().equals(idOriginal))
                .collect(java.util.stream.Collectors.toList());
    }

    @Test
    public void completarUnaTareaRecurrenteCreaLaSiguienteConLasFechasAvanzadas() {
        // GIVEN
        // "Lavar coche", semanal, del 1 al 3 de diciembre, con descripción, prioridad alta,
        // destacada y la categoría Casa,
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        Long casa = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();
        tareaService.guardaDescripcion(tareaId, "Con agua caliente");
        tareaService.asignaPrioridad(tareaId, PrioridadTareaEnum.ALTA);
        tareaService.cambiaDestacada(tareaId, true);
        tareaService.asignaCategorias(tareaId, Set.of(casa));
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 3));
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.SEMANAL);

        // WHEN
        // se completa,
        TareaData hecha = tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DONE);

        // THEN
        // se queda hecha y deja de ser recurrente,
        assertThat(hecha.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(hecha.getRecurrencia()).isNull();
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isNull();
        // y hay una tarea nueva por hacer, semanal, una semana después y con los mismos datos.
        List<TareaData> nuevas = otrasConTitulo(usuarioId, "Lavar coche", tareaId);
        assertThat(nuevas).hasSize(1);
        TareaData nueva = nuevas.get(0);
        assertThat(nueva.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(nueva.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        assertThat(nueva.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(nueva.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 10));
        assertThat(nueva.getDescripcion()).isEqualTo("Con agua caliente");
        assertThat(nueva.getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
        assertThat(nueva.isDestacada()).isTrue();
        assertThat(nueva.getCategoriaIds()).containsExactly(casa);
        assertThat(nueva.getUsuarioId()).isEqualTo(usuarioId);
        assertThat(nueva.getCreadaPorId()).isEqualTo(usuarioId);
    }

    @Test
    public void laSiguienteRepeticionSoloTieneLasFechasQueTeniaLaOriginal() {
        // GIVEN
        // "Lavar coche", mensual, solo con fecha de fin el 31 de enero,
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        tareaService.asignaFechas(tareaId, null, LocalDate.of(2026, 1, 31));
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.MENSUAL);

        // WHEN
        // se completa,
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DONE);

        // THEN
        // la siguiente tampoco tiene fecha de inicio, y su fecha de fin es el último día de febrero.
        TareaData nueva = otrasConTitulo(usuarioId, "Lavar coche", tareaId).get(0);
        assertThat(nueva.getFechaInicio()).isNull();
        assertThat(nueva.getFechaFin()).isEqualTo(LocalDate.of(2026, 2, 28));
    }

    // Pone en "Lavar coche" (del usuario de addUsuarioTareasBD) una fecha y la recurrencia diaria
    private void haceDiaria(Long tareaId) {
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.DIARIA);
    }

    @Test
    public void completarUnaTareaNoRecurrenteNoCreaOtra() {
        // GIVEN
        // "Lavar coche", con fecha pero sin recurrencia,
        Map<String, Long> ids = addUsuarioTareasBD();
        tareaService.asignaFechas(ids.get("tareaId"), LocalDate.of(2026, 12, 1), null);

        // WHEN
        // se completa,
        tareaService.cambiaEstadoTarea(ids.get("tareaId"), EstadoTareaEnum.DONE);

        // THEN
        // el usuario sigue teniendo solo sus dos tareas.
        assertThat(tareaService.allTareasUsuario(ids.get("usuarioId"))).hasSize(2);
    }

    @Test
    public void pasarUnaTareaRecurrenteAOtroEstadoQueNoEsHechaNoCreaOtra() {
        // GIVEN
        // "Lavar coche", diaria,
        Map<String, Long> ids = addUsuarioTareasBD();
        Long tareaId = ids.get("tareaId");
        haceDiaria(tareaId);

        // WHEN
        // pasa a En progreso, a Descartada y otra vez a Por hacer,
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DESCARTADA);
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.TODO);

        // THEN
        // no se crea ninguna repetición y sigue siendo diaria.
        assertThat(tareaService.allTareasUsuario(ids.get("usuarioId"))).hasSize(2);
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.DIARIA);
    }

    @Test
    public void completarUnaTareaRecurrenteQueYaEstabaCerradaNoCreaOtra() {
        // GIVEN
        // "Lavar coche" ya hecha y "Renovar DNI" descartada, las dos diarias,
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long lavar = ids.get("tareaId");
        Long dni = otrasConTitulo(usuarioId, "Renovar DNI", null).get(0).getId();
        tareaService.cambiaEstadoTarea(lavar, EstadoTareaEnum.DONE);
        haceDiaria(lavar);
        tareaService.cambiaEstadoTarea(dni, EstadoTareaEnum.DESCARTADA);
        tareaService.asignaFechas(dni, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(dni, RecurrenciaTareaEnum.DIARIA);

        // WHEN
        // se pasan a Hecha,
        tareaService.cambiaEstadoTarea(lavar, EstadoTareaEnum.DONE);
        tareaService.cambiaEstadoTarea(dni, EstadoTareaEnum.DONE);

        // THEN
        // no se crea ninguna repetición, porque ya estaban cerradas.
        assertThat(tareaService.allTareasUsuario(usuarioId)).hasSize(2);
    }

    @Test
    public void restauraTareaConservaLaRecurrencia() {
        // GIVEN
        // "Lavar coche", diaria, que se ha borrado,
        Long tareaId = addUsuarioTareasBD().get("tareaId");
        haceDiaria(tareaId);
        TareaData copia = tareaService.borraTarea(tareaId);

        // WHEN
        // se restaura la copia (deshacer el borrado),
        TareaData recuperada = tareaService.restauraTarea(copia);

        // THEN
        // la tarea recuperada sigue siendo diaria.
        assertThat(tareaService.findById(recuperada.getId()).getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.DIARIA);
    }

    @Test
    public void completarOtraVezElOriginalTrasDeshacerNoCreaOtraRepeticion() {
        // GIVEN
        // "Lavar coche", diaria, que se ha completado (y ha creado su siguiente repetición)
        // y se ha vuelto a dejar por hacer, como al deshacer el cambio de estado,
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long tareaId = ids.get("tareaId");
        haceDiaria(tareaId);
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DONE);
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.TODO);

        // WHEN
        // se completa otra vez,
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DONE);

        // THEN
        // la repetición que ya se creó se queda y no se crea otra.
        assertThat(otrasConTitulo(usuarioId, "Lavar coche", tareaId)).hasSize(1);
    }

    @Test
    public void tareasUsuarioEnPeriodoNoDevuelveLasTareasDescartadas() {
        // GIVEN dos tareas de diciembre, una de ellas descartada
        Map<String, Long> ids = addUsuarioTareasBD();
        Long usuarioId = ids.get("usuarioId");
        Long lavarId = ids.get("tareaId");
        Long dniId = otrasConTitulo(usuarioId, "Renovar DNI", null).get(0).getId();
        tareaService.asignaFechas(lavarId, LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5));
        tareaService.asignaFechas(dniId, LocalDate.of(2026, 12, 10), null);
        tareaService.cambiaEstadoTarea(dniId, EstadoTareaEnum.DESCARTADA);

        // WHEN se piden sus tareas de diciembre
        List<TareaData> tareas = tareaService.tareasUsuarioEnPeriodo(usuarioId,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        // THEN la descartada no sale: no es trabajo de nadie
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Lavar coche");
    }

    // «Asignadas a mí» en Mis tareas: las de equipo de las que es responsable, sin hechas ni descartadas,
    // por fecha de fin (las que no tienen, al final)
    @Test
    public void tareasDeEquipoAsignadasDevuelveLasPendientesDeEseResponsable() {
        UsuarioData ana = new UsuarioData();
        ana.setEmail("asignadas.ana@ua");
        ana.setPassword("12345678");
        Long idAna = usuarioService.registrar(ana).getId();
        UsuarioData luis = new UsuarioData();
        luis.setEmail("asignadas.luis@ua");
        luis.setPassword("12345678");
        Long idLuis = usuarioService.registrar(luis).getId();
        Long equipo = equipoService.crearEquipo("Asignadas", idAna).getId();
        equipoService.añadirUsuarioAEquipo(equipo, idLuis);

        Long sinFecha = tareaService.nuevaTareaEquipo(equipo, idAna, "Sin fecha").getId();
        Long tarde = tareaService.nuevaTareaEquipo(equipo, idAna, "Tarde").getId();
        tareaService.asignaFechas(tarde, null, LocalDate.now().plusDays(9));
        Long pronto = tareaService.nuevaTareaEquipo(equipo, idAna, "Pronto").getId();
        tareaService.asignaFechas(pronto, null, LocalDate.now().plusDays(1));
        tareaService.cambiaEstadoTarea(tareaService.nuevaTareaEquipo(equipo, idAna, "Hecha").getId(), EstadoTareaEnum.DONE);
        tareaService.cambiaEstadoTarea(tareaService.nuevaTareaEquipo(equipo, idAna, "Descartada").getId(), EstadoTareaEnum.DESCARTADA);
        tareaService.nuevaTareaEquipo(equipo, idLuis, "De Luis");
        tareaService.nuevaTareaEquipo(equipo, (Long) null, "Sin asignar");
        tareaService.nuevaTareaUsuario(idAna, "Personal");

        List<TareaData> asignadas = tareaService.tareasDeEquipoAsignadas(idAna);
        assertThat(asignadas).extracting(TareaData::getId).containsExactly(pronto, tarde, sinFecha);
        assertThat(asignadas.get(0).getEquipoNombre()).isEqualTo("Asignadas");
    }
}
