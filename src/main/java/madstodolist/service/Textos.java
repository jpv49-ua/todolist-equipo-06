package madstodolist.service;

import java.text.Normalizer;
import java.util.Locale;

// Utilidades de texto: los límites de longitud y la normalización para los buscadores (tareas y equipos)
public final class Textos {

    // Lo que cabe en las columnas de títulos y nombres (varchar 255) y el máximo que se acepta para una
    // descripción (columna text): los formularios lo limitan con maxlength y los servicios lo comprueban
    public static final int MAX_NOMBRE = 255;
    public static final int MAX_DESCRIPCION = 10000;

    private Textos() {
    }

    // true si el texto, sin los espacios de los extremos, tiene más de max caracteres
    public static boolean excede(String texto, int max) {
        return texto != null && texto.trim().length() > max;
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
