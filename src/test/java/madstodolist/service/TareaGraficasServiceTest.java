package madstodolist.service;

import madstodolist.dto.Antiguedad;
import madstodolist.dto.CargaPrioridad;
import madstodolist.dto.CategoriaPendientes;
import madstodolist.dto.GraficasTareas;
import madstodolist.dto.SemanaEvolucion;
import madstodolist.dto.SemanaVencimientos;
import madstodolist.dto.UsuarioData;
import madstodolist.dto.Vencimientos;
import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Gráficas de las estadísticas: carga por prioridad, vencimientos, categorías, antigüedad y
// evolución semanal, personales y de equipo. Con un reloj fijo: hoy es el miércoles 16/12/2026
// (la semana actual va del lunes 14/12 al domingo 20/12).
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class TareaGraficasServiceTest {

    static final ZoneId ZONA = ZoneId.of("Europe/Madrid");
    static final LocalDate HOY = LocalDate.of(2026, 12, 16);

    @TestConfiguration
    static class RelojFijo {
        @Bean
        @Primary
        Clock relojFijo() {
            return Clock.fixed(HOY.atTime(10, 0).atZone(ZONA).toInstant(), ZONA);
        }
    }

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    CategoriaService categoriaService;

    @Autowired
    JdbcTemplate jdbc;

    private Long addUsuario(String email, String nombre) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre(nombre);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    // Equipo con Marta, Ana y Luis
    class Escenario {
        Long marta = addUsuario("marta@ua", "Marta López");
        Long ana = addUsuario("ana@ua", "Ana García");
        Long luis = addUsuario("luis@ua", "Luis Pérez");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();

        Escenario() {
            equipoService.añadirUsuarioAEquipo(equipo, marta);
            equipoService.añadirUsuarioAEquipo(equipo, ana);
            equipoService.añadirUsuarioAEquipo(equipo, luis);
        }

        Long tarea(Set<Long> responsables, EstadoTareaEnum estado) {
            Long id = tareaService.nuevaTareaEquipo(equipo, responsables, "Tarea", null).getId();
            tareaService.cambiaEstadoTarea(id, estado);
            return id;
        }
    }

    private Long personal(Long usuario, EstadoTareaEnum estado) {
        Long id = tareaService.nuevaTareaUsuario(usuario, "Tarea").getId();
        tareaService.cambiaEstadoTarea(id, estado);
        return id;
    }

    private Long conPrioridad(Long id, PrioridadTareaEnum prioridad) {
        tareaService.asignaPrioridad(id, prioridad);
        return id;
    }

    private Long conFin(Long id, LocalDate fin) {
        tareaService.asignaFechas(id, null, fin);
        return id;
    }

    private Long creadaEl(Long id, LocalDateTime cuando) {
        jdbc.update("UPDATE tareas SET creada_en = ? WHERE id = ?", cuando, id);
        return id;
    }

    private Long completadaEl(Long id, LocalDateTime cuando) {
        jdbc.update("UPDATE tareas SET completada_en = ? WHERE id = ?", cuando, id);
        return id;
    }

    // Todas las tareas creadas hoy, para que la antigüedad y la evolución no dependan del día real
    private void todasCreadasHoy() {
        jdbc.update("UPDATE tareas SET creada_en = ?", HOY.atTime(9, 0));
    }

    //
    // Carga por miembro y prioridad
    //

    @Test
    public void laCargaDivideLasPendientesDeCadaMiembroPorPrioridad() {
        // GIVEN Ana con pendientes de cada prioridad (y una hecha, que no cuenta), una compartida
        // con Luis y una sin asignar
        Escenario e = new Escenario();
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), PrioridadTareaEnum.ALTA);
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.IN_PROGRESS), PrioridadTareaEnum.MEDIA);
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), PrioridadTareaEnum.BAJA);
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), null);
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.DONE), PrioridadTareaEnum.ALTA);
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.DESCARTADA), PrioridadTareaEnum.ALTA);
        conPrioridad(e.tarea(Set.of(e.ana, e.luis), EstadoTareaEnum.TODO), PrioridadTareaEnum.ALTA);
        conPrioridad(e.tarea(Set.of(), EstadoTareaEnum.TODO), PrioridadTareaEnum.MEDIA);

        // WHEN se piden las gráficas del equipo con Luis como usuario logeado
        List<CargaPrioridad> carga = tareaService.graficasEquipo(e.equipo, e.luis).getCarga();

        // THEN hay una fila por miembro (Luis primero, después por nombre) y al final «Sin asignar»
        assertThat(carga).extracting(c -> c.getUsuario() == null ? null : c.getUsuario().getId())
                .containsExactly(e.luis, e.ana, e.marta, null);
        assertThat(carga.get(0).isTu()).isTrue();
        assertThat(carga.get(3).isSinAsignar()).isTrue();

        // Y la compartida cuenta en Ana y en Luis
        CargaPrioridad ana = carga.get(1);
        assertThat(ana.getAlta()).isEqualTo(2);
        assertThat(ana.getMedia()).isEqualTo(1);
        assertThat(ana.getBaja()).isEqualTo(1);
        assertThat(ana.getSinPrioridad()).isEqualTo(1);
        assertThat(ana.getTotal()).isEqualTo(5);
        assertThat(carga.get(0).getAlta()).isEqualTo(1);
        assertThat(carga.get(0).getTotal()).isEqualTo(1);
        assertThat(carga.get(2).isVacia()).isTrue();
        assertThat(carga.get(3).getMedia()).isEqualTo(1);
    }

    @Test
    public void elAnchoDeLaCargaEsRelativoAlMiembroConMasPendientes() {
        // GIVEN Ana con 4 pendientes (2 altas y 2 bajas) y Luis con 1 media
        Escenario e = new Escenario();
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), PrioridadTareaEnum.ALTA);
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), PrioridadTareaEnum.ALTA);
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), PrioridadTareaEnum.BAJA);
        conPrioridad(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), PrioridadTareaEnum.BAJA);
        conPrioridad(e.tarea(Set.of(e.luis), EstadoTareaEnum.TODO), PrioridadTareaEnum.MEDIA);

        // WHEN se piden las gráficas del equipo
        List<CargaPrioridad> carga = tareaService.graficasEquipo(e.equipo, e.ana).getCarga();

        // THEN Ana ocupa todo el ancho (la mitad alta y la mitad baja) y Luis la cuarta parte
        assertThat(carga.get(0).getMaximo()).isEqualTo(4);
        assertThat(carga.get(0).getAnchoAlta()).isEqualTo(50.0);
        assertThat(carga.get(0).getAnchoBaja()).isEqualTo(50.0);
        assertThat(carga.get(0).getAnchoMedia()).isEqualTo(0.0);
        assertThat(carga.get(1).getAnchoMedia()).isEqualTo(25.0);
    }

    @Test
    public void lasGraficasPersonalesNoTienenCarga() {
        // GIVEN un usuario con una tarea
        Long ana = addUsuario("ana@ua", "Ana García");
        personal(ana, EstadoTareaEnum.TODO);

        // WHEN / THEN sus gráficas no tienen carga por miembro
        assertThat(tareaService.graficasUsuario(ana).getCarga()).isNull();
    }

    //
    // Vencimientos
    //

    @Test
    public void vencimientosCuentaLasVencidasLasOchoSemanasYLasSinFecha() {
        // GIVEN tareas pendientes con fin en los bordes de las semanas, sin fin y cerradas
        Escenario e = new Escenario();
        conFin(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), LocalDate.of(2026, 12, 1));         // vencida
        conFin(e.tarea(Set.of(e.ana), EstadoTareaEnum.IN_PROGRESS), LocalDate.of(2026, 12, 15));  // ayer: vencida
        conFin(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), HOY);                               // semana 0
        conFin(e.tarea(Set.of(), EstadoTareaEnum.TODO), LocalDate.of(2026, 12, 20));              // domingo: semana 0
        conFin(e.tarea(Set.of(), EstadoTareaEnum.TODO), LocalDate.of(2026, 12, 21));              // lunes: semana 1
        conFin(e.tarea(Set.of(), EstadoTareaEnum.TODO), LocalDate.of(2027, 2, 7));                // domingo: semana 7
        conFin(e.tarea(Set.of(), EstadoTareaEnum.TODO), LocalDate.of(2027, 2, 8));                // más adelante
        e.tarea(Set.of(e.luis), EstadoTareaEnum.TODO);                                            // sin fecha
        e.tarea(Set.of(e.luis), EstadoTareaEnum.IN_PROGRESS);                                     // sin fecha
        conFin(e.tarea(Set.of(e.luis), EstadoTareaEnum.DONE), LocalDate.of(2026, 12, 1));         // cerrada
        conFin(e.tarea(Set.of(e.luis), EstadoTareaEnum.DESCARTADA), HOY);                         // cerrada
        e.tarea(Set.of(e.luis), EstadoTareaEnum.DONE);                                            // cerrada sin fecha

        // WHEN se piden las gráficas del equipo
        Vencimientos vencimientos = tareaService.graficasEquipo(e.equipo, e.ana).getVencimientos();

        // THEN hay 2 vencidas, 8 semanas desde la actual y 2 pendientes sin fecha
        assertThat(vencimientos.getVencidas()).isEqualTo(2);
        assertThat(vencimientos.getSinFecha()).isEqualTo(2);
        assertThat(vencimientos.getMasAdelante()).isEqualTo(1);
        List<SemanaVencimientos> semanas = vencimientos.getSemanas();
        assertThat(semanas).hasSize(8);
        assertThat(semanas).extracting(SemanaVencimientos::getLunes).first().isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(semanas).extracting(SemanaVencimientos::getTareas).containsExactly(2, 1, 0, 0, 0, 0, 0, 1);
        assertThat(semanas).extracting(SemanaVencimientos::getEtiqueta)
                .containsExactly("14/12", "21/12", "28/12", "04/01", "11/01", "18/01", "25/01", "01/02");
        assertThat(vencimientos.getMaximo()).isEqualTo(2);
        assertThat(semanas.get(1).getAncho()).isEqualTo(50.0);
        assertThat(vencimientos.isVacia()).isFalse();
    }

    @Test
    public void vencimientosSinPendientesEstaVacio() {
        // GIVEN un equipo con solo una tarea hecha
        Escenario e = new Escenario();
        conFin(e.tarea(Set.of(e.ana), EstadoTareaEnum.DONE), HOY);

        // WHEN / THEN los vencimientos están vacíos
        Vencimientos vencimientos = tareaService.graficasEquipo(e.equipo, e.ana).getVencimientos();
        assertThat(vencimientos.isVacia()).isTrue();
        assertThat(vencimientos.getSemanas()).hasSize(8);
    }

    @Test
    public void vencimientosPersonalesSoloCuentanLasTareasPersonales() {
        // GIVEN Ana con una tarea personal vencida y otra de equipo vencida
        Escenario e = new Escenario();
        conFin(personal(e.ana, EstadoTareaEnum.TODO), LocalDate.of(2026, 12, 10));
        personal(e.ana, EstadoTareaEnum.TODO);
        conFin(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), LocalDate.of(2026, 12, 10));

        // WHEN se piden sus gráficas
        Vencimientos vencimientos = tareaService.graficasUsuario(e.ana).getVencimientos();

        // THEN solo cuenta la personal
        assertThat(vencimientos.getVencidas()).isEqualTo(1);
        assertThat(vencimientos.getSinFecha()).isEqualTo(1);
    }

    //
    // Pendientes por categoría
    //

    @Test
    public void lasPendientesPorCategoriaCuentanCadaCategoriaDeLaTareaYSinCategoria() {
        // GIVEN categorías del equipo: Backend con 2 pendientes, Frontend con 1, una pendiente
        // en las dos, Docs solo con una hecha y una pendiente sin categoría
        Escenario e = new Escenario();
        Long backend = categoriaService.nuevaCategoriaEquipo(e.equipo, "Backend", ColorCategoriaEnum.AZUL).getId();
        Long frontend = categoriaService.nuevaCategoriaEquipo(e.equipo, "Frontend", ColorCategoriaEnum.ROJO).getId();
        Long docs = categoriaService.nuevaCategoriaEquipo(e.equipo, "Docs", ColorCategoriaEnum.VERDE).getId();
        tareaService.asignaCategorias(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), List.of(backend));
        tareaService.asignaCategorias(e.tarea(Set.of(e.ana), EstadoTareaEnum.IN_PROGRESS), List.of(backend));
        tareaService.asignaCategorias(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), List.of(frontend));
        tareaService.asignaCategorias(e.tarea(Set.of(), EstadoTareaEnum.TODO), List.of(backend, frontend));
        tareaService.asignaCategorias(e.tarea(Set.of(), EstadoTareaEnum.DONE), List.of(docs));
        tareaService.asignaCategorias(e.tarea(Set.of(), EstadoTareaEnum.DESCARTADA), List.of(frontend));
        e.tarea(Set.of(), EstadoTareaEnum.TODO);

        // WHEN se piden las gráficas del equipo
        List<CategoriaPendientes> categorias = tareaService.graficasEquipo(e.equipo, e.ana).getCategorias();

        // THEN salen de más a menos pendientes, con su color, sin Docs y con «Sin categoría» al final
        assertThat(categorias).extracting(CategoriaPendientes::getNombre)
                .containsExactly("Backend", "Frontend", null);
        assertThat(categorias).extracting(CategoriaPendientes::getPendientes).containsExactly(3, 2, 1);
        assertThat(categorias).extracting(CategoriaPendientes::getColor)
                .containsExactly(ColorCategoriaEnum.AZUL, ColorCategoriaEnum.ROJO, null);
        assertThat(categorias.get(2).isSinCategoria()).isTrue();
        assertThat(categorias.get(0).getHex()).isEqualTo(ColorCategoriaEnum.AZUL.getHex());
        assertThat(categorias.get(1).getAncho()).isEqualTo(66.67);
    }

    @Test
    public void lasCategoriasConElMismoNumeroVanPorNombreYSinCategoriaSoloSiHay() {
        // GIVEN dos categorías personales con una pendiente cada una, y ninguna tarea sin categoría
        Long ana = addUsuario("ana@ua", "Ana García");
        Long zeta = categoriaService.nuevaCategoriaUsuario(ana, "zeta", ColorCategoriaEnum.MORADO).getId();
        Long alfa = categoriaService.nuevaCategoriaUsuario(ana, "Alfa", ColorCategoriaEnum.GRIS).getId();
        tareaService.asignaCategorias(personal(ana, EstadoTareaEnum.TODO), List.of(zeta));
        tareaService.asignaCategorias(personal(ana, EstadoTareaEnum.TODO), List.of(alfa));

        // WHEN se piden sus gráficas
        List<CategoriaPendientes> categorias = tareaService.graficasUsuario(ana).getCategorias();

        // THEN salen por nombre, sin distinguir mayúsculas, y no hay «Sin categoría»
        assertThat(categorias).extracting(CategoriaPendientes::getNombre).containsExactly("Alfa", "zeta");
    }

    @Test
    public void sinPendientesNoHayCategorias() {
        // GIVEN un usuario con solo una tarea hecha
        Long ana = addUsuario("ana@ua", "Ana García");
        personal(ana, EstadoTareaEnum.DONE);

        // WHEN / THEN no hay categorías que mostrar
        assertThat(tareaService.graficasUsuario(ana).getCategorias()).isEmpty();
    }

    //
    // Antigüedad de las pendientes
    //

    @Test
    public void laAntiguedadReparteLasPendientesSegunCuandoSeCrearonConLosBordesDe7Y30Dias() {
        // GIVEN pendientes creadas hoy, hace 6, 7, 30 y 31 días, y una hecha hace 40 días
        Escenario e = new Escenario();
        creadaEl(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), HOY.atTime(8, 0));
        // Hace 6 días por calendario, aunque sean casi 7 días por horas
        creadaEl(e.tarea(Set.of(e.ana), EstadoTareaEnum.TODO), HOY.minusDays(6).atTime(0, 1));
        // Hace 7 días por calendario, aunque por horas no lleguen a 7
        creadaEl(e.tarea(Set.of(e.ana), EstadoTareaEnum.IN_PROGRESS), HOY.minusDays(7).atTime(23, 59));
        creadaEl(e.tarea(Set.of(), EstadoTareaEnum.TODO), HOY.minusDays(30).atTime(12, 0));
        creadaEl(e.tarea(Set.of(), EstadoTareaEnum.TODO), HOY.minusDays(31).atTime(12, 0));
        creadaEl(e.tarea(Set.of(), EstadoTareaEnum.DONE), HOY.minusDays(40).atTime(12, 0));

        // WHEN se piden las gráficas del equipo
        Antiguedad antiguedad = tareaService.graficasEquipo(e.equipo, e.ana).getAntiguedad();

        // THEN 2 tienen menos de 1 semana, 2 de 1 a 4 semanas y 1 más de 1 mes
        assertThat(antiguedad.getMenosDeUnaSemana()).isEqualTo(2);
        assertThat(antiguedad.getDeUnaACuatroSemanas()).isEqualTo(2);
        assertThat(antiguedad.getMasDeUnMes()).isEqualTo(1);
        assertThat(antiguedad.getTotal()).isEqualTo(5);
        assertThat(antiguedad.getMaximo()).isEqualTo(2);
        assertThat(antiguedad.getAncho(1)).isEqualTo(50.0);
        assertThat(antiguedad.isVacia()).isFalse();
    }

    @Test
    public void laAntiguedadPersonalSinPendientesEstaVacia() {
        // GIVEN un usuario con solo una tarea descartada
        Long ana = addUsuario("ana@ua", "Ana García");
        personal(ana, EstadoTareaEnum.DESCARTADA);

        // WHEN / THEN su antigüedad está vacía
        assertThat(tareaService.graficasUsuario(ana).getAntiguedad().isVacia()).isTrue();
    }

    //
    // Evolución semanal
    //

    @Test
    public void laEvolucionCuentaLasCreadasYLasHechasDeLasUltimasOchoSemanas() {
        // GIVEN tareas creadas y completadas en los bordes de las 8 semanas (del 26/10 al 20/12)
        Escenario e = new Escenario();
        Long a = e.tarea(Set.of(e.ana), EstadoTareaEnum.DONE);
        Long b = e.tarea(Set.of(e.ana), EstadoTareaEnum.DONE);
        Long c = e.tarea(Set.of(), EstadoTareaEnum.TODO);
        Long d = e.tarea(Set.of(), EstadoTareaEnum.DESCARTADA);
        Long f = e.tarea(Set.of(), EstadoTareaEnum.DONE);
        creadaEl(a, LocalDateTime.of(2026, 10, 25, 23, 59));   // antes de las 8 semanas
        completadaEl(a, LocalDateTime.of(2026, 10, 26, 0, 0)); // semana 0
        creadaEl(b, LocalDateTime.of(2026, 10, 26, 0, 0));     // semana 0
        completadaEl(b, LocalDateTime.of(2026, 12, 13, 23, 59)); // domingo: semana 6
        creadaEl(c, LocalDateTime.of(2026, 12, 14, 0, 0));     // lunes: semana 7
        creadaEl(d, HOY.atTime(9, 0));                         // hoy: semana 7 (las descartadas también se crearon)
        creadaEl(f, LocalDateTime.of(2026, 12, 1, 12, 0));     // semana 5
        completadaEl(f, HOY.atTime(9, 30));                    // hoy: semana 7

        // WHEN se piden las gráficas del equipo
        List<SemanaEvolucion> semanas = tareaService.graficasEquipo(e.equipo, e.ana).getEvolucion().getSemanas();

        // THEN hay 8 semanas, de la del 26/10 a la actual
        assertThat(semanas).extracting(SemanaEvolucion::getEtiqueta)
                .containsExactly("26/10", "02/11", "09/11", "16/11", "23/11", "30/11", "07/12", "14/12");
        assertThat(semanas).extracting(SemanaEvolucion::getCreadas).containsExactly(1, 0, 0, 0, 0, 1, 0, 2);
        assertThat(semanas).extracting(SemanaEvolucion::getHechas).containsExactly(1, 0, 0, 0, 0, 0, 1, 1);
    }

    @Test
    public void laEvolucionPersonalSoloCuentaLasTareasPersonalesYSinNadaEstaVacia() {
        // GIVEN Ana con una tarea personal creada y hecha esta semana, y una de equipo
        Escenario e = new Escenario();
        Long suya = personal(e.ana, EstadoTareaEnum.DONE);
        e.tarea(Set.of(e.ana), EstadoTareaEnum.DONE);
        todasCreadasHoy();
        completadaEl(suya, HOY.atTime(9, 30));

        // WHEN se piden sus gráficas
        List<SemanaEvolucion> semanas = tareaService.graficasUsuario(e.ana).getEvolucion().getSemanas();

        // THEN solo cuenta la personal, en la semana actual
        assertThat(semanas.get(7).getCreadas()).isEqualTo(1);
        assertThat(semanas.get(7).getHechas()).isEqualTo(1);
        assertThat(tareaService.graficasUsuario(e.ana).getEvolucion().isVacia()).isFalse();
        // Y Marta, sin tareas, no tiene evolución
        assertThat(tareaService.graficasUsuario(e.marta).getEvolucion().isVacia()).isTrue();
    }

    //
    // Usuario o equipo inexistente
    //

    @Test
    public void lasGraficasDeUnUsuarioOEquipoQueNoExisteLanzanExcepcionConCodigo() {
        // GIVEN / WHEN / THEN un usuario o un equipo que no existen dan error con su código
        assertThatThrownBy(() -> tareaService.graficasUsuario(999L))
                .isInstanceOf(TareaServiceException.class)
                .extracting(ex -> ((TareaServiceException) ex).getCodigo())
                .isEqualTo("tarea.error.usuarioNoExisteEstadisticas");
        assertThatThrownBy(() -> tareaService.graficasEquipo(999L, null))
                .isInstanceOf(TareaServiceException.class)
                .extracting(ex -> ((TareaServiceException) ex).getCodigo())
                .isEqualTo("tarea.error.equipoNoExisteEstadisticas");
    }
}
