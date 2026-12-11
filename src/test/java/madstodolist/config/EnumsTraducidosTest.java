package madstodolist.config;

import madstodolist.model.ColorCategoriaEnum;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.model.RecurrenciaTareaEnum;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

// Cada valor de los enums que se ven en las páginas tiene su texto (enum.<Enum>.<VALOR>) en los dos
// idiomas; en español, el mismo que su getDescripcion(), que no cambia
public class EnumsTraducidosTest {

    private static Properties cargar(String fichero) throws IOException {
        Properties mensajes = new Properties();
        try (InputStream in = EnumsTraducidosTest.class.getResourceAsStream("/" + fichero)) {
            mensajes.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return mensajes;
    }

    @Test
    public void todosLosValoresTienenTextoEnLosDosIdiomas() throws IOException {
        // GIVEN
        // Los mensajes en español e inglés
        Properties es = cargar("messages.properties");
        Properties en = cargar("messages_en.properties");

        for (Class<? extends Enum<?>> tipo : List.of(EstadoTareaEnum.class, PrioridadTareaEnum.class,
                RecurrenciaTareaEnum.class, ColorCategoriaEnum.class)) {
            for (Enum<?> valor : tipo.getEnumConstants()) {
                String clave = "enum." + tipo.getSimpleName() + "." + valor.name();

                // WHEN, THEN
                // la clave está en los dos ficheros
                assertThat(es.getProperty(clave)).as(clave + " en español").isNotBlank();
                assertThat(en.getProperty(clave)).as(clave + " en inglés").isNotBlank();
            }
        }
    }

    @Test
    public void enEspanyolCoincidenConSuDescripcion() throws IOException {
        // GIVEN
        // Los mensajes en español
        Properties es = cargar("messages.properties");

        // WHEN, THEN
        // el texto de cada valor es su descripción
        for (EstadoTareaEnum v : EstadoTareaEnum.values())
            assertThat(es.getProperty("enum.EstadoTareaEnum." + v.name())).isEqualTo(v.getDescripcion());
        for (PrioridadTareaEnum v : PrioridadTareaEnum.values())
            assertThat(es.getProperty("enum.PrioridadTareaEnum." + v.name())).isEqualTo(v.getDescripcion());
        for (RecurrenciaTareaEnum v : RecurrenciaTareaEnum.values())
            assertThat(es.getProperty("enum.RecurrenciaTareaEnum." + v.name())).isEqualTo(v.getDescripcion());
        for (ColorCategoriaEnum v : ColorCategoriaEnum.values())
            assertThat(es.getProperty("enum.ColorCategoriaEnum." + v.name())).isEqualTo(v.getDescripcion());
    }
}
