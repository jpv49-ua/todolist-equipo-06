package madstodolist.dto;

import madstodolist.config.Mensajes;

import java.util.Locale;

// Textos comunes de las columnas del tablero y del reparto
final class Columnas {

    private Columnas() {
    }

    // «En progreso: 3 tareas», «Luis Martínez: 1 tarea», para la etiqueta accesible de una columna
    static String resumen(Locale idioma, String nombre, int numTareas) {
        return numTareas == 1
                ? Mensajes.enIdioma(idioma, "columna.resumen.una", nombre)
                : Mensajes.enIdioma(idioma, "columna.resumen.varias", nombre, String.valueOf(numTareas));
    }
}
