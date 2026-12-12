package madstodolist.vista;

import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.renderer.text.TextContentRenderer;
import org.springframework.stereotype.Component;

// Convierte la descripción de las tareas, escrita en Markdown como el cuerpo de una
// issue de GitHub. Las plantillas lo usan como ${@markdown.html(...)}.
@Component("markdown")
public class Markdown {

    // Longitud máxima de la primera línea que se muestra en los listados
    static final int LONGITUD_RESUMEN = 80;

    private final Parser parser = Parser.builder().build();

    // escapeHtml: el HTML que venga en el texto se muestra como texto y no entra en la
    // página (la descripción la escribe cualquier usuario, o llega de GitHub).
    // sanitizeUrls: los enlaces solo pueden ser http, https, mailto o data:image.
    private final HtmlRenderer html = HtmlRenderer.builder()
            .escapeHtml(true)
            .sanitizeUrls(true)
            .build();

    private final TextContentRenderer texto = TextContentRenderer.builder().build();

    // HTML de un texto en Markdown, seguro para meterlo en la página con th:utext
    public String html(String markdown) {
        if (markdown == null) {
            return "";
        }
        Node documento = parser.parse(markdown);
        return html.render(documento);
    }

    // Primera línea con texto, sin las marcas de Markdown y como mucho de LONGITUD_RESUMEN
    // caracteres. Termina en «…» si el texto sigue (más líneas, o la línea se ha cortado).
    public String primeraLinea(String markdown) {
        if (markdown == null || markdown.isBlank()) {
            return "";
        }
        String[] lineas = markdown.strip().split("\\R", 2);
        boolean sigue = lineas.length > 1 && !lineas[1].isBlank();
        String linea = texto.render(parser.parse(lineas[0])).strip();
        if (linea.length() > LONGITUD_RESUMEN) {
            linea = linea.substring(0, LONGITUD_RESUMEN).strip();
            sigue = true;
        }
        return sigue ? linea + "…" : linea;
    }

    // Subtareas: las casillas «- [ ]» y «- [x]» de la descripción (pendiente)
    public static class Progreso {
        private final int hechas;
        private final int total;

        public Progreso(int hechas, int total) {
            this.hechas = hechas;
            this.total = total;
        }

        public int getHechas() { return hechas; }
        public int getTotal() { return total; }
        public boolean isCompleto() { return hechas == total; }
    }

    public Progreso progreso(String markdown) {
        return null;
    }

    public String marca(String markdown, int indice, boolean hecha) {
        return null;
    }

    public String htmlEditable(String markdown) {
        return html(markdown);
    }
}
