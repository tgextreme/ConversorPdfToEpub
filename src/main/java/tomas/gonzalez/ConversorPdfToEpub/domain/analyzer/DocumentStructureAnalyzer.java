package tomas.gonzalez.ConversorPdfToEpub.domain.analyzer;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.*;

import java.util.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Analiza las páginas de texto y las convierte en capítulos estructurados
 * con bloques de contenido tipificados. Usa heurísticas configurables.
 *
 * La limpieza de encabezados/pies se delega a {@link HeaderFooterAnalyzer}:
 * si el proyecto ya tiene patrones detectados, se usan los habilitados;
 * en caso contrario se aplica detección interna por frecuencia (fallback).
 */
public class DocumentStructureAnalyzer {

    private final HeaderFooterAnalyzer headerFooterAnalyzer = new HeaderFooterAnalyzer();

    // Palabras clave típicas de inicio de capítulo
    private static final Pattern CHAPTER_KEYWORD = Pattern.compile(
        "^\\s*(cap[ií]tulo|chapter|tema|unidad|parte|secci[oó]n|" +
        "introducci[oó]n|conclusi[oó]n|ap[eé]ndice|bibliograf[ií]a|" +
        "prefacio|pr[oó]logo|ep[ií]logo|[aá]ndice|glosario)\\b.*",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );

    // Línea corta con número al inicio: "1. Título", "2.3 Subtema"
    private static final Pattern NUMBERED_HEADING = Pattern.compile(
        "^\\s*\\d+(\\.\\d+)*\\.?\\s+[\\p{L}].{2,70}$"
    );

    // Línea corta en mayúsculas: potencial título
    private static final Pattern ALL_CAPS_SHORT = Pattern.compile(
        "^\\s*[\\p{Lu}][\\p{Lu}\\s\\u00C0-\\u00DC]{3,58}$"
    );

    /**
     * Detecta líneas con máltiples espacios consecutivos entre columnas,
     * indicador de contenido tabular extraído del PDF.
     */
    private static final Pattern MULTI_SPACE = Pattern.compile("\\S[ \\t]{3,}\\S");

    /**
     * Primer línea de nota al pie: dígito/superíndice + '.', ')' o espacio,
     * o símbolos de nota (*, †, ‡, §).
     */
    private static final Pattern FOOTNOTE_MARKER = Pattern.compile(
        "[\\d\\u00B9\\u00B2\\u00B3\\u2070-\\u2079]+[.)\\s].*|[*\u2020\u2021\u00a7][\\s.].*|\\[\\d+\\]\\s.*");

    /** Línea separadora (subrayado, guiones, signos de igual ≥5 caracteres). */
    private static final Pattern SEPARATOR_LINE = Pattern.compile("^[-_=\u2500\u2015\u2014]{5,}\\s*$");

    /**
     * Inicio de ítem de lista/enumeración. Ejemplos cubiertos:
     * {@code a)}, {@code A)}, {@code a.}, {@code 1)}, {@code 1.}, {@code 1.º},
     * {@code 1°}, {@code •}, {@code ·}, {@code –}, {@code —}.
     */
    private static final Pattern LIST_ITEM_START = Pattern.compile(
        "^[ \\t]*(?:"
        + "[a-záéíóúüñA-ZÁÉÍÓÚÜÑ][).:][ \\t]"  // a) a. a: A) A. A:
        + "|\\d+\\.?[º°][ \\t]?"              // 1º 1.º 2.° (ordinal español)
        + "|\\d+[).:][  \\t]"                  // 1) 1. 1:
        + "|[•·–—][ \\t]"                      // viñetas
        + ")",
        Pattern.UNICODE_CASE
    );

