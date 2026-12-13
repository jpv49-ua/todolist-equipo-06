package madstodolist.dto;

import java.util.Locale;

// Datos para dibujar el avatar de un miembro: dos iniciales, un nombre corto y un color fijo.
// Dos miembros con las mismas iniciales (Lucía Martín y Luis Martínez) se distinguen por el color.
public final class AvatarMiembro {

    // Número de colores distintos (clases CSS avatar-color-0 ... avatar-color-9)
    public static final int NUM_COLORES = 10;

    private AvatarMiembro() {
    }

    // Primera letra del nombre y del último apellido. Con una sola palabra, sus dos primeras letras.
    // Sin nombre, las dos primeras letras del email.
    public static String iniciales(String nombre, String email) {
        String[] palabras = palabras(nombre);
        String texto;
        if (palabras.length >= 2) {
            texto = palabras[0].substring(0, 1) + palabras[palabras.length - 1].substring(0, 1);
        } else if (palabras.length == 1) {
            texto = primeras(palabras[0], 2);
        } else {
            // Solo la parte de antes de la @
            texto = primeras(nombreCorto(null, email), 2);
        }
        return texto.toUpperCase(Locale.ROOT);
    }

    // El nombre de pila o, si no hay nombre, lo que va antes de la @ del email
    public static String nombreCorto(String nombre, String email) {
        String[] palabras = palabras(nombre);
        if (palabras.length > 0) {
            return palabras[0];
        }
        if (email == null) {
            return "?";
        }
        int arroba = email.indexOf('@');
        return arroba > 0 ? email.substring(0, arroba) : email;
    }

    // Color fijo para cada usuario, que sale de su id: así es el mismo en todas las vistas
    public static int color(Long idUsuario) {
        if (idUsuario == null) {
            return 0;
        }
        return (int) Math.floorMod(idUsuario, (long) NUM_COLORES);
    }

    private static String[] palabras(String texto) {
        if (texto == null || texto.isBlank()) {
            return new String[0];
        }
        return texto.trim().split("\\s+");
    }

    private static String primeras(String texto, int n) {
        String limpio = texto.replaceAll("[^\\p{L}\\p{N}]", "");
        if (limpio.isEmpty()) {
            limpio = texto;
        }
        return limpio.substring(0, Math.min(n, limpio.length()));
    }
}
