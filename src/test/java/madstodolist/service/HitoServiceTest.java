package madstodolist.service;

import madstodolist.dto.HitoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Hitos del equipo (como los milestones de GitHub): agrupan tareas del equipo con una fecha límite
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class HitoServiceTest {

    @Autowired
    HitoService hitoService;

    @Autowired
    TareaService tareaService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    UsuarioService usuarioService;

    private Long addUsuario(String email) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void crearYEditarUnHito() {
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        LocalDate limite = LocalDate.now().plusDays(14);

        HitoData hito = hitoService.nuevoHito(equipo, "  Versión 1.0 ", "Lo mínimo para publicar", limite);

        assertThat(hito.getId()).isNotNull();
        assertThat(hito.getNombre()).isEqualTo("Versión 1.0");
        assertThat(hito.getDescripcion()).isEqualTo("Lo mínimo para publicar");
        assertThat(hito.getFechaLimite()).isEqualTo(limite);
        assertThat(hito.isCerrado()).isFalse();
        assertThat(hito.getEquipoId()).isEqualTo(equipo);

        HitoData editado = hitoService.modificaHito(hito.getId(), "Versión 1.1", "", null);
        assertThat(editado.getNombre()).isEqualTo("Versión 1.1");
        assertThat(editado.getDescripcion()).isNull();
        assertThat(editado.getFechaLimite()).isNull();

        assertThatThrownBy(() -> hitoService.nuevoHito(equipo, " ", null, null))
                .isInstanceOf(HitoServiceException.class);
    }

    @Test
    public void losHitosDelEquipoSalenConSuProgresoYSiVanConRetraso() {
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long otro = equipoService.crearEquipo("Otro").getId();
        HitoData v1 = hitoService.nuevoHito(equipo, "Versión 1.0", null, LocalDate.now().minusDays(1));
        HitoData v2 = hitoService.nuevoHito(equipo, "Versión 2.0", null, LocalDate.now().plusDays(30));
        hitoService.nuevoHito(otro, "De otro equipo", null, null);
        Long t1 = tareaService.nuevaTareaEquipo(equipo, null, "Uno").getId();
        Long t2 = tareaService.nuevaTareaEquipo(equipo, null, "Dos").getId();
        Long t3 = tareaService.nuevaTareaEquipo(equipo, null, "Tres").getId();
        tareaService.asignaHito(t1, v1.getId());
        tareaService.asignaHito(t2, v1.getId());
        tareaService.asignaHito(t3, v1.getId());
        tareaService.cambiaEstadoTarea(t1, EstadoTareaEnum.DONE);
        // Las descartadas no cuentan en el progreso
        tareaService.cambiaEstadoTarea(t3, EstadoTareaEnum.DESCARTADA);

        List<HitoData> hitos = hitoService.hitosEquipo(equipo);

        // Primero los que tienen fecha límite más cercana
        assertThat(hitos).extracting(HitoData::getNombre).containsExactly("Versión 1.0", "Versión 2.0");
        HitoData primero = hitos.get(0);
        assertThat(primero.getNumTareas()).isEqualTo(2);
        assertThat(primero.getNumHechas()).isEqualTo(1);
        assertThat(primero.getPorcentaje()).isEqualTo(50);
        assertThat(primero.isRetrasado()).isTrue();
        assertThat(hitos.get(1).isRetrasado()).isFalse();
        assertThat(hitos.get(1).getPorcentaje()).isZero();

        // Cerrado ya no va con retraso, y no sale entre los abiertos
        hitoService.cambiaCerrado(v1.getId(), true);
        assertThat(hitoService.findById(v1.getId()).isRetrasado()).isFalse();
        assertThat(hitoService.hitosAbiertosEquipo(equipo)).extracting(HitoData::getId).containsExactly(v2.getId());
    }

    @Test
    public void unaTareaSoloPuedeEstarEnUnHitoDeSuEquipo() {
        Long usuario = addUsuario("ana@ua");
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long otro = equipoService.crearEquipo("Otro").getId();
        Long hito = hitoService.nuevoHito(equipo, "Versión 1.0", null, null).getId();
        Long hitoOtro = hitoService.nuevoHito(otro, "De otro equipo", null, null).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, null, "Uno").getId();
        Long personal = tareaService.nuevaTareaUsuario(usuario, "Personal").getId();

        TareaData conHito = tareaService.asignaHito(tarea, hito);
        assertThat(conHito.getHitoId()).isEqualTo(hito);
        assertThat(conHito.getHitoNombre()).isEqualTo("Versión 1.0");

        assertThatThrownBy(() -> tareaService.asignaHito(tarea, hitoOtro)).isInstanceOf(TareaServiceException.class);
        assertThatThrownBy(() -> tareaService.asignaHito(personal, hito)).isInstanceOf(TareaServiceException.class);
        assertThat(tareaService.findById(tarea).getHitoId()).isEqualTo(hito);

        assertThat(tareaService.asignaHito(tarea, null).getHitoId()).isNull();
    }

    @Test
    public void borrarUnHitoDejaSusTareasSinHitoYBorrarElEquipoBorraSusHitos() {
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long hito = hitoService.nuevoHito(equipo, "Versión 1.0", null, null).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, null, "Uno").getId();
        tareaService.asignaHito(tarea, hito);

        hitoService.borraHito(hito);

        assertThat(hitoService.hitosEquipo(equipo)).isEmpty();
        assertThat(tareaService.findById(tarea).getHitoId()).isNull();

        Long otroHito = hitoService.nuevoHito(equipo, "Versión 2.0", null, null).getId();
        tareaService.asignaHito(tarea, otroHito);
        equipoService.eliminarEquipo(equipo);
        assertThatThrownBy(() -> hitoService.findById(otroHito)).isInstanceOf(HitoServiceException.class);
    }

    @Test
    public void deshacerElBorradoDeUnaTareaConservaSuHito() {
        Long equipo = equipoService.crearEquipo("Proyecto").getId();
        Long hito = hitoService.nuevoHito(equipo, "Versión 1.0", null, null).getId();
        Long tarea = tareaService.nuevaTareaEquipo(equipo, null, "Uno").getId();
        tareaService.asignaHito(tarea, hito);

        TareaData recuperada = tareaService.restauraTarea(tareaService.borraTarea(tarea));

        assertThat(recuperada.getHitoId()).isEqualTo(hito);
    }
}
