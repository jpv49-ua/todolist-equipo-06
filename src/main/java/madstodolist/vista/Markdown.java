package madstodolist.vista;

import org.commonmark.node.Node;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.commonmark.renderer.text.TextContentRenderer;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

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
        return casillas(html.render(documento), false);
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

    // Subtareas, como en las issues de GitHub: cada elemento de lista que empieza por «[ ]» o «[x]»
    // es una casilla. Se cuentan en orden, saltando los bloques de código (```), y el detalle las
    // marca por su número (data-indice), que es el mismo en el texto y en el HTML.
    private static final Pattern CASILLA = Pattern.compile(
            "^((?:\\s*>)*\\s*(?:[-*+]|\\d+[.)])\\s+)\\[( |x|X)\\](?=\\s|$)");
    private static final Pattern VALLA = Pattern.compile("^\\s{0,3}(```|~~~)");
    // En el HTML, el texto del elemento de lista empieza por la casilla (con <p> si la lista es «suelta»)
    private static final Pattern CASILLA_HTML = Pattern.compile("<li>(<p>)?\\[( |x|X)\\](?=\\s|<)");

    // Cuántas casillas hay y cuántas están marcadas; null si la descripción no tiene ninguna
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
        if (markdown == null) {
            return null;
        }
        int[] cuenta = new int[2];
        recorreCasillas(markdown, (lineas, i, m) -> {
            cuenta[1]++;
            if (!m.group(2).equals(" ")) {
                cuenta[0]++;
            }
        });
        return cuenta[1] == 0 ? null : new Progreso(cuenta[0], cuenta[1]);
    }

    // El texto con la casilla número indice (desde 0) marcada o no; null si no hay tantas casillas
    public String marca(String markdown, int indice, boolean hecha) {
        if (markdown == null || indice < 0) {
            return null;
        }
        int[] vista = {0};
        boolean[] cambiada = {false};
        String[] lineas = recorreCasillas(markdown, (ls, i, m) -> {
            if (vista[0]++ == indice) {
                ls[i] = m.group(1) + (hecha ? "[x]" : "[ ]") + ls[i].substring(m.end());
                cambiada[0] = true;
            }
        });
        return cambiada[0] ? String.join("\n", lineas) : null;
    }

    private interface VisitaCasilla {
        void visita(String[] lineas, int i, Matcher m);
    }

    private static String[] recorreCasillas(String markdown, VisitaCasilla visita) {
        String[] lineas = markdown.split("\n", -1);
        boolean enCodigo = false;
        for (int i = 0; i < lineas.length; i++) {
            if (VALLA.matcher(lineas[i]).find()) {
                enCodigo = !enCodigo;
                continue;
            }
            Matcher m = CASILLA.matcher(lineas[i]);
            if (!enCodigo && m.find()) {
                visita.visita(lineas, i, m);
            }
        }
        return lineas;
    }

    // Como html(), pero con las casillas activas y numeradas, para marcarlas desde el detalle
    public String htmlEditable(String markdown) {
        if (markdown == null) {
            return "";
        }
        return casillas(html.render(parser.parse(markdown)), true);
    }

    // El texto que sigue a la casilla en su elemento de lista (ya escapado, sin etiquetas), para que
    // el lector de pantalla diga «Revisar las deducciones, casilla» y no solo «casilla»
    private static String textoDeLaCasilla(String html, int desde) {
        int hasta = html.length();
        for (String fin : new String[]{"</li>", "<ul", "<ol", "</p>"}) {
            int i = html.indexOf(fin, desde);
            if (i >= 0 && i < hasta) {
                hasta = i;
            }
        }
        String texto = html.substring(desde, hasta).replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
        return texto.isEmpty() ? "Subtarea" : texto.replace("\"", "&quot;");
    }

    private static String casillas(String html, boolean editable) {
        Matcher m = CASILLA_HTML.matcher(html);
        StringBuilder sb = new StringBuilder();
        int indice = 0;
        while (m.find()) {
            String casilla = "<input type=\"checkbox\" class=\"form-check-input casilla-subtarea\""
                    + (editable ? " data-indice=\"" + indice + "\"" : "")
                    + (m.group(2).equals(" ") ? "" : " checked")
                    + (editable ? "" : " disabled")
                    + " aria-label=\"" + textoDeLaCasilla(html, m.end()) + "\">";
            m.appendReplacement(sb, Matcher.quoteReplacement(
                    "<li class=\"subtarea\">" + (m.group(1) != null ? m.group(1) : "") + casilla));
            indice++;
        }
        m.appendTail(sb);
        return sb.toString();
    }
}
