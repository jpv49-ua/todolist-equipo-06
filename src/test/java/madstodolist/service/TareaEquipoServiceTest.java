package madstodolist.service;

import madstodolist.dto.CategoriaData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.util.Set;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Tests del issue "Añadir tareas al equipo"
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaEquipoServiceTest {

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    TareaService tareaService;

    // Registra un usuario y devuelve su id
    Long addUsuarioBD(String email) {

        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");

        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void nuevaTareaEquipoConResponsableLaAsociaAlEquipoYAlResponsable() {

        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);

        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Cortar la cebolla");

        assertThat(tarea.getId()).isNotNull();
        assertThat(tarea.getTitulo()).isEqualTo("Cortar la cebolla");
        assertThat(tarea.getEquipoId()).isEqualTo(equipoId);
        assertThat(tarea.getResponsableIds()).containsExactly(usuarioId);
    }

    @Test
    public void nuevaTareaEquipoSinResponsableLaDejaSinAsignar() {

        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();

        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos");

        //La tarea pertenece al equipo pero no tiene responsable
        assertThat(tarea.getId()).isNotNull();
        assertThat(tarea.getEquipoId()).isEqualTo(equipoId);
        assertThat(tarea.getResponsableIds()).isEmpty();
    }

    @Test
    public void nuevaTareaEquipoConResponsableQueNoEsMiembroLanzaExcepcion() {

        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long ajenoId = addUsuarioBD("ajeno@ua");

        //No se puede asignarle una tarea del equipo
        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(equipoId, ajenoId, "Sacar la basura"))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void nuevaTareaEquipoConTituloVacioLanzaExcepcion() {

        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();

        //Lanza excepción cuando le asignas a la tarea un título vacío
        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(equipoId, null, "   "))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void nuevaTareaEquipoEnEquipoInexistenteLanzaExcepcion() {

        assertThatThrownBy(() -> tareaService.nuevaTareaEquipo(999L, null, "Tarea fantasma"))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void allTareasEquipoDevuelveSoloLasTareasDelEquipo() {

        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Cortar la cebolla");
        tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos");
        tareaService.nuevaTareaUsuario(usuarioId, "Renovar el DNI");

        List<TareaData> tareas = tareaService.allTareasEquipo(equipoId);

        assertThat(tareas).hasSize(2);
        assertThat(tareas).extracting(TareaData::getTitulo)
                .containsExactly("Cortar la cebolla", "Limpiar los platos");
    }

    @Test
    public void allTareasUsuarioNoDevuelveLasTareasDeEquipo() {

        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        tareaService.nuevaTareaUsuario(usuarioId, "Renovar el DNI");
        tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Cortar la cebolla");

        List<TareaData> tareas = tareaService.allTareasUsuario(usuarioId);


        //El listado personal solo contiene la tarea personal
        assertThat(tareas).hasSize(1);
        assertThat(tareas.get(0).getTitulo()).isEqualTo("Renovar el DNI");
    }

    @Test
    public void modificaTareaEquipoCambiaTituloYResponsable() {

        Long anaId = addUsuarioBD("ana@ua");
        Long pedroId = addUsuarioBD("pedro@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, pedroId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar cebolla").getId();


        TareaData tarea = tareaService.modificaTareaEquipo(tareaId, "Cortar la cebolla", pedroId);

        assertThat(tarea.getTitulo()).isEqualTo("Cortar la cebolla");
        assertThat(tarea.getResponsableIds()).containsExactly(pedroId);
        assertThat(tarea.getEquipoId()).isEqualTo(equipoId);
    }

    @Test
    public void modificaTareaEquipoPermiteDesasignarLaTarea() {

        Long anaId = addUsuarioBD("ana@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();

        TareaData tarea = tareaService.modificaTareaEquipo(tareaId, "Cortar la cebolla", (Long) null);

        // La tarea sigue en el equipo pero sin responsable
        assertThat(tarea.getResponsableIds()).isEmpty();
        assertThat(tarea.getEquipoId()).isEqualTo(equipoId);
    }

    @Test
    public void modificaTareaEquipoConResponsableAjenoLanzaExcepcion() {

        //Una tarea de equipo y un usuario que no pertenece al equipo
        Long anaId = addUsuarioBD("ana@ua");
        Long ajenoId = addUsuarioBD("ajeno@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Cortar la cebolla").getId();

        assertThatThrownBy(() -> tareaService.modificaTareaEquipo(tareaId, "Cortar la cebolla", ajenoId))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void modificaTareaEquipoSobreTareaPersonalLanzaExcepcion() {

        Long anaId = addUsuarioBD("ana@ua");
        Long tareaId = tareaService.nuevaTareaUsuario(anaId, "Renovar el DNI").getId();

        assertThatThrownBy(() -> tareaService.modificaTareaEquipo(tareaId, "Otro título", anaId))
                .isInstanceOf(TareaServiceException.class);
    }

    //
    // Categorías de las tareas de equipo
    //

    @Autowired
    CategoriaService categoriaService;

    @Test
    public void asignaCategoriaDelEquipoATareaDeEquipo() {
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();
        Long categoriaId = categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina").getId();

        tareaService.asignaCategorias(tareaId, Set.of(categoriaId));

        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getCategoriaIds()).containsExactly(categoriaId);
        assertThat(tarea.getCategorias()).extracting(CategoriaData::getNombre).containsExactly("Cocina");
    }

    @Test
    public void asignaCategoriaDeOtroEquipoOPersonalATareaDeEquipoLanzaExcepcion() {
        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long otroEquipoId = equipoService.crearEquipo("Proyecto P1").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Limpiar los platos").getId();

        Long categoriaOtroEquipo = categoriaService.nuevaCategoriaEquipo(otroEquipoId, "Cocina").getId();
        Long categoriaPersonal = categoriaService.nuevaCategoriaUsuario(usuarioId, "Casa").getId();

        assertThatThrownBy(() -> tareaService.asignaCategorias(tareaId, Set.of(categoriaOtroEquipo)))
                .isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.asignaCategorias(tareaId, Set.of(categoriaPersonal)))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void asignaCategoriaDeEquipoATareaPersonalLanzaExcepcion() {
        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        Long tareaPersonal = tareaService.nuevaTareaUsuario(usuarioId, "Renovar DNI").getId();
        Long categoriaEquipo = categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina").getId();

        assertThatThrownBy(() -> tareaService.asignaCategorias(tareaPersonal, Set.of(categoriaEquipo)))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void allTareasEquipoFiltraPorCategoria() {
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long platos = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();
        tareaService.nuevaTareaEquipo(equipoId, null, "Pagar la luz");
        Long categoriaId = categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina").getId();
        tareaService.asignaCategorias(platos, Set.of(categoriaId));

        assertThat(tareaService.allTareasEquipo(equipoId, categoriaId))
                .extracting(TareaData::getTitulo).containsExactly("Limpiar los platos");
        assertThat(tareaService.allTareasEquipo(equipoId, null)).hasSize(2);
    }

    @Test
    public void allTareasEquipoFiltraPorDestacadas() {
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long platos = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();
        tareaService.nuevaTareaEquipo(equipoId, null, "Pagar la luz");
        tareaService.cambiaDestacada(platos, true);
        Long categoriaId = categoriaService.nuevaCategoriaEquipo(equipoId, "Cocina").getId();

        assertThat(tareaService.allTareasEquipo(equipoId, null, true))
                .extracting(TareaData::getTitulo).containsExactly("Limpiar los platos");
        assertThat(tareaService.allTareasEquipo(equipoId, null, false)).hasSize(2);
        // destacadas de una categoría que no tiene ninguna
        assertThat(tareaService.allTareasEquipo(equipoId, categoriaId, true)).isEmpty();
    }

    @Test
    public void allTareasEquipoFiltraPorEstado() {
        // GIVEN un equipo con una tarea por hacer asignada, una en progreso sin asignar y una hecha
        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Cortar la cebolla");
        Long basura = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        tareaService.cambiaEstadoTarea(basura, EstadoTareaEnum.IN_PROGRESS);
        Long platos = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Fregar los platos").getId();
        tareaService.cambiaEstadoTarea(platos, EstadoTareaEnum.DONE);

        // WHEN, THEN solo salen las del estado pedido, asignadas o no,
        // y las hechas aunque no se pida ver las completadas
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, false, EstadoTareaEnum.TODO))
                .extracting(TareaData::getTitulo).containsExactly("Cortar la cebolla");
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, false, EstadoTareaEnum.IN_PROGRESS))
                .extracting(TareaData::getTitulo).containsExactly("Sacar la basura");
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, false, EstadoTareaEnum.DONE))
                .extracting(TareaData::getTitulo).containsExactly("Fregar los platos");
    }

    @Test
    public void restauraTareaRecuperaUnaTareaDeEquipoConSuResponsable() {

        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Cortar la cebolla").getId();

        TareaData recuperada = tareaService.restauraTarea(tareaService.borraTarea(tareaId));

        assertThat(recuperada.getEquipoId()).isEqualTo(equipoId);
        assertThat(recuperada.getResponsableIds()).containsExactly(usuarioId);
        assertThat(tareaService.allTareasEquipo(equipoId)).extracting(TareaData::getTitulo)
                .containsExactly("Cortar la cebolla");
    }

    @Test
    public void restauraTareaDeEquipoSinAsignarSiElResponsableYaNoEsMiembro() {

        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Cortar la cebolla").getId();
        TareaData copia = tareaService.borraTarea(tareaId);
        equipoService.eliminarUsuarioDeEquipo(equipoId, usuarioId);

        TareaData recuperada = tareaService.restauraTarea(copia);

        assertThat(recuperada.getEquipoId()).isEqualTo(equipoId);
        assertThat(recuperada.getResponsableIds()).isEmpty();
    }

    @Test
    public void restauraTareaDeUnEquipoEliminadoLanzaExcepcion() {

        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();
        TareaData copia = tareaService.borraTarea(tareaId);
        equipoService.eliminarEquipo(equipoId);

        assertThatThrownBy(() -> tareaService.restauraTarea(copia))
                .isInstanceOf(TareaServiceException.class);
    }

    @Test
    public void nuevaTareaEquipoEstadoPorHacerPorDefecto() {

        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();

        TareaData tarea = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos");

        assertThat(tarea.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
    }

    @Test
    public void cambiaEstadoDeTareaDeEquipoNoAlteraResponsableNiEquipo() {

        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Cortar la cebolla").getId();

        TareaData tarea = tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);

        assertThat(tarea.getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
        assertThat(tarea.getEquipoId()).isEqualTo(equipoId);
        assertThat(tarea.getResponsableIds()).containsExactly(usuarioId);
    }

    @Test
    public void asignaFechasFuncionaIgualEnUnaTareaDeEquipo() {
        // GIVEN una tarea de equipo sin asignar
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();

        // WHEN se le asignan fechas
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));

        // THEN se guardan y la tarea sigue siendo del equipo
        TareaData tarea = tareaService.findById(tareaId);
        assertThat(tarea.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tarea.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
        assertThat(tarea.getEquipoId()).isEqualTo(equipoId);
    }

    @Test
    public void allTareasEquipoBuscaEnTituloYComentarioSinDistinguirMayusculasNiTildes() {
        // GIVEN
        // Un equipo con "Cortar la cebolla" (asignada), "Sacar la basura" (sin asignar,
        // con el comentario "Antes del CAMIÓN") y "Fregar los platos" (sin comentario),
        Long usuarioId = addUsuarioBD("user@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, usuarioId);
        tareaService.nuevaTareaEquipo(equipoId, usuarioId, "Cortar la cebolla");
        Long basura = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        tareaService.guardaDescripcion(basura, "Antes del CAMIÓN");
        tareaService.nuevaTareaEquipo(equipoId, null, "Fregar los platos");

        // WHEN, THEN
        // se encuentra en el título y en el comentario, sin distinguir mayúsculas ni tildes,
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, false, null, "CEBOLLA"))
                .extracting(TareaData::getTitulo).containsExactly("Cortar la cebolla");
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, false, null, "camion"))
                .extracting(TareaData::getTitulo).containsExactly("Sacar la basura");
        // y un texto vacío no filtra.
        assertThat(tareaService.allTareasEquipo(equipoId, null, false, false, null, " ")).hasSize(3);
    }

    @Test
    public void tareasEquipoEnPeriodoDevuelveLasTareasDelEquipoQueSeSolapanConElPeriodo() {
        // GIVEN un equipo con una tarea de diciembre, otra de enero y otra sin fechas
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long diciembreId = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();
        tareaService.asignaFechas(diciembreId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        Long eneroId = tareaService.nuevaTareaEquipo(equipoId, null, "Pagar la luz").getId();
        tareaService.asignaFechas(eneroId, LocalDate.of(2027, 1, 5), null);
        tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura");

        // WHEN se piden las tareas del equipo de diciembre
        List<TareaData> tareas = tareaService.tareasEquipoEnPeriodo(equipoId,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        // THEN solo sale la de diciembre
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Limpiar los platos");
    }

    //
    // Tareas recurrentes de equipo
    //

    @Autowired
    HitoService hitoService;

    // Las tareas del equipo con ese título que no son la indicada (la repetición creada al completarla)
    private List<TareaData> otrasConTitulo(Long equipoId, String titulo, Long idOriginal) {
        return tareaService.allTareasEquipo(equipoId).stream()
                .filter(t -> t.getTitulo().equals(titulo) && !t.getId().equals(idOriginal))
                .collect(java.util.stream.Collectors.toList());
    }

    @Test
    public void completarUnaTareaRecurrenteDeEquipoCopiaResponsablesYCategoriasPeroNoElHito() {
        // GIVEN
        // En un equipo con Ana y Luis, "Sacar la basura", semanal desde el 1 de diciembre,
        // de los dos, con la categoría Casa y en el hito "Diciembre",
        Long anaId = addUsuarioBD("ana@ua");
        Long luisId = addUsuarioBD("luis@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        Long casa = categoriaService.nuevaCategoriaEquipo(equipoId, "Casa").getId();
        Long hito = hitoService.nuevoHito(equipoId, "Diciembre", null, null).getId();
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, List.of(anaId, luisId), "Sacar la basura", anaId).getId();
        Long otra = tareaService.nuevaTareaEquipo(equipoId, null, "Otra tarea").getId();
        tareaService.asignaCategorias(tareaId, Set.of(casa));
        tareaService.asignaHito(tareaId, hito);
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.SEMANAL);

        // WHEN
        // Luis la completa,
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DONE, luisId);

        // THEN
        // el original deja de ser recurrente
        assertThat(tareaService.findById(tareaId).getRecurrencia()).isNull();
        // y hay una tarea nueva del equipo, por hacer, semanal, una semana después,
        // de Ana y Luis, con la categoría Casa, sin hito, creada por Luis y al final del tablero.
        List<TareaData> nuevas = otrasConTitulo(equipoId, "Sacar la basura", tareaId);
        assertThat(nuevas).hasSize(1);
        TareaData nueva = nuevas.get(0);
        assertThat(nueva.getEquipoId()).isEqualTo(equipoId);
        assertThat(nueva.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(nueva.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
        assertThat(nueva.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(nueva.getResponsableIds()).containsExactlyInAnyOrder(anaId, luisId);
        assertThat(nueva.getCategoriaIds()).containsExactly(casa);
        assertThat(nueva.getHitoId()).isNull();
        assertThat(nueva.getCreadaPorId()).isEqualTo(luisId);
        assertThat(nueva.getPosicion()).isGreaterThan(tareaService.findById(otra).getPosicion());
    }

    @Autowired
    madstodolist.repository.EquipoRepository equipoRepository;

    @Autowired
    madstodolist.repository.TareaRepository tareaRepository;

    @Test
    public void enUnEquipoConectadoAGitHubLaSiguienteRepeticionQuedaPendienteDeCrearSuIssue() {
        // GIVEN
        // Un equipo conectado a un repositorio de GitHub (sin llamar a GitHub: solo se guarda el repo)
        // con "Sacar la basura", diaria, que ya tiene su issue, su tarjeta y un assignee ajeno,
        Long anaId = addUsuarioBD("ana@ua");
        Long luisId = addUsuarioBD("luis@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        equipoService.añadirUsuarioAEquipo(equipoId, luisId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Sacar la basura", anaId).getId();
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.DIARIA);
        madstodolist.model.Equipo equipo = equipoRepository.findById(equipoId).orElseThrow();
        equipo.setGithubRepo("dueno/repo");
        equipoRepository.save(equipo);
        madstodolist.model.Tarea original = tareaRepository.findById(tareaId).orElseThrow();
        original.setGithubIssue(7);
        original.setGithubItemId("PVTI_1");
        original.setGithubHuella("huella");
        original.setGithubAjenos(List.of("ajeno"));
        original.setGithubPendiente(false);
        tareaRepository.save(original);

        // WHEN
        // Luis la completa,
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DONE, luisId);

        // THEN
        // la siguiente repetición no tiene nada de GitHub de la original y queda pendiente
        // de crear su issue con el token de Luis, como cualquier tarea nueva.
        Long idNueva = otrasConTitulo(equipoId, "Sacar la basura", tareaId).get(0).getId();
        madstodolist.model.Tarea nueva = tareaRepository.findById(idNueva).orElseThrow();
        assertThat(nueva.getGithubIssue()).isNull();
        assertThat(nueva.getGithubItemId()).isNull();
        assertThat(nueva.getGithubHuella()).isNull();
        assertThat(nueva.getGithubAjenos()).isEmpty();
        assertThat(nueva.isGithubPendiente()).isTrue();
        assertThat(nueva.getGithubPendienteUsuario().getId()).isEqualTo(luisId);
    }

    @Test
    public void moverAHechaEnElTableroUnaTareaRecurrenteCreaLaSiguiente() {
        // GIVEN
        // Un equipo con Ana y "Regar las plantas", diaria hasta el 1 de diciembre, en En progreso,
        Long anaId = addUsuarioBD("ana@ua");
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        equipoService.añadirUsuarioAEquipo(equipoId, anaId);
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Regar las plantas").getId();
        tareaService.asignaFechas(tareaId, null, LocalDate.of(2026, 12, 1));
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.DIARIA);
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.IN_PROGRESS);

        // WHEN
        // Ana la arrastra a la columna Hecha,
        TareaData movida = tareaService.mueveTarea(tareaId, EstadoTareaEnum.DONE, null, anaId);

        // THEN
        // queda hecha y sin recurrencia, y hay una nueva por hacer, diaria y un día después,
        // creada por Ana.
        assertThat(movida.getEstado()).isEqualTo(EstadoTareaEnum.DONE);
        assertThat(movida.getRecurrencia()).isNull();
        List<TareaData> nuevas = otrasConTitulo(equipoId, "Regar las plantas", tareaId);
        assertThat(nuevas).hasSize(1);
        assertThat(nuevas.get(0).getEstado()).isEqualTo(EstadoTareaEnum.TODO);
        assertThat(nuevas.get(0).getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.DIARIA);
        assertThat(nuevas.get(0).getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 2));
        assertThat(nuevas.get(0).getCreadaPorId()).isEqualTo(anaId);
    }

    @Test
    public void moverDentroDeHechaUnaTareaRecurrenteYaHechaNoCreaOtra() {
        // GIVEN
        // Un equipo con "Regar las plantas", diaria, ya hecha (sin recurrencia aún al completarla),
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, null, "Regar las plantas").getId();
        tareaService.cambiaEstadoTarea(tareaId, EstadoTareaEnum.DONE);
        tareaService.asignaFechas(tareaId, LocalDate.of(2026, 12, 1), null);
        tareaService.asignaRecurrencia(tareaId, RecurrenciaTareaEnum.DIARIA);

        // WHEN
        // se mueve dentro de la columna Hecha,
        tareaService.mueveTarea(tareaId, EstadoTareaEnum.DONE, null);

        // THEN
        // no se crea ninguna repetición.
        assertThat(tareaService.allTareasEquipo(equipoId)).hasSize(1);
    }

    @Test
    public void tareasEquipoEnPeriodoNoDevuelveLasTareasDescartadas() {
        // GIVEN un equipo con dos tareas de diciembre, una de ellas descartada
        Long equipoId = equipoService.crearEquipo("Piso compartido").getId();
        Long platosId = tareaService.nuevaTareaEquipo(equipoId, null, "Limpiar los platos").getId();
        tareaService.asignaFechas(platosId, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 15));
        Long basuraId = tareaService.nuevaTareaEquipo(equipoId, null, "Sacar la basura").getId();
        tareaService.asignaFechas(basuraId, null, LocalDate.of(2026, 12, 20));
        tareaService.cambiaEstadoTarea(basuraId, EstadoTareaEnum.DESCARTADA);

        // WHEN se piden las tareas del equipo de diciembre
        List<TareaData> tareas = tareaService.tareasEquipoEnPeriodo(equipoId,
                LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        // THEN la descartada no sale
        assertThat(tareas).extracting(TareaData::getTitulo).containsExactly("Limpiar los platos");
    }
}