    // ── Índice / Tabla de contenido ──────────────────────────────────────────
    /** Título típico de página de índice (una sola línea). */
    private static final Pattern TOC_TITLE = Pattern.compile(
        "^\\s*([ií]ndice\\s*(general|de\\s+contenidos?)?|contenidos?|" +
        "tabla\\s+de\\s+contenidos?|table\\s+of\\s+contents?|contents?)\\s*$",
        Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE
    );
    /** Línea de entrada de índice con puntos guía: "Capítulo 1 ........ 25" */
    private static final Pattern TOC_ENTRY_DOTS = Pattern.compile(
        "^.{3,}\\.{2,}\\s*\\d+\\s*$"
    );
    /** Línea de entrada de índice sin puntos guía: "Capítulo 1    25" */
    private static final Pattern TOC_ENTRY_NUM = Pattern.compile(
        "^.{3,}\\s{2,}\\d+\\s*$"
    );

    public void analyze(BookProject project, Consumer<String> logConsumer) {
        List<String> rawPages = project.getRawPages();
        if (rawPages == null || rawPages.isEmpty()) {
            log(logConsumer, "No hay páginas para analizar.");
            return;
        }
        log(logConsumer, "Iniciando análisis de " + rawPages.size() + " páginas...");

        List<String> cleanPages = resolveCleanPages(project, logConsumer);
        List<Chapter> chapters = buildStructure(cleanPages, logConsumer);
        injectImageBlocks(chapters, project.getPageImages());

        project.setChapters(chapters);
        log(logConsumer, "Análisis completado: " + chapters.size() + " capítulos, "
                + project.getTotalBlocks() + " bloques en total.");
    }

    /**
     * Decide qué páginas limpias usar para el análisis:
     * <ul>
     *   <li>Si el proyecto tiene patrones de enc./pie → aplica los habilitados.</li>
     *   <li>Si no hay patrones → usa la detección interna por frecuencia (fallback).</li>
     * </ul>
     */
    private List<String> resolveCleanPages(BookProject project, Consumer<String> log) {
        List<HeaderFooterPattern> patterns = project.getHeaderFooterPatterns();

        List<String> pages;
        if (patterns != null && !patterns.isEmpty()) {
            long enabled = patterns.stream().filter(HeaderFooterPattern::isEnabled).count();
            if (enabled > 0) {
                log(log, "Aplicando " + enabled + " patrón(es) de encabezado/pie habilitado(s).");
                pages = headerFooterAnalyzer.applyClean(project.getRawPages(), patterns);
            } else {
                log(log, "Ningún patrón habilitado: se omite limpieza de enc./pie.");
                pages = project.getRawPages();
            }
        } else {
            // Fallback: detección interna por frecuencia
            pages = removeRepeatedHeadersFooters(project.getRawPages(), log);
        }

        // Eliminar números de página variables (distintos en cada hoja: "42", "XIV", "Pág. 42"…)
        List<String> noPageNums = headerFooterAnalyzer.removeVariablePageNumbers(pages);
        long removed = countRemovedLines(pages, noPageNums);
        if (removed > 0) log(log, "  Números de página eliminados: " + removed + " línea(s).");
        return noPageNums;
    }

    /** Cuenta las líneas eliminadas entre dos versiones de la misma lista de páginas. */
    private long countRemovedLines(List<String> before, List<String> after) {
        long b = before.stream().mapToLong(p -> p.split("\n", -1).length).sum();
        long a = after.stream().mapToLong(p -> p.split("\n", -1).length).sum();
        return b - a;
    }

