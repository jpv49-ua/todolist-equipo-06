package madstodolist.repository;


import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import madstodolist.model.Tarea;
import madstodolist.model.Usuario;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

import madstodolist.model.Equipo;
import madstodolist.repository.EquipoRepository;

@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaTest {

    @Autowired
    UsuarioRepository usuarioRepository;

    @Autowired
    TareaRepository tareaRepository;

    @Autowired
    private EquipoRepository equipoRepository;

    //
    // Tests modelo Tarea en memoria, sin la conexión con la BD
    //

    @Test
    public void crearTarea() {
        // GIVEN
        // Un usuario nuevo creado en memoria, sin conexión con la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        // WHEN
        // se crea una nueva tarea con ese usuario,

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // THEN
        // el título y el usuario de la tarea son los correctos.

        assertThat(tarea.getTitulo()).isEqualTo("Práctica 1 de MADS");
        assertThat(tarea.getUsuario()).isEqualTo(usuario);
    }

    @Test
    public void laListaDeTareasDeUnUsuarioSeActualizaEnMemoriaConUnaNuevaTarea() {
        // GIVEN
        // Un usuario nuevo creado en memoria, sin conexión con la BD,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");

        // WHEN
        // se crea una tarea de ese usuario,

        Set<Tarea> tareas = usuario.getTareas();
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // THEN
        // la tarea creada se ha añadido a la lista de tareas del usuario.

        assertThat(usuario.getTareas()).contains(tarea);
        assertThat(tareas).contains(tarea);
    }

    @Test
    public void comprobarIgualdadTareasSinId() {
        // GIVEN
        // Creadas tres tareas sin identificador, y dos de ellas con
        // la misma descripción

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS");
        Tarea tarea2 = new Tarea(usuario, "Práctica 1 de MADS");
        Tarea tarea3 = new Tarea(usuario, "Pagar el alquiler");

        // THEN
        // son iguales (Equal) las tareas que tienen la misma descripción.

        assertThat(tarea1).isEqualTo(tarea2);
        assertThat(tarea1).isNotEqualTo(tarea3);
    }

    @Test
    public void comprobarIgualdadTareasConId() {
        // GIVEN
        // Creadas tres tareas con distintas descripciones y dos de ellas
        // con el mismo identificador,

        Usuario usuario = new Usuario("juan.gutierrez@gmail.com");
        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS");
        Tarea tarea2 = new Tarea(usuario, "Lavar la ropa");
        Tarea tarea3 = new Tarea(usuario, "Pagar el alquiler");
        tarea1.setId(1L);
        tarea2.setId(2L);
        tarea3.setId(1L);

        // THEN
        // son iguales (Equal) las tareas que tienen el mismo identificador.

        assertThat(tarea1).isEqualTo(tarea3);
        assertThat(tarea1).isNotEqualTo(tarea2);
    }

    @Test
    public void cadaEstadoTieneSuDescripcionEnEspañol() {
        assertThat(EstadoTareaEnum.TODO.getDescripcion()).isEqualTo("Por hacer");
        assertThat(EstadoTareaEnum.IN_PROGRESS.getDescripcion()).isEqualTo("En progreso");
        assertThat(EstadoTareaEnum.DONE.getDescripcion()).isEqualTo("Hecha");
    }

    @Test
    public void tareaConEstadoPorDefecto() {
        // GIVEN
        // Un usuario y una tarea en memoria
        Usuario usuario = new Usuario("user@ua");
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN & THEN
        // comprobamos que tiene asignado el estado por defecto
        assertThat(tarea.getEstado()).isEqualTo(EstadoTareaEnum.TODO);
    }

    //
    // Tests TareaRepository.
    // El código que trabaja con repositorios debe
    // estar en un entorno transactional, para que todas las peticiones
    // estén en la misma conexión a la base de datos, las entidades estén
    // conectadas y sea posible acceder a colecciones LAZY.
    //

    @Test
    @Transactional
    public void guardarTareaEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos.

        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN
        // salvamos la tarea en la BD,

        tareaRepository.save(tarea);

        // THEN
        // se actualiza el id de la tarea,

        assertThat(tarea.getId()).isNotNull();

        // y con ese identificador se recupera de la base de datos la tarea
        // con los valores correctos de las propiedades y la relación con
        // el usuario actualizado también correctamente (la relación entre tarea
        // y usuario es EAGER).

        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getTitulo()).isEqualTo(tarea.getTitulo());
        assertThat(tareaBD.getUsuario()).isEqualTo(usuario);
    }

    @Test
    @Transactional
    public void salvarTareaDeEquipoSinResponsableEsPosible() {
        // GIVEN
        // Un equipo en la base de datos
        Equipo equipo = new Equipo("Equipo A");
        equipoRepository.save(equipo);

        // WHEN
        // salvamos una tarea de ese equipo sin responsable asignado
        Tarea tarea = new Tarea(equipo, "Cortar la cebolla");
        tareaRepository.save(tarea);

        // THEN
        // la tarea se guarda correctamente y no tiene responsable
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD).isNotNull();
        assertThat(tareaBD.getUsuario()).isNull();
        assertThat(tareaBD.getEquipo()).isEqualTo(equipo);
    }

    @Test
    @Transactional
    public void unUsuarioTieneUnaListaDeTareas() {
        // GIVEN
        // Un usuario con 2 tareas en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Long usuarioId = usuario.getId();

        Tarea tarea1 = new Tarea(usuario, "Práctica 1 de MADS");
        Tarea tarea2 = new Tarea(usuario, "Renovar el DNI");
        tareaRepository.save(tarea1);
        tareaRepository.save(tarea2);

        // WHEN
        // recuperamos el ususario de la base de datos,

        Usuario usuarioRecuperado = usuarioRepository.findById(usuarioId).orElse(null);

        // THEN
        // su lista de tareas también se recupera, porque se ha
        // definido la relación de usuario y tareas como EAGER.

        assertThat(usuarioRecuperado.getTareas()).hasSize(2);
    }

    @Test
    @Transactional
    public void añadirUnaTareaAUnUsuarioEnBD() {
        // GIVEN
        // Un usuario en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Long usuarioId = usuario.getId();

        // WHEN
        // Creamos una nueva tarea con el usuario recuperado de la BD
        // y la salvamos,

        Usuario usuarioBD = usuarioRepository.findById(usuarioId).orElse(null);
        Tarea tarea = new Tarea(usuarioBD, "Práctica 1 de MADS");
        tareaRepository.save(tarea);
        Long tareaId = tarea.getId();

        // THEN
        // la tarea queda guardada en la BD asociada al usuario

        Tarea tareaBD = tareaRepository.findById(tareaId).orElse(null);
        assertThat(tareaBD).isEqualTo(tarea);
        assertThat(tarea.getUsuario()).isEqualTo(usuarioBD);

        // y si recuperamos el usuario se obtiene la nueva tarea
        usuarioBD = usuarioRepository.findById(usuarioId).orElse(null);
        assertThat(usuarioBD.getTareas()).contains(tareaBD);
    }


    @Test
    @Transactional
    public void cambioEnLaEntidadEnTransactionalModificaLaBD() {
        // GIVEN
        // Un usuario y una tarea en la base de datos
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tareaRepository.save(tarea);

        // Recuperamos la tarea
        Long tareaId = tarea.getId();
        tarea = tareaRepository.findById(tareaId).orElse(null);

        // WHEN
        // modificamos la descripción de la tarea

        tarea.setTitulo("Esto es una prueba");

        // THEN
        // la descripción queda actualizada en la BD.

        Tarea tareaBD = tareaRepository.findById(tareaId).orElse(null);
        assertThat(tareaBD.getTitulo()).isEqualTo(tarea.getTitulo());
    }

    @Test
    @Transactional
    public void guardarEstadoDeTareaEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos y una tarea con estado IN_PROGRESS.
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tarea.setEstado(EstadoTareaEnum.IN_PROGRESS);

        // WHEN
        // guardamos la tarea en la BD,
        tareaRepository.save(tarea);

        // THEN
        // al recuperarla por su identificador conserva el estado.
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getEstado()).isEqualTo(EstadoTareaEnum.IN_PROGRESS);
    }

    @Test
    public void unaTareaNuevaNoEstaDestacada() {
        // GIVEN, WHEN
        // una tarea nueva creada en memoria,
        Tarea tarea = new Tarea(new Usuario("user@ua"), "Práctica 1 de MADS");

        // THEN
        // no está destacada.
        assertThat(tarea.isDestacada()).isFalse();
    }

    @Test
    @Transactional
    public void guardarTareaDestacadaEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos y una tarea destacada.
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tarea.setDestacada(true);

        // WHEN
        // guardamos la tarea en la BD,
        tareaRepository.save(tarea);

        // THEN
        // al recuperarla sigue destacada.
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.isDestacada()).isTrue();
    }

    @Test
    public void cadaPrioridadTieneSuDescripcionYSuColor() {
        assertThat(PrioridadTareaEnum.BAJA.getDescripcion()).isEqualTo("Baja");
        assertThat(PrioridadTareaEnum.BAJA.getHex()).isEqualTo("#1e7e34");
        assertThat(PrioridadTareaEnum.MEDIA.getDescripcion()).isEqualTo("Media");
        assertThat(PrioridadTareaEnum.MEDIA.getHex()).isEqualTo("#c35400");
        assertThat(PrioridadTareaEnum.ALTA.getDescripcion()).isEqualTo("Alta");
        assertThat(PrioridadTareaEnum.ALTA.getHex()).isEqualTo("#c82333");
    }

    @Test
    public void unaTareaNuevaTienePrioridadMedia() {
        // GIVEN, WHEN
        // una tarea nueva creada en memoria,
        Tarea tarea = new Tarea(new Usuario("user@ua"), "Práctica 1 de MADS");

        // THEN
        // tiene la prioridad por defecto, MEDIA.
        assertThat(tarea.getPrioridad()).isEqualTo(PrioridadTareaEnum.MEDIA);
    }

    @Test
    @Transactional
    public void guardarPrioridadDeTareaEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos y una tarea con prioridad ALTA.
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tarea.setPrioridad(PrioridadTareaEnum.ALTA);

        // WHEN
        // guardamos la tarea en la BD,
        tareaRepository.save(tarea);

        // THEN
        // al recuperarla conserva la prioridad.
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getPrioridad()).isEqualTo(PrioridadTareaEnum.ALTA);
    }

    @Test
    public void guardarTareaSinPrioridadEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos y una tarea sin prioridad.
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tarea.setPrioridad(null);

        // WHEN
        // guardamos la tarea en la BD,
        tareaRepository.save(tarea);

        // THEN
        // al recuperarla sigue sin prioridad.
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getPrioridad()).isNull();
    }

    @Test
    @Transactional
    public void guardarFechasDeInicioYFinDeTareaEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos y una tarea con fecha de inicio y de fin.
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");
        tarea.setFechaInicio(LocalDate.of(2026, 12, 1));
        tarea.setFechaFin(LocalDate.of(2026, 12, 15));

        // WHEN
        // guardamos la tarea en la BD,
        tareaRepository.save(tarea);

        // THEN
        // al recuperarla conserva las dos fechas.
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getFechaInicio()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tareaBD.getFechaFin()).isEqualTo(LocalDate.of(2026, 12, 15));
    }

    @Test
    @Transactional
    public void unaTareaSinFechasSeGuardaSinFechas() {
        // GIVEN
        // Un usuario en la base de datos y una tarea a la que no se le ponen fechas.
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);
        Tarea tarea = new Tarea(usuario, "Práctica 1 de MADS");

        // WHEN
        // guardamos la tarea en la BD,
        tareaRepository.save(tarea);

        // THEN
        // al recuperarla no tiene fechas: son opcionales.
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getFechaInicio()).isNull();
        assertThat(tareaBD.getFechaFin()).isNull();
    }

    //
    // Tareas recurrentes
    //

    @Test
    public void cadaRecurrenciaTieneSuDescripcion() {
        assertThat(RecurrenciaTareaEnum.DIARIA.getDescripcion()).isEqualTo("Diaria");
        assertThat(RecurrenciaTareaEnum.SEMANAL.getDescripcion()).isEqualTo("Semanal");
        assertThat(RecurrenciaTareaEnum.MENSUAL.getDescripcion()).isEqualTo("Mensual");
    }

    @Test
    public void siguienteAvanzaUnDiaUnaSemanaOUnMes() {
        // GIVEN
        // El 10 de marzo de 2026,
        LocalDate fecha = LocalDate.of(2026, 3, 10);

        // WHEN, THEN
        // la siguiente fecha es la del día, la semana o el mes siguiente.
        assertThat(RecurrenciaTareaEnum.DIARIA.siguiente(fecha)).isEqualTo(LocalDate.of(2026, 3, 11));
        assertThat(RecurrenciaTareaEnum.SEMANAL.siguiente(fecha)).isEqualTo(LocalDate.of(2026, 3, 17));
        assertThat(RecurrenciaTareaEnum.MENSUAL.siguiente(fecha)).isEqualTo(LocalDate.of(2026, 4, 10));
    }

    @Test
    public void siguienteCambiaDeMesYDeAnyoYAjustaElFinDeMes() {
        // GIVEN, WHEN, THEN
        // el día y la semana siguientes pueden caer en otro mes o en otro año,
        assertThat(RecurrenciaTareaEnum.DIARIA.siguiente(LocalDate.of(2026, 12, 31))).isEqualTo(LocalDate.of(2027, 1, 1));
        assertThat(RecurrenciaTareaEnum.SEMANAL.siguiente(LocalDate.of(2026, 1, 28))).isEqualTo(LocalDate.of(2026, 2, 4));
        // y el mes siguiente del 31 de enero es el último día de febrero (28, o 29 en un año bisiesto).
        assertThat(RecurrenciaTareaEnum.MENSUAL.siguiente(LocalDate.of(2026, 1, 31))).isEqualTo(LocalDate.of(2026, 2, 28));
        assertThat(RecurrenciaTareaEnum.MENSUAL.siguiente(LocalDate.of(2028, 1, 31))).isEqualTo(LocalDate.of(2028, 2, 29));
    }

    @Test
    public void unaTareaNuevaNoEsRecurrente() {
        // GIVEN, WHEN
        // una tarea nueva creada en memoria,
        Tarea tarea = new Tarea(new Usuario("user@ua"), "Regar las plantas");

        // THEN
        // no se repite.
        assertThat(tarea.getRecurrencia()).isNull();
    }

    @Test
    @Transactional
    public void guardarRecurrenciaDeTareaEnBaseDatos() {
        // GIVEN
        // Un usuario en la base de datos y una tarea semanal.
        Usuario usuario = new Usuario("user@ua");
        usuarioRepository.save(usuario);

        Tarea tarea = new Tarea(usuario, "Regar las plantas");
        tarea.setRecurrencia(RecurrenciaTareaEnum.SEMANAL);

        // WHEN
        // guardamos la tarea en la BD,
        tareaRepository.save(tarea);

        // THEN
        // al recuperarla sigue siendo semanal.
        Tarea tareaBD = tareaRepository.findById(tarea.getId()).orElse(null);
        assertThat(tareaBD.getRecurrencia()).isEqualTo(RecurrenciaTareaEnum.SEMANAL);
    }
}
