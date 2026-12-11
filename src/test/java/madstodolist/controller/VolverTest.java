package madstodolist.controller;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

// Volver a la pantalla de origen: solo se aceptan rutas de la propia aplicación,
// para que nadie pueda usar el parámetro volver para mandar a otra web
public class VolverTest {

    private static final String POR_DEFECTO = "/equipos/1";

    @Test
    public void aceptaUnaRutaLocalConSusFiltros() {
        assertThat(Volver.seguro("/equipos/1/estados?hito=2&destacadas=true", POR_DEFECTO))
                .isEqualTo("/equipos/1/estados?hito=2&destacadas=true");
        assertThat(Volver.redirige("/usuarios/3/calendario?mes=2026-12", POR_DEFECTO))
                .isEqualTo("redirect:/usuarios/3/calendario?mes=2026-12");
    }

    @Test
    public void sinVolverOConUnaDireccionDeFueraUsaLaDePorDefecto() {
        for (String volver : new String[]{null, "", "  ", "https://malo.com", "http://malo.com/equipos",
                "//malo.com", "/\\malo.com", "equipos/1", "javascript:alert(1)", "/equipos\r\nSet-Cookie: x=1"}) {
            assertThat(Volver.seguro(volver, POR_DEFECTO)).as(String.valueOf(volver)).isEqualTo(POR_DEFECTO);
            assertThat(Volver.redirige(volver, POR_DEFECTO)).isEqualTo("redirect:" + POR_DEFECTO);
        }
    }

    @Test
    public void laUrlActualNoArrastraElVolverDeLaPropiaPagina() {
        assertThat(UrlActualAdvice.sinVolver(null)).isEmpty();
        assertThat(UrlActualAdvice.sinVolver("hito=2&destacadas=true")).isEqualTo("hito=2&destacadas=true");
        assertThat(UrlActualAdvice.sinVolver("volver=%2Fequipos%2F1")).isEmpty();
        assertThat(UrlActualAdvice.sinVolver("hito=2&volver=%2Fequipos%2F1&buscar=api")).isEqualTo("hito=2&buscar=api");
    }
}