    // -------------------------------------------------------------------------
    // Paso 1: eliminar cabeceras y pies repetidos
    // -------------------------------------------------------------------------
    private List<String> removeRepeatedHeadersFooters(List<String> pages, Consumer<String> log) {
        Map<String, Integer> freq = new HashMap<>();
        for (String page : pages) {
            String[] lines = page.split("\n");
            Set<String> candidates = new LinkedHashSet<>();
            // Primeras y últimas 2 líneas de cada página son candidatas
            if (lines.length > 0) candidates.add(lines[0].trim());
            if (lines.length > 1) candidates.add(lines[1].trim());
            if (lines.length > 2) candidates.add(lines[lines.length - 1].trim());
            if (lines.length > 3) candidates.add(lines[lines.length - 2].trim());
            for (String c : candidates) {
                if (!c.isBlank()) freq.merge(c, 1, Integer::sum);
            }
        }

        // Líneas que aparecen en ≥30% de páginas son ruido
        int threshold = Math.max(2, (int) (pages.size() * 0.30));
        Set<String> noise = new HashSet<>();
        for (Map.Entry<String, Integer> e : freq.entrySet()) {
            if (e.getValue() >= threshold) noise.add(e.getKey());
        }
        if (!noise.isEmpty()) {
            log(log, "Eliminando " + noise.size() + " línea(s) de cabecera/pie repetida(s).");
        }

        List<String> result = new ArrayList<>();
        for (String page : pages) {
            String[] lines = page.split("\n");
            StringBuilder sb = new StringBuilder();
            for (String line : lines) {
                if (!noise.contains(line.trim())) sb.append(line).append("\n");
            }
            result.add(sb.toString());
        }
        return result;
    }

    // -------------------------------------------------------------------------
    // Detección y filtrado de páginas de índice / tabla de contenido
    // -------------------------------------------------------------------------

    /**
     * Elimina de la lista aquellas páginas que sean índices o tablas de contenido.
     * Devuelve una nueva lista sin dichas páginas, registrando cuántas se eliminaron.
     */
    public List<String> filterTocPages(List<String> pages, Consumer<String> log) {
        List<String> filtered = new ArrayList<>();
        int removed = 0;
        for (String page : pages) {
            if (isTocPage(page)) {
                removed++;
            } else {
                filtered.add(page);
            }
        }
        if (removed > 0) {
            log(log, "  Eliminadas " + removed + " página(s) de índice/tabla de contenido.");
        } else {
            log(log, "  No se detectaron páginas de índice.");
        }
        return filtered;
    }

    /**
     * Heurística para reconocer una página de índice / tabla de contenido.
     * Criterios:
     * <ul>
     *   <li>≥40 % de líneas no vacías coinciden con el patrón de puntos guía (….N).</li>
     *   <li>O: primera línea coincide con título de índice Y ≥30 % de líneas son entradas (texto + nº).</li>
     * </ul>
     */
    boolean isTocPage(String pageText) {
        if (pageText == null || pageText.isBlank()) return false;
        List<String> nonBlank = Arrays.stream(pageText.split("\n"))
                .map(String::trim)
                .filter(l -> !l.isBlank())
                .collect(Collectors.toList());
        if (nonBlank.size() < 3) return false;

        long dotEntries = nonBlank.stream().filter(l -> TOC_ENTRY_DOTS.matcher(l).matches()).count();
        long numEntries = nonBlank.stream().filter(l -> TOC_ENTRY_NUM.matcher(l).matches()).count();
        int total = nonBlank.size();

        // Criterio 1: mayoría de líneas con puntos guía
        if (dotEntries >= 3 && dotEntries * 100 / total >= 40) return true;

        // Criterio 2: título de índice + entradas numéricas
        boolean hasTocTitle = TOC_TITLE.matcher(nonBlank.get(0)).matches();
        if (hasTocTitle && numEntries >= 3 && numEntries * 100 / total >= 30) return true;

        return false;
    }

