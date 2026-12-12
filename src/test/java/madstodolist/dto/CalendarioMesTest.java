package madstodolist.dto;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// Tests de la cuadrícula de un mes del calendario (semanas de lunes a domingo)
public class CalendarioMesTest {

    private static final YearMonth DICIEMBRE = YearMonth.of(2026, 12);

    @Test
    public void losDiasVisiblesVanDelLunesDeLaPrimeraSemanaAlDomingoDeLaUltima() {
        // El 1 de diciembre de 2026 es martes y el 31, jueves
        assertThat(CalendarioMes.primerDiaVisible(DICIEMBRE)).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(CalendarioMes.ultimoDiaVisible(DICIEMBRE)).isEqualTo(LocalDate.of(2027, 1, 3));
    }

    @Test
    public void elMesSeDivideEnSemanasDeSieteDiasSeguidos() {
        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of());

        // Del lunes 30 de noviembre al domingo 3 de enero hay 5 semanas
        assertThat(calendario.getSemanas()).hasSize(5);
        assertThat(calendario.getSemanas()).allSatisfy(semana -> assertThat(semana).hasSize(7));
        assertThat(calendario.getSemanas().get(0).get(0).getFecha()).isEqualTo(LocalDate.of(2026, 11, 30));
        assertThat(calendario.getSemanas().get(0).get(6).getFecha()).isEqualTo(LocalDate.of(2026, 12, 6));
        assertThat(calendario.getSemanas().get(4).get(6).getFecha()).isEqualTo(LocalDate.of(2027, 1, 3));
    }

    @Test
    public void cadaDiaSabeSiEsDelMesYSiEsHoy() {
        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of());

        DiaCalendario lunes30Noviembre = calendario.getSemanas().get(0).get(0);
        DiaCalendario martes1Diciembre = calendario.getSemanas().get(0).get(1);
        DiaCalendario lunes7Diciembre = calendario.getSemanas().get(1).get(0);
        assertThat(lunes30Noviembre.isDelMes()).isFalse();
        assertThat(martes1Diciembre.isDelMes()).isTrue();
        assertThat(martes1Diciembre.isHoy()).isFalse();
        assertThat(lunes7Diciembre.isHoy()).isTrue();
    }

    @Test
    public void cadaDiaTieneLasTareasQueLoOcupan() {
        // GIVEN una tarea del 3 al 5 de diciembre y otra con solo fecha de fin el 10
        TareaData delTresAlCinco = tarea("Preparar el viaje", LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5));
        TareaData soloFin = tarea("Pagar el seguro", null, LocalDate.of(2026, 12, 10));

        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7),
                List.of(delTresAlCinco, soloFin));

        // THEN cada una sale en los días que ocupa y en ninguno más
        assertThat(dia(calendario, 2).getTareas()).isEmpty();
        assertThat(dia(calendario, 3).getTareas()).containsExactly(delTresAlCinco);
        assertThat(dia(calendario, 5).getTareas()).containsExactly(delTresAlCinco);
        assertThat(dia(calendario, 6).getTareas()).isEmpty();
        assertThat(dia(calendario, 9).getTareas()).isEmpty();
        assertThat(dia(calendario, 10).getTareas()).containsExactly(soloFin);
    }

    @Test
    public void elCalendarioSabeCualesSonElMesAnteriorYElSiguiente() {
        CalendarioMes diciembre = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of());

        assertThat(diciembre.getMes()).isEqualTo(DICIEMBRE);
        assertThat(diciembre.getMesAnterior()).isEqualTo(YearMonth.of(2026, 11));
        assertThat(diciembre.getMesSiguiente()).isEqualTo(YearMonth.of(2027, 1));
    }

    @Test
    public void elTituloEsElNombreDelMesEnEspañolYElAño() {
        assertThat(new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of()).getTitulo())
                .isEqualTo("Diciembre de 2026");
        assertThat(new CalendarioMes(YearMonth.of(2027, 3), LocalDate.of(2026, 12, 7), List.of()).getTitulo())
                .isEqualTo("Marzo de 2027");
    }

    //
    // Barras: cada tarea se dibuja como una barra por semana, del día que empieza al que acaba
    //

    @Test
    public void unaTareaDeUnSoloDiaEsUnaBarraDeUnDiaEnSuColumna() {
        // GIVEN una tarea solo el jueves 3 de diciembre (primera semana: del lunes 30 al domingo 6)
        TareaData jueves = tarea("Pagar el seguro", LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 3));

        // WHEN
        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of(jueves));

        // THEN en la primera semana hay una barra en la cuarta columna (jueves) que ocupa un día
        List<BarraCalendario> barras = calendario.getSemanasBarras().get(0).getBarras();
        assertThat(barras).hasSize(1);
        assertThat(barras.get(0).getTarea()).isEqualTo(jueves);
        assertThat(barras.get(0).getColumna()).isEqualTo(4);
        assertThat(barras.get(0).getDias()).isEqualTo(1);
    }

    @Test
    public void unaTareaDeVariosDiasEsUnaSolaBarraQueLosOcupa() {
        // GIVEN una tarea del martes 22 al viernes 25 de diciembre (cuarta semana: del lunes 21 al domingo 27)
        TareaData estudiar = tarea("Estudiar", LocalDate.of(2026, 12, 22), LocalDate.of(2026, 12, 25));

        // WHEN
        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of(estudiar));

        // THEN es una sola barra que empieza el martes y ocupa cuatro días
        List<BarraCalendario> barras = calendario.getSemanasBarras().get(3).getBarras();
        assertThat(barras).hasSize(1);
        assertThat(barras.get(0).getColumna()).isEqualTo(2);
        assertThat(barras.get(0).getDias()).isEqualTo(4);
    }

    @Test
    public void unaTareaQuePasaDeUnaSemanaAOtraSeParteEnDosBarras() {
        // GIVEN una tarea del viernes 18 al martes 22 de diciembre
        TareaData mudanza = tarea("Preparar la mudanza", LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 22));

        // WHEN
        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of(mudanza));

        // THEN en su semana va del viernes al domingo y sigue en la siguiente
        BarraCalendario primera = calendario.getSemanasBarras().get(2).getBarras().get(0);
        assertThat(primera.getColumna()).isEqualTo(5);
        assertThat(primera.getDias()).isEqualTo(3);
        assertThat(primera.isContinuaAntes()).isFalse();
        assertThat(primera.isContinuaDespues()).isTrue();
        // y en la siguiente va del lunes al martes, viniendo de la anterior
        BarraCalendario segunda = calendario.getSemanasBarras().get(3).getBarras().get(0);
        assertThat(segunda.getColumna()).isEqualTo(1);
        assertThat(segunda.getDias()).isEqualTo(2);
        assertThat(segunda.isContinuaAntes()).isTrue();
        assertThat(segunda.isContinuaDespues()).isFalse();
    }

    @Test
    public void lasBarrasQueCoincidenVanEnCarrilesDistintosYLasDemasReutilizanElPrimero() {
        // GIVEN en la semana del 14 al 20 de diciembre: una tarea del lunes al miércoles, otra del
        // martes al jueves, que coincide con ella, y otra el viernes, que no coincide con ninguna
        TareaData lunesAMiercoles = tarea("Lavar coche", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 16));
        TareaData martesAJueves = tarea("Renovar DNI", LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 17));
        TareaData viernes = tarea("Pagar el seguro", LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 18));

        // WHEN
        BarrasSemana semana = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7),
                List.of(lunesAMiercoles, martesAJueves, viernes)).getSemanasBarras().get(2);

        // THEN las dos primeras van en filas distintas, la del viernes en la primera, y la semana tiene dos
        assertThat(semana.getBarras()).extracting(barra -> barra.getTarea().getTitulo() + " " + barra.getCarril())
                .containsExactlyInAnyOrder("Lavar coche 1", "Renovar DNI 2", "Pagar el seguro 1");
        assertThat(semana.getCarriles()).isEqualTo(2);
    }

    @Test
    public void lasBarrasQueEmpiezanAntesYLasMasLargasVanArriba() {
        // GIVEN en la semana del 14 al 20 de diciembre, en este orden: una tarea solo el martes,
        // otra solo el lunes y otra del lunes al viernes
        TareaData martes = tarea("Renovar DNI", LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 15));
        TareaData lunes = tarea("Lavar coche", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 14));
        TareaData lunesAViernes = tarea("Estudiar", LocalDate.of(2026, 12, 14), LocalDate.of(2026, 12, 18));

        // WHEN
        BarrasSemana semana = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7),
                List.of(martes, lunes, lunesAViernes)).getSemanasBarras().get(2);

        // THEN van primero las que empiezan antes y, entre las del lunes, la más larga:
        // la del lunes al viernes arriba del todo, y las otras dos debajo
        assertThat(semana.getBarras()).extracting(barra -> barra.getTarea().getTitulo() + " " + barra.getCarril())
                .containsExactly("Estudiar 1", "Lavar coche 2", "Renovar DNI 2");
    }

    @Test
    public void lasTareasQueVienenDeLaSemanaAnteriorConservanSuOrdenAunqueAcabenAntes() {
        // GIVEN una tarea del 5 al 11 de diciembre y otra del 6 al 20, que empezó un día después
        // pero acaba más tarde
        TareaData gimnasio = tarea("Ir al gimnasio", LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 11));
        TareaData mudanza = tarea("Preparar la mudanza", LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 20));

        // WHEN
        List<BarrasSemana> semanas = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7),
                List.of(mudanza, gimnasio)).getSemanasBarras();

        // THEN en la semana del 7 al 13, donde las dos vienen de la anterior, siguen en el mismo
        // orden que en esa: arriba la que empezó antes, aunque ahora ocupe menos días
        assertThat(semanas.get(0).getBarras()).extracting(barra -> barra.getTarea().getTitulo() + " " + barra.getCarril())
                .containsExactly("Ir al gimnasio 1", "Preparar la mudanza 2");
        assertThat(semanas.get(1).getBarras()).extracting(barra -> barra.getTarea().getTitulo() + " " + barra.getCarril())
                .containsExactly("Ir al gimnasio 1", "Preparar la mudanza 2");
    }

    @Test
    public void unaTareaQueSeSaleDelMesVisibleEmpiezaYAcabaEnElBordeDeLaCuadricula() {
        // GIVEN una tarea del 20 de noviembre al 10 de enero (diciembre se ve del 30 de noviembre al 3 de enero)
        TareaData larga = tarea("Hacer la declaración", LocalDate.of(2026, 11, 20), LocalDate.of(2027, 1, 10));

        // WHEN
        CalendarioMes calendario = new CalendarioMes(DICIEMBRE, LocalDate.of(2026, 12, 7), List.of(larga));

        // THEN ocupa todas las semanas enteras, viene de antes en la primera y sigue después en la última
        assertThat(calendario.getSemanasBarras()).allSatisfy(semana -> {
            assertThat(semana.getBarras()).hasSize(1);
            assertThat(semana.getBarras().get(0).getColumna()).isEqualTo(1);
            assertThat(semana.getBarras().get(0).getDias()).isEqualTo(7);
        });
        assertThat(calendario.getSemanasBarras().get(0).getBarras().get(0).isContinuaAntes()).isTrue();
        assertThat(calendario.getSemanasBarras().get(4).getBarras().get(0).isContinuaDespues()).isTrue();
    }

    private static TareaData tarea(String titulo, LocalDate inicio, LocalDate fin) {
        TareaData tarea = new TareaData();
        tarea.setTitulo(titulo);
        tarea.setFechaInicio(inicio);
        tarea.setFechaFin(fin);
        return tarea;
    }

    // Día de diciembre de 2026 en la cuadrícula
    private static DiaCalendario dia(CalendarioMes calendario, int diaDelMes) {
        return calendario.getSemanas().stream().flatMap(List::stream)
                .filter(dia -> dia.getFecha().equals(LocalDate.of(2026, 12, diaDelMes)))
                .findFirst().orElseThrow();
    }
}
