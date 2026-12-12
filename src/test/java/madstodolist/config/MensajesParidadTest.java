package madstodolist.config;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

// Los dos ficheros de mensajes tienen que ir a la par: un texto que solo está en un idioma
// saldría en el otro con su clave o en el idioma equivocado
public class MensajesParidadTest {

    private static Properties cargar(String fichero) throws IOException {
        Properties mensajes = new Properties();
        try (InputStream in = MensajesParidadTest.class.getResourceAsStream("/" + fichero)) {
            assertThat(in).as("No existe " + fichero).isNotNull();
            mensajes.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        return mensajes;
    }

    private static Set<String> claves(Properties mensajes) {
        return mensajes.stringPropertyNames().stream().collect(Collectors.toCollection(TreeSet::new));
    }

    @Test
    public void espanyolEInglesTienenLasMismasClaves() throws IOException {
        // GIVEN
        // Los mensajes en español (por defecto) y en inglés
        Properties es = cargar("messages.properties");
        Properties en = cargar("messages_en.properties");

        // WHEN
        Set<String> soloEnEspanyol = new TreeSet<>(claves(es));
        soloEnEspanyol.removeAll(claves(en));
        Set<String> soloEnIngles = new TreeSet<>(claves(en));
        soloEnIngles.removeAll(claves(es));

        // THEN
        // no hay ninguna clave que esté en un solo idioma
        assertThat(soloEnEspanyol).as("Claves que faltan en messages_en.properties").isEmpty();
        assertThat(soloEnIngles).as("Claves que faltan en messages.properties").isEmpty();
    }

    @Test
    public void ningunMensajeEstaVacio() throws IOException {
        // GIVEN
        // Los mensajes en los dos idiomas
        for (String fichero : new String[]{"messages.properties", "messages_en.properties"}) {
            Properties mensajes = cargar(fichero);

            // WHEN
            Set<String> vacias = claves(mensajes).stream()
                    .filter(clave -> mensajes.getProperty(clave).isBlank())
                    .collect(Collectors.toCollection(TreeSet::new));

            // THEN
            // ninguno tiene un valor vacío
            assertThat(vacias).as("Claves vacías en " + fichero).isEmpty();
        }
    }
}
