package madstodolist.service;

import java.text.Normalizer;
import java.util.Locale;

// Utilidades de texto para los buscadores (tareas y equipos)
public final class Textos {

    private Textos() {
    }

    // Pasa el texto a minúsculas y le quita las tildes y demás marcas diacríticas
    // (NFD separa "ó" en "o" + tilde, y \p{M} quita la tilde), para comparar "Camión" con "camion".
    // Un texto null (una tarea sin descripción) se trata como vacío.
    public static String normaliza(String texto) {
        if (texto == null) {
            return "";
        }
        return Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }
}