    // -------------------------------------------------------------------------
    // Paso 2: construir capítulos y bloques
    // -------------------------------------------------------------------------
    private List<Chapter> buildStructure(List<String> pages, Consumer<String> log) {
        List<Chapter> chapters = new ArrayList<>();
        Chapter current = new Chapter("intro", "Introducción", 1);
        chapters.add(current);
        int chapterIndex = 1;
        int blockOrder = 0;

        for (int pi = 0; pi < pages.size(); pi++) {
            int pageNum = pi + 1;
            String pageText = pages.get(pi);

            // Asegurar salto de párrafo antes de cada ítem de lista/enumeración
            String[] rawParagraphs = insertListBreaks(pageText).split("\\n{2,}");

            for (String rawPara : rawParagraphs) {
                if (rawPara.isBlank()) continue;

                // ─ Tablas: preservar estructura multi-línea (no usar joinLines) ────
                if (isTableParagraph(rawPara)) {
                    current.addBlock(new ContentBlock(
                            ContentBlockType.TABLE, rawPara.trim(), pageNum, blockOrder++));
                    continue;
                }

                // Recomponer dentro del párrafo: unir líneas y arreglar guiones
                String para = joinLines(rawPara);
                if (para.isBlank()) continue;

                if (isChapterLevel(para)) {
                    String id = "chapter" + chapterIndex++;
                    current = new Chapter(id, para, pageNum);
                    chapters.add(current);
                    log(log, "  → Capítulo: \"" + shorten(para, 60) + "\" (pág. " + pageNum + ")");

                } else if (isSubHeading(para)) {
                    ContentBlockType type = classifyHeadingDepth(para);
                    current.addBlock(new ContentBlock(type, para, pageNum, blockOrder++));

                } else if (isFootnoteParagraph(rawPara)) {
                    current.addBlock(new ContentBlock(
                            ContentBlockType.FOOTNOTE, para, pageNum, blockOrder++));

                } else {
                    current.addBlock(new ContentBlock(
                            ContentBlockType.PARAGRAPH, para, pageNum, blockOrder++));
                }
            }
        }

        // Eliminar capítulos vacíos (excepto si es el único)
        chapters.removeIf(c -> c.getBlocks().isEmpty() && chapters.size() > 1);
        return chapters;
    }

    // -------------------------------------------------------------------------
    // Helpers de clasificación
    // -------------------------------------------------------------------------
    private boolean isChapterLevel(String text) {
        if (text.length() > 120) return false;
        if (CHAPTER_KEYWORD.matcher(text).matches()) return true;
        // Número de primer nivel: "1. Algo", "I. Algo"
        if (Pattern.matches("^\\s*(\\d+|[IVXivx]+)\\.\\s+[\\p{L}].{2,80}$", text)) return true;
        if (ALL_CAPS_SHORT.matcher(text).matches()) return true;
        return false;
    }

    private boolean isSubHeading(String text) {
        if (text.length() > 100) return false;
        return NUMBERED_HEADING.matcher(text).matches();
    }

    private ContentBlockType classifyHeadingDepth(String text) {
        if (CHAPTER_KEYWORD.matcher(text).matches()) return ContentBlockType.HEADING_1;
        if (Pattern.matches("^\\s*\\d+\\.\\s+.+$", text)) return ContentBlockType.HEADING_2;
        if (Pattern.matches("^\\s*\\d+\\.\\d+\\.?\\s+.+$", text)) return ContentBlockType.HEADING_3;
        return ContentBlockType.HEADING_2;
    }

    // -------------------------------------------------------------------------
    // Utilidades de texto
    // -------------------------------------------------------------------------

