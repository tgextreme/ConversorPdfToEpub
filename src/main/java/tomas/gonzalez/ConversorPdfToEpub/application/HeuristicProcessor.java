package tomas.gonzalez.ConversorPdfToEpub.application;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeuristicOptions;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Aplica transformaciones heurísticas al texto crudo extraído de un PDF,
 * equivalente al módulo "Heuristic Processing" de Calibre.
 *
 * <p>Opera sobre la lista de páginas ({@code List<String>}) antes del análisis
 * estructural. Cada página es un bloque de texto con líneas separadas por {@code \n}.</p>
 *
 * <p>Las opciones marcadas como <em>(EPUB)</em> en {@link HeuristicOptions} —
 * {@code renumberH1H2Sequences}, {@code italicizeCommonWords} y
 * {@code replaceEntityIndents} — no tienen efecto en este paso; se aplican
 * durante la generación del EPUB en {@code XhtmlChapterGenerator}.</p>
 */
public class HeuristicProcessor {

    // Fin de oración: no se debe unir la línea siguiente si termina con estos caracteres
    private static final Pattern SENTENCE_END =
            Pattern.compile("[.!?…\u201C\u201D\u2018\u2019\u00BB\"']\\s*$");

    // La línea siguiente empieza con minúscula → casi seguro que es continuación
    private static final Pattern STARTS_LOWER = Pattern.compile("^\\p{Ll}");

    // Guión tipográfico de partición al final de línea: "pala-"  (guión seguido de fin)
    private static final Pattern LINE_END_HYPHEN = Pattern.compile("(\\p{L}+)-\\s*$");

    // Patrones de cabecera de capítulo (igual que en DocumentStructureAnalyzer)
    private static final Pattern CHAPTER_HEADING = Pattern.compile(
            "^\\s*(cap[ií]tulo|chapter|tema|unidad|parte|secci[oó]n|" +
            "introducci[oó]n|conclusi[oó]n|ap[eé]ndice|bibliograf[ií]a|" +
            "prefacio|pr[oó]logo|ep[ií]logo|[aá]ndice|glosario)\\b.*",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    // Cabecera numerada: "1.", "2.3", "I.", etc.
    private static final Pattern NUMBERED_HEADING = Pattern.compile(
            "^\\s*(\\d+(\\.\\d+)*\\.?|[IVXivxLCDM]+\\.)\\s+[\\p{L}].{2,60}$");

    // Línea corta toda en mayúsculas (posible título)
    private static final Pattern ALL_CAPS_SHORT = Pattern.compile(
            "^[\\p{Lu}\\p{N}][\\p{Lu}\\p{N}\\s\\p{P}]{3,55}$");

    // Marcadores de cambio de escena: líneas con solo *, -, ~, #, •, ·
    private static final Pattern SCENE_BREAK = Pattern.compile(
            "^\\s*([*\\-~#\u2022\u00B7]{1,10})(\\s+[*\\-~#\u2022\u00B7]{1,10})*\\s*$");

    // ── API pública ──────────────────────────────────────────────────────────

    /**
     * Aplica todas las transformaciones de texto habilitadas en {@code opts}
     * y devuelve una nueva lista de páginas procesadas.
     */
    public List<String> process(List<String> pages, HeuristicOptions opts, Consumer<String> log) {
        if (!opts.isHeuristicEnabled() || pages == null || pages.isEmpty()) {
            return pages;
        }

        List<String> result = new ArrayList<>(pages.size());
        for (String page : pages) {
            result.add(applyToPage(page, opts));
        }

        log(log, "  Procesado heurístico: " + pages.size() + " página(s) transformada(s).");
        return result;
    }

    // ── Pipeline de transformaciones por página ──────────────────────────────

    private String applyToPage(String pageText, HeuristicOptions opts) {
        if (pageText == null) return "";
        List<String> lines = new ArrayList<>(Arrays.asList(pageText.split("\n", -1)));

        if (opts.isRemoveFalseMargins())       lines = removeFalseMargins(lines);
        if (opts.isRemoveUnnecessaryHyphens()) lines = removeUnnecessaryHyphens(lines);
        if (opts.isJoinLines())                lines = joinLines(lines, opts.getJoinLineFactor());
        if (opts.isDeleteBlankLinesBetween())  lines = deleteBlankLinesBetween(lines);
        if (opts.isEnsureSceneBreaks())        lines = normalizeSceneBreaks(lines, opts.getSceneBreakReplacement());
        if (opts.isDetectUnformattedHeadings())lines = markHeadings(lines);

        return String.join("\n", lines);
    }

    // ── Transformaciones (visibilidad de paquete para tests) ─────────────────

    /**
     * Elimina márgenes falsos: 2 o más espacios/tabuladores al inicio de línea
     * que son artefactos del layout del PDF.
     */
    List<String> removeFalseMargins(List<String> lines) {
        List<String> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            // Tabs (incluso uno solo) y 2+ espacios al inicio son márgenes falsos del PDF
            out.add(line.replaceAll("^(\\t+|[ ]{2,})", "").stripTrailing());
        }
        return out;
    }

