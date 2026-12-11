package madstodolist.service;

import madstodolist.dto.UsuarioData;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.EstadoTareaEnum;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

// TareaService (tareas de equipo, tablero, hitos y categorías) y HitoService lanzan sus excepciones
// con código de mensaje, y getMessage() sigue siendo el mismo texto en español de antes.
// También el aviso del límite de tareas en progreso se puede pedir en otro idioma.
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class ExcepcionesTareasEquipoConCodigoTest {

    @Autowired
    private TareaService tareaService;

    @Autowired
    private HitoService hitoService;

    @Autowired
    private EquipoService equipoService;

    @Autowired
    private CategoriaService categoriaService;

    @Autowired
    private UsuarioService usuarioService;

    private Long anaId;
    private Long beaId;
    private Long equipoId;

    private Long registra(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @BeforeEach
    public void datos() {
        anaId = registra("ana@ua");
        beaId = registra("bea@ua");
        equipoId = equipoService.crearEquipo("Proyecto", anaId).getId();
    }

    private static void compruebaCodigo(ExcepcionConCodigo e, String codigo, String textoEspanyol) {
        assertThat(e).isNotNull();
        assertThat(e.getCodigo()).isEqualTo(codigo);
        assertThat(e.getMessage()).isEqualTo(textoEspanyol);
    }

    @Test
    public void losErroresDeLasTareasDeEquipoLlevanCodigo() {
        // GIVEN
        // Una tarea de Ana en el equipo, otra personal y una categoría personal de Ana
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Crear la API").getId();
        Long personalId = tareaService.nuevaTareaUsuario(anaId, "Comprar pan").getId();
        Long categoriaId = categoriaService.nuevaCategoriaUsuario(anaId, "Casa", ColorCategoriaEnum.AZUL).getId();

        // WHEN, THEN
        // cada error lleva su código y el texto en español de siempre
        compruebaCodigo(catchThrowableOfType(() -> tareaService.nuevaTareaUsuario(12345L, "Pan"),
                        TareaServiceException.class),
                "tarea.error.usuarioNoExisteAlCrear", "Usuario 12345 no existe al crear tarea Pan");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.nuevaTareaEquipo(equipoId, (Long) null, " "),
                        TareaServiceException.class),
                "tarea.error.tituloVacio", "El título de la tarea no puede estar vacío");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.nuevaTareaEquipo(12345L, (Long) null, "Pan"),
                        TareaServiceException.class),
                "tarea.error.equipoNoExisteAlCrear", "Equipo 12345 no existe al crear tarea Pan");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.nuevaTareaEquipo(equipoId, 12345L, "Pan"),
                        TareaServiceException.class),
                "equipo.error.usuarioNoExiste", "Usuario 12345 no existe");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.nuevaTareaEquipo(equipoId, beaId, "Pan"),
                        TareaServiceException.class),
                "equipo.error.noPertenece", "Usuario " + beaId + " no pertenece al equipo " + equipoId);
        compruebaCodigo(catchThrowableOfType(() -> tareaService.mueveTarea(12345L, EstadoTareaEnum.TODO, null, null),
                        TareaServiceException.class),
                "tarea.error.noExiste", "No existe tarea con id 12345");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.mueveTarea(personalId, EstadoTareaEnum.TODO, null, null),
                        TareaServiceException.class),
                "tarea.error.sinEquipo", "La tarea " + personalId + " no pertenece a ningún equipo");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.mueveTarea(tareaId, EstadoTareaEnum.DONE, tareaId, null),
                        TareaServiceException.class),
                "tarea.error.noEstaEnColumna", "La tarea " + tareaId + " no está en esa columna del tablero");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.cambiaResponsable(tareaId, null, anaId),
                        TareaServiceException.class),
                "tarea.error.yaResponsable", "ese miembro ya es responsable de la tarea");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.allTareasEquipo(12345L),
                        TareaServiceException.class),
                "tarea.error.equipoNoExisteAlListar", "Equipo 12345 no existe al listar tareas");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.allTareasUsuario(12345L),
                        TareaServiceException.class),
                "tarea.error.usuarioNoExisteAlListar", "Usuario 12345 no existe al listar tareas ");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.modificaTarea(12345L, "Pan"),
                        TareaServiceException.class),
                "tarea.error.noExiste", "No existe tarea con id 12345");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.usuarioContieneTarea(12345L, tareaId),
                        TareaServiceException.class),
                "tarea.error.noExisteTareaOUsuario", "No existe tarea o usuario id");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.modificaTareaEquipo(tareaId, "", List.of()),
                        TareaServiceException.class),
                "tarea.error.tituloVacio", "El título de la tarea no puede estar vacío");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.cambiaEstadoTarea(tareaId, null, anaId),
                        TareaServiceException.class),
                "tarea.error.estadoNulo", "El estado de la tarea no puede ser nulo");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.asignaCategorias(tareaId, Set.of(12345L)),
                        TareaServiceException.class),
                "categoria.error.noExiste", "No existe categoría con id 12345");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.asignaCategorias(tareaId, Set.of(categoriaId)),
                        TareaServiceException.class),
                "categoria.error.noSePuedeUsar",
                "La categoría " + categoriaId + " no se puede usar en la tarea " + tareaId);
    }

    @Test
    public void losErroresDeLosHitosLlevanCodigo() {
        // GIVEN
        // Una tarea del equipo y un hito de otro equipo
        Long tareaId = tareaService.nuevaTareaEquipo(equipoId, anaId, "Crear la API").getId();
        Long otroEquipoId = equipoService.crearEquipo("Otro", anaId).getId();
        Long hitoAjenoId = hitoService.nuevoHito(otroEquipoId, "Versión 1.0", null, null).getId();

        // WHEN, THEN
        // cada error lleva su código y el texto en español de siempre
        compruebaCodigo(catchThrowableOfType(() -> tareaService.asignaHito(tareaId, 12345L),
                        TareaServiceException.class),
                "hito.error.noExiste", "No existe el hito 12345");
        compruebaCodigo(catchThrowableOfType(() -> tareaService.asignaHito(tareaId, hitoAjenoId),
                        TareaServiceException.class),
                "hito.error.deOtroEquipo", "El hito no es del equipo de la tarea");
        compruebaCodigo(catchThrowableOfType(() -> hitoService.findById(12345L),
                        HitoServiceException.class),
                "hito.error.noExiste", "No existe el hito 12345");
        compruebaCodigo(catchThrowableOfType(() -> hitoService.nuevoHito(equipoId, " ", null, null),
                        HitoServiceException.class),
                "hito.error.nombreVacio", "El nombre del hito no puede estar vacío");
        compruebaCodigo(catchThrowableOfType(() -> hitoService.nuevoHito(12345L, "Versión 2", null, null),
                        HitoServiceException.class),
                "hito.error.equipoNoExiste", "No existe el equipo 12345");
    }

    @Test
    public void elAvisoDelLimiteEnProgresoSalePorIdioma() {
        // GIVEN
        // Un equipo con límite 1 y dos tareas en progreso
        equipoService.cambiaLimiteEnProgreso(equipoId, 1);
        for (String titulo : List.of("Una", "Otra")) {
            Long id = tareaService.nuevaTareaEquipo(equipoId, anaId, titulo).getId();
            tareaService.cambiaEstadoTarea(id, EstadoTareaEnum.IN_PROGRESS, anaId);
        }

        // WHEN, THEN
        // el aviso sale en español, como siempre, o en el idioma que se pida
        assertThat(equipoService.avisoLimiteEnProgreso(equipoId))
                .isEqualTo("El equipo ya tiene 2 tareas en progreso (límite 1)");
        assertThat(equipoService.avisoLimiteEnProgreso(equipoId, Locale.ENGLISH))
                .isEqualTo("The team already has 2 tasks in progress (limit 1)");
    }
}