    /**
     * Inserta una línea en blanco extra antes de cualquier línea que empiece
     * por marcador de lista ({@code a)}, {@code 1.º}, viñeta…), de modo que
     * el posterior {@code split("\\n{2,}")} los trate como párrafos distintos.
     * También convierte líneas separadoras en saltos de párrafo.
     */
    private String insertListBreaks(String pageText) {
        String[] lines = pageText.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length; i++) {
            String t = lines[i].trim();
            // Línea separadora (―――, ___, ===) → sustituir con salto de párrafo
            if (SEPARATOR_LINE.matcher(t).matches()) {
                sb.append("\n\n");
                continue;
            }
            if (i > 0
                    && LIST_ITEM_START.matcher(lines[i]).find()
                    && !lines[i - 1].trim().isEmpty()) {
                sb.append("\n"); // línea en blanco adicional antes del ítem
            }
            sb.append(lines[i]).append("\n");
        }
        return sb.toString();
    }

    // ── Detección de tablas y notas al pie ───────────────────────────────────

    /**
     * Devuelve {@code true} si el párrafo sin procesar parece una tabla:
     * al menos 2 líneas no vacías y ≥60 % de ellas con múltiples espacios entre columnas.
     */
    private boolean isTableParagraph(String rawPara) {
        String[] lines = rawPara.split("\n");
        long nonBlank = Arrays.stream(lines).filter(l -> !l.trim().isBlank()).count();
        if (nonBlank < 2) return false;
        long tableLike = Arrays.stream(lines)
                .filter(l -> !l.trim().isBlank())
                .filter(l -> MULTI_SPACE.matcher(l).find())
                .count();
        return tableLike * 100 / nonBlank >= 60;
    }

    /**
     * Devuelve {@code true} si la primera línea del párrafo sin procesar comienza
     * con un marcador de nota al pie (dígito/superíndice + delimitador, *, †, [n]).
     * Requiere que el párrafo sea breve (≤8 líneas) para evitar falsos positivos.
     */
    private boolean isFootnoteParagraph(String rawPara) {
        String[] lines = rawPara.trim().split("\n");
        if (lines.length > 8) return false;
        String first = lines[0].trim();
        return FOOTNOTE_MARKER.matcher(first).matches();
    }

    /**
     * Inyecta bloques de tipo {@link ContentBlockType#IMAGE} en los capítulos
     * correspondientes a las páginas que contienen imágenes embebidas.
     *
     * <p>El texto del bloque es el nombre de fichero relativo
     * (p. ej. {@code "p5_i0.jpg"}), que usa {@code XhtmlChapterGenerator} para
     * construir la ruta {@code ../images/p5_i0.jpg} en el XHTML del capítulo.</p>
     */
    private void injectImageBlocks(List<Chapter> chapters,
                                   Map<Integer, List<byte[]>> pageImages) {
        if (pageImages == null || pageImages.isEmpty() || chapters.isEmpty()) return;

        for (Map.Entry<Integer, List<byte[]>> entry : pageImages.entrySet()) {
            int page = entry.getKey();

            // Capítulo que cubre esta página (el último con sourcePageStart ≤ page)
            Chapter target = chapters.get(0);
            for (Chapter c : chapters) {
                if (c.getSourcePageStart() <= page) target = c;
                else break;
            }

            // Punto de inserción: primer bloque de esta misma página
            int insertAt = target.getBlocks().size();
            for (int i = 0; i < target.getBlocks().size(); i++) {
                if (target.getBlocks().get(i).getSourcePage() >= page) {
                    insertAt = i;
                    break;
                }
            }

            List<byte[]> imgs = entry.getValue();
            for (int idx = imgs.size() - 1; idx >= 0; idx--) {
                String imgId = "p" + page + "_i" + idx + ".jpg";
                target.getBlocks().add(insertAt,
                        new ContentBlock(ContentBlockType.IMAGE, imgId, page, -1));
            }
        }
    }

    /** Une las líneas de un párrafo, recomponiendo palabras con guión de corte. */
    private String joinLines(String rawParagraph) {
        String[] lines = rawParagraph.split("\n");
        StringBuilder sb = new StringBuilder();
        for (String line : lines) {
            String t = line.trim();
            if (t.isBlank()) continue;
            if (t.endsWith("-") && t.length() > 1) {
                // guión de corte de palabra → unir sin espacio
                sb.append(t, 0, t.length() - 1);
            } else {
                sb.append(t).append(" ");
            }
        }
        // Normalizar espacios múltiples
        return sb.toString().trim().replaceAll("\\s{2,}", " ");
    }

    private String shorten(String text, int maxLen) {
        return text.length() <= maxLen ? text : text.substring(0, maxLen) + "…";
    }

    private void log(Consumer<String> log, String message) {
        if (log != null) log.accept(message);
    }
}