    /**
     * Detecta palabras partidas con guión tipográfico al final de línea
     * y las une con el inicio de la línea siguiente.
     * <p>Ejemplo: {@code "pala-"} + {@code "bra continúa"} → {@code "palabra"} + {@code "continúa"}.</p>
     */
    List<String> removeUnnecessaryHyphens(List<String> lines) {
        // Trabajamos sobre una copia mutable del array para poder modificar líneas futuras
        List<String> work = new ArrayList<>(lines);
        List<String> out  = new ArrayList<>(lines.size());
        int i = 0;
        while (i < work.size()) {
            String line = work.get(i);
            if (i + 1 < work.size()) {
                Matcher m = LINE_END_HYPHEN.matcher(line);
                String next = work.get(i + 1);
                if (m.find() && !next.isBlank() && STARTS_LOWER.matcher(next.stripLeading()).find()) {
                    String prefix   = line.substring(0, m.start(1));   // texto antes del fragmento
                    String wordPart = m.group(1);                       // fragmento sin guión
                    String[] nextWords = next.stripLeading().split("\\s+", 2);
                    String joined    = prefix + wordPart + (nextWords.length > 0 ? nextWords[0] : "");
                    String remainder = nextWords.length > 1 ? nextWords[1] : "";
                    out.add(joined);
                    work.set(i + 1, remainder);
                    i++;
                    continue;
                }
            }
            out.add(line);
            i++;
        }
        return out;
    }

    /**
     * Une líneas consecutivas que forman parte del mismo párrafo.
     * <p>Criterio de unión: la línea actual no termina con fin de oración
     * ({@code .!?…}) Y la siguiente empieza con minúscula O la línea actual
     * tiene longitud ≥ {@code factor * promedio} (línea casi completa).</p>
     *
     * @param factor  proporción mínima de longitud relativa para considerar
     *                una línea "casi completa" (0.40 = 40% del promedio)
     */
    List<String> joinLines(List<String> lines, double factor) {
        if (lines.isEmpty()) return lines;

        double avg = lines.stream()
                .filter(l -> !l.isBlank())
                .mapToInt(String::length)
                .average()
                .orElse(60.0);

        List<String> out = new ArrayList<>();
        int i = 0;
        while (i < lines.size()) {
            String line = lines.get(i);
            while (shouldJoin(line, i + 1 < lines.size() ? lines.get(i + 1) : null, avg, factor)) {
                String next = lines.get(i + 1);
                line = line.stripTrailing() + " " + next.stripLeading();
                i++;
                if (i + 1 >= lines.size()) break;
            }
            out.add(line);
            i++;
        }
        return out;
    }

    private boolean shouldJoin(String line, String next, double avg, double factor) {
        if (next == null || next.isBlank() || line.isBlank()) return false;
        if (SENTENCE_END.matcher(line.stripTrailing()).find())  return false;
        // No unir líneas de cambio de escena con lo que sigue ni con lo que precede
        if (SCENE_BREAK.matcher(line.stripTrailing()).matches()) return false;
        String nextTrimmed = next.stripLeading();
        if (isHeadingLike(nextTrimmed)) return false;
        if (SCENE_BREAK.matcher(nextTrimmed).matches()) return false;
        boolean nextStartsLower = STARTS_LOWER.matcher(nextTrimmed).find();
        boolean lineNearFull    = line.stripTrailing().length() >= avg * (1.0 - factor);
        return nextStartsLower || lineNearFull;
    }

    /**
     * Colapsa secuencias de dos o más líneas en blanco consecutivas a una sola.
     */
    List<String> deleteBlankLinesBetween(List<String> lines) {
        List<String> out = new ArrayList<>(lines.size());
        boolean prevBlank = false;
        for (String line : lines) {
            boolean isBlank = line.isBlank();
            if (isBlank && prevBlank) continue;
            out.add(line);
            prevBlank = isBlank;
        }
        return out;
    }

    /**
     * Normaliza líneas de cambio de escena (solo {@code *}, {@code ---}, etc.)
     * a un marcador uniforme.
     */
    List<String> normalizeSceneBreaks(List<String> lines, String replacement) {
        String marker = (replacement == null || replacement.isBlank()) ? "* * *" : replacement;
        List<String> out = new ArrayList<>(lines.size());
        for (String line : lines) {
            out.add(SCENE_BREAK.matcher(line).matches() ? marker : line);
        }
        return out;
    }

    /**
     * Añade una línea en blanco antes y después de líneas que tienen apariencia
     * de cabecera de capítulo o subcabecera sin formato, para que el analizador
     * estructural las identifique con mayor fiabilidad.
     */
    List<String> markHeadings(List<String> lines) {
        List<String> out = new ArrayList<>(lines.size() + 4);
        for (int i = 0; i < lines.size(); i++) {
            String line    = lines.get(i);
            String trimmed = line.trim();
            if (!trimmed.isBlank() && isHeadingLike(trimmed)) {
                if (!out.isEmpty() && !out.get(out.size() - 1).isBlank()) {
                    out.add("");
                }
                out.add(line);
                if (i + 1 < lines.size() && !lines.get(i + 1).isBlank()) {
                    out.add("");
                }
            } else {
                out.add(line);
            }
        }
        return out;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private boolean isHeadingLike(String line) {
        if (line.isBlank()) return false;
        if (CHAPTER_HEADING.matcher(line).matches())  return true;
        if (NUMBERED_HEADING.matcher(line).matches()) return true;
        String t = line.trim();
        return ALL_CAPS_SHORT.matcher(t).matches() && t.length() < 60;
    }

    private void log(Consumer<String> log, String msg) {
        if (log != null) log.accept(msg);
    }
}
