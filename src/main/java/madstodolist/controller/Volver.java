package madstodolist.controller;

// Volver a la pantalla de origen después de un formulario o de una acción.
// Los enlaces a un formulario llevan volver=<URL de la página actual> (urlActual, ver
// UrlActualAdvice); el formulario la guarda en un campo oculto y su Cancelar apunta a
// ella; el POST redirige a ella. Las acciones de una lista mandan volver directamente.
// Solo se acepta una ruta de la propia aplicación: así nadie puede usar volver para
// mandar a otra web (redirección abierta). Si no vale, se usa el destino por defecto.
public final class Volver {

    private Volver() {}

    public static String seguro(String volver, String porDefecto) {
        return esRutaLocal(volver) ? volver : porDefecto;
    }

    public static String redirige(String volver, String porDefecto) {
        return "redirect:" + seguro(volver, porDefecto);
    }

    // "/algo" sí; "//otra.web", "/\otra.web", "https://…", "algo" o con saltos de línea, no
    static boolean esRutaLocal(String url) {
        if (url == null || !url.startsWith("/") || url.startsWith("//") || url.contains("\\")) {
            return false;
        }
        return url.chars().noneMatch(Character::isISOControl);
    }
}
