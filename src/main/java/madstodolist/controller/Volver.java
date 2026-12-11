package madstodolist.controller;

// Volver a la pantalla de origen (pendiente)
public final class Volver {

    private Volver() {}

    public static String seguro(String volver, String porDefecto) {
        return porDefecto;
    }

    public static String redirige(String volver, String porDefecto) {
        return "redirect:" + seguro(volver, porDefecto);
    }
}
