package tomas.gonzalez.ConversorPdfToEpub.domain.analyzer;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.HeaderFooterPattern;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.PageSection;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.PatternPosition;

import java.util.*;
import java.util.regex.PatternSyntaxException;
import java.util.stream.Collectors;

/**
 * Detecta y elimina patrones de encabezado/pie de página del texto extraído de un PDF.
 *
 * <h3>Estrategia de detección</h3>
 * <ol>
 *   <li><b>Posicional (preferido)</b>: si el proyecto ya contiene {@code PageSection}s extraídas
 *       con {@code PDFTextStripperByArea}, se usa directamente el texto de las zonas físicas
 *       (primeros/últimos N cm de la página) — método
 *       {@link #detect(java.util.List) detect(List&lt;PageSection&gt;)}.</li>
 *   <li><b>Fallback por líneas</b>: si no hay secciones posicionales, se escanean las N
 *       primeras y N últimas líneas de cada página — método
 *       {@link #detect(java.util.List) detect(List&lt;String&gt;)}.</li>
 * </ol>
 *
 * <h3>Búsqueda manual</h3>
 * El método {@link #search} permite buscar texto libre o expresión regular en todas
 * las páginas y devuelve las ocurrencias para previsualización.
 */
public class HeaderFooterAnalyzer {

    /** Número de líneas a inspeccionar desde el inicio/fin de cada página. */
    private static final int SCAN_LINES = 3;
    /** Ventana inicial para calibrar portada y variaciones de maquetación. */
    private static final int CALIBRATION_PAGES = 5;

    // ── Detección posicional (primara opción) ──────────────────────────────────

    /**
     * Detecta patrones usando las zonas físicas extraídas por {@code PDFTextStripperByArea}.
     * El texto de {@code headerText} va directo al mapa top; {@code footerText} al mapa bottom.
     */
    public List<HeaderFooterPattern> detectFromSections(List<PageSection> sections) {
        if (sections == null || sections.isEmpty()) return Collections.emptyList();

        int total = sections.size();
        Set<Integer> excludedPages = detectCoverPagesFromSections(sections);
        Map<String, Set<Integer>> topOccurrences    = new LinkedHashMap<>();
        Map<String, Set<Integer>> bottomOccurrences = new LinkedHashMap<>();
        Map<String, Set<Integer>> topOddOccurrences = new LinkedHashMap<>();
        Map<String, Set<Integer>> topEvenOccurrences = new LinkedHashMap<>();
        Map<String, Set<Integer>> bottomOddOccurrences = new LinkedHashMap<>();
        Map<String, Set<Integer>> bottomEvenOccurrences = new LinkedHashMap<>();

        for (PageSection section : sections) {
            int pageNum = section.getPageNumber();
            if (excludedPages.contains(pageNum)) continue;

            for (String line : section.getHeaderText().split("\n")) {
                String t = line.trim();
                if (!t.isBlank()) {
                    topOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                    if (isOdd(pageNum)) topOddOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                    else topEvenOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                }
            }
            for (String line : section.getFooterText().split("\n")) {
                String t = line.trim();
                if (!t.isBlank()) {
                    bottomOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                    if (isOdd(pageNum)) bottomOddOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                    else bottomEvenOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                }
            }
        }

        int analyzedPages = total - excludedPages.size();
        int oddPages = (int) IntSummary.collectAnalyzedPageNumbers(1, total, excludedPages).stream().filter(this::isOdd).count();
        int evenPages = analyzedPages - oddPages;

        return buildPatterns(
                topOccurrences, bottomOccurrences,
                topOddOccurrences, topEvenOccurrences,
                bottomOddOccurrences, bottomEvenOccurrences,
                analyzedPages, oddPages, evenPages
        );
    }

    // ── Detección por líneas (fallback) ─────────────────────────────────────────

    /**
     * Analiza las páginas crudas escaneando las {@value #SCAN_LINES} primeras y últimas
     * líneas de cada página. Usar preferiblemente {@link #detect(List)} con
     * {@code PageSection}s cuando estén disponibles.
     */
    public List<HeaderFooterPattern> detect(List<String> rawPages) {
        if (rawPages == null || rawPages.isEmpty()) return Collections.emptyList();

        int total = rawPages.size();
        Set<Integer> excludedPages = detectCoverPagesFromRaw(rawPages);
        Map<String, Set<Integer>> topOccurrences    = new LinkedHashMap<>();
        Map<String, Set<Integer>> bottomOccurrences = new LinkedHashMap<>();
        Map<String, Set<Integer>> topOddOccurrences = new LinkedHashMap<>();
        Map<String, Set<Integer>> topEvenOccurrences = new LinkedHashMap<>();
        Map<String, Set<Integer>> bottomOddOccurrences = new LinkedHashMap<>();
        Map<String, Set<Integer>> bottomEvenOccurrences = new LinkedHashMap<>();

        for (int i = 0; i < total; i++) {
            int pageNum = i + 1;
            if (excludedPages.contains(pageNum)) continue;

            String[] lines = rawPages.get(i).split("\n");
            if (lines.length == 0) continue;

            // Líneas de la cabecera
            for (int l = 0; l < Math.min(SCAN_LINES, lines.length); l++) {
                String t = lines[l].trim();
                if (!t.isBlank()) {
                    topOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                    if (isOdd(pageNum)) topOddOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                    else topEvenOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                }
            }
            // Líneas del pie
            for (int l = Math.max(0, lines.length - SCAN_LINES); l < lines.length; l++) {
                String t = lines[l].trim();
                if (!t.isBlank()) {
                    bottomOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                    if (isOdd(pageNum)) bottomOddOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                    else bottomEvenOccurrences.computeIfAbsent(t, k -> new TreeSet<>()).add(pageNum);
                }
            }
        }

        int analyzedPages = total - excludedPages.size();
        int oddPages = (int) IntSummary.collectAnalyzedPageNumbers(1, total, excludedPages).stream().filter(this::isOdd).count();
        int evenPages = analyzedPages - oddPages;

        return buildPatterns(
                topOccurrences, bottomOccurrences,
                topOddOccurrences, topEvenOccurrences,
                bottomOddOccurrences, bottomEvenOccurrences,
                analyzedPages, oddPages, evenPages
        );
    }

    /**
     * Lógica común: a partir de los mapas de ocurrencias top/bottom calcula
     * el umbral, clasifica cada candidato y devuelve la lista ordenada.
     */
    private List<HeaderFooterPattern> buildPatterns(
            Map<String, Set<Integer>> topOccurrences,
            Map<String, Set<Integer>> bottomOccurrences,
            Map<String, Set<Integer>> topOddOccurrences,
            Map<String, Set<Integer>> topEvenOccurrences,
            Map<String, Set<Integer>> bottomOddOccurrences,
            Map<String, Set<Integer>> bottomEvenOccurrences,
            int total,
            int oddPages,
            int evenPages) {

        if (total <= 0) return Collections.emptyList();

        // Umbrales global y por paridad: más robusto para cabeceras alternas par/impar.
        int threshold = Math.max(2, (int) Math.ceil(total * 0.30));
        int oddThreshold = Math.max(2, (int) Math.ceil(oddPages * 0.45));
        int evenThreshold = Math.max(2, (int) Math.ceil(evenPages * 0.45));

        Set<String> allCandidates = new LinkedHashSet<>();
        allCandidates.addAll(topOccurrences.keySet());
        allCandidates.addAll(bottomOccurrences.keySet());

        List<HeaderFooterPattern> result = new ArrayList<>();

        for (String text : allCandidates) {
            Set<Integer> top = topOccurrences.getOrDefault(text, Collections.emptySet());
            Set<Integer> bot = bottomOccurrences.getOrDefault(text, Collections.emptySet());

                boolean isTopGlobal = top.size() >= threshold;
                boolean isBotGlobal = bot.size() >= threshold;

                int topOdd = topOddOccurrences.getOrDefault(text, Collections.emptySet()).size();
                int topEven = topEvenOccurrences.getOrDefault(text, Collections.emptySet()).size();
                int botOdd = bottomOddOccurrences.getOrDefault(text, Collections.emptySet()).size();
                int botEven = bottomEvenOccurrences.getOrDefault(text, Collections.emptySet()).size();

                boolean isTopParity = (oddPages >= 2 && topOdd >= oddThreshold)
                    || (evenPages >= 2 && topEven >= evenThreshold);
                boolean isBotParity = (oddPages >= 2 && botOdd >= oddThreshold)
                    || (evenPages >= 2 && botEven >= evenThreshold);

                boolean isTop = isTopGlobal || isTopParity;
                boolean isBot = isBotGlobal || isBotParity;
            if (!isTop && !isBot) continue;

            // Unión de páginas donde aparece (en cualquier posición)
            Set<Integer> allPages = new TreeSet<>(top);
            allPages.addAll(bot);

            PatternPosition pos;
            if (isTop && isBot) pos = PatternPosition.BOTH;
            else if (isTop)     pos = PatternPosition.HEADER;
            else                pos = PatternPosition.FOOTER;

            result.add(new HeaderFooterPattern(
                    text, false, pos,
                    allPages.size(), total,
                    new ArrayList<>(allPages)
            ));
        }

        // Ordenar por frecuencia descendente
        result.sort((a, b) -> Integer.compare(b.getFrequency(), a.getFrequency()));
        return result;
    }

    private Set<Integer> detectCoverPagesFromRaw(List<String> rawPages) {
        int window = Math.min(CALIBRATION_PAGES, rawPages.size());
        if (window < 3) return Collections.emptySet();

        List<Integer> counts = new ArrayList<>();
        for (int i = 0; i < window; i++) {
            counts.add(countNonBlankLines(rawPages.get(i)));
        }

        double avgFollowing = counts.subList(1, counts.size()).stream()
                .mapToInt(Integer::intValue)
                .average().orElse(0d);

        int first = counts.get(0);
        if (avgFollowing > 0 && first <= Math.max(2, (int) Math.floor(avgFollowing * 0.35))) {
            return Set.of(1);
        }
        return Collections.emptySet();
    }

    private Set<Integer> detectCoverPagesFromSections(List<PageSection> sections) {
        int window = Math.min(CALIBRATION_PAGES, sections.size());
        if (window < 3) return Collections.emptySet();

        List<PageSection> sorted = sections.stream()
                .sorted(Comparator.comparingInt(PageSection::getPageNumber))
                .limit(window)
                .collect(Collectors.toList());

        if (sorted.size() < 3) return Collections.emptySet();

        List<Integer> counts = sorted.stream()
                .map(s -> countNonBlankLines(s.getHeaderText()) + countNonBlankLines(s.getFooterText()))
                .collect(Collectors.toList());

        double avgFollowing = counts.subList(1, counts.size()).stream()
                .mapToInt(Integer::intValue)
                .average().orElse(0d);
        int first = counts.get(0);

        if (avgFollowing > 0 && first <= Math.max(1, (int) Math.floor(avgFollowing * 0.35))) {
            return Set.of(sorted.get(0).getPageNumber());
        }
        return Collections.emptySet();
    }

    private int countNonBlankLines(String text) {
        if (text == null || text.isBlank()) return 0;
        int count = 0;
        for (String line : text.split("\n")) {
            if (!line.trim().isBlank()) count++;
        }
        return count;
    }

    private boolean isOdd(int pageNum) {
        return (pageNum & 1) == 1;
    }

    private static class IntSummary {
        static List<Integer> collectAnalyzedPageNumbers(int start, int total, Set<Integer> excluded) {
            List<Integer> numbers = new ArrayList<>();
            for (int n = start; n <= total; n++) {
                if (!excluded.contains(n)) numbers.add(n);
            }
            return numbers;
        }
    }

    // ── Búsqueda manual ──────────────────────────────────────────────────────

    /**
     * Busca {@code query} (texto exacto o regex) en <em>todas</em> las líneas de
     * todas las páginas y devuelve las ocurrencias como cadenas "Pág. X → «línea»".
     *
     * @param rawPages páginas crudas del PDF
     * @param query    texto a buscar (puede ser regex)
     * @param useRegex si es verdadero se compila como expresión regular
     * @return lista de ocurrencias para mostrar en la previsualización
     */
    public List<String> search(List<String> rawPages, String query, boolean useRegex) {
        if (rawPages == null || query == null || query.isBlank()) return Collections.emptyList();

        java.util.regex.Pattern compiled = null;
        if (useRegex) {
            try {
                compiled = java.util.regex.Pattern.compile(query, java.util.regex.Pattern.CASE_INSENSITIVE);
            } catch (PatternSyntaxException e) {
                return List.of("⚠ Expresión regular inválida: " + e.getMessage());
            }
        }

        final java.util.regex.Pattern finalCompiled = compiled;
        List<String> occurrences = new ArrayList<>();

        for (int i = 0; i < rawPages.size(); i++) {
            String[] lines = rawPages.get(i).split("\n");
            for (String line : lines) {
                String trimmed = line.trim();
                if (trimmed.isBlank()) continue;

                boolean match = useRegex
                        ? finalCompiled.matcher(trimmed).find()
                        : trimmed.equalsIgnoreCase(query);

                if (match) {
                    occurrences.add("Pág. " + (i + 1) + " → «" + trimmed + "»");
                }
            }
        }
        return occurrences;
    }

    /**
     * Devuelve las ocurrencias de un {@link HeaderFooterPattern} para previsualización.
     */
    public List<String> findOccurrences(List<String> rawPages, HeaderFooterPattern pattern) {
        return search(rawPages, pattern.getText(), pattern.isRegex());
    }

    // ── Limpieza ─────────────────────────────────────────────────────────────

    /**
     * Patrón que identifica una línea que es <em>únicamente</em> un número de página.
     *
     * <p>Ejemplos cubiertos: {@code 42}, {@code XIV}, {@code — 42 —}, {@code Pág. 42},
     * {@code Página 42}, {@code pg. 42}, {@code p. 42}, {@code Page 42},
     * {@code 42 / 120}, {@code (42)}, {@code [42]}.
     */
    private static final java.util.regex.Pattern PAGE_NUMBER_LINE =
            java.util.regex.Pattern.compile(
                "^(?:" +
                "\\d+"                                             + "|" +  // 42
                "[IVXLCDM]{2,}"                                   + "|" +  // XIV
                "[ivxlcdm]{2,}"                                   + "|" +  // xiv
                "[-–—\\s]*\\d+[-–—\\s]*"                         + "|" +  // - 42 -, — 42 —
                "[Pp]([gG]|[aáAÁ][gG][ina]*)\\.?\\s*\\d+"       + "|" +  // pg/pag/página 42
                "[Pp]\\.\\s*\\d+"                                 + "|" +  // p. 42
                "[Pp]age\\.?\\s*\\d+"                             + "|" +  // Page 42
                "\\d+\\s*[/|]\\s*\\d+"                           + "|" +  // 42/120
                "[\\(\\[]\\s*\\d+\\s*[\\)\\]]"                           // (42) [42]
                + ")$"
            );

    /**
     * Patrón para detectar líneas que terminan en número variable precedido de texto.
     *
     * <p>Ejemplos: {@code "Mi Libro — 42"} (prefijo="Mi Libro"),
     * {@code "Capítulo Dos 7"} (prefijo="Capítulo Dos").
     * Grupos: 1 = prefijo (variante con separador), 3 = prefijo (variante sin separador).
     */
    private static final java.util.regex.Pattern TRAILING_NUM_PATTERN =
            java.util.regex.Pattern.compile(
                "^(.{2,}?)\\s*[-–—·|/]\\s*(\\d+|[IVXLCDM]{2,}|[ivxlcdm]{2,})\\s*$" +
                "|^(.{3,})\\s+(\\d+|[IVXLCDM]{2,}|[ivxlcdm]{2,})\\s*$",
                java.util.regex.Pattern.CASE_INSENSITIVE
            );

    /**
     * Elimina de las zonas de enc./pie (primeras/últimas {@value #SCAN_LINES} líneas)
     * cualquier línea que sea un número de página —puro o con prefijo textual variable—.
     *
     * <h3>Dos casos cubiertos</h3>
     * <ol>
     *   <li><b>Número puro</b>: {@code 42}, {@code XIV}, {@code Pág. 42}…
     *       detectado por {@link #PAGE_NUMBER_LINE}.</li>
     *   <li><b>Prefijo fijo + número variable</b>: p.ej. {@code "Mi Libro — 42"},
     *       {@code "Capítulo Uno  7"}. El detector extrae el prefijo textual, cuenta
     *       cuántas páginas lo tienen en la zona de enc./pie y, si supera el umbral
     *       (25 % de páginas), elimina todas esas líneas.</li>
     * </ol>
     *
     * @param rawPages lista de páginas crudas
     * @return nueva lista con las líneas de número de página eliminadas
     */
    public List<String> removeVariablePageNumbers(List<String> rawPages) {
        if (rawPages == null || rawPages.isEmpty()) return rawPages;

        int total = rawPages.size();

        // ── Paso 1: detectar prefijos "texto fijo + número cambiante" ──────────
        // Un prefijo como "Mi Libro" o "Capítulo Tres" asociado a distintos números
        // no llega al umbral del detector de frecuencias (el texto exacto cambia),
        // pero su prefijo normalizado sí aparece en muchas páginas.
        Map<String, Integer> prefixFreq = new LinkedHashMap<>();
        for (String page : rawPages) {
            String[] lines = page.split("\n");
            int len = lines.length;
            int tailStart = Math.max(SCAN_LINES, len - SCAN_LINES);
            Set<String> seenThisPage = new HashSet<>();
            for (int i = 0; i < len; i++) {
                if (i >= SCAN_LINES && i < tailStart) continue;   // solo zona enc./pie
                String t = lines[i].trim();
                if (t.isBlank() || PAGE_NUMBER_LINE.matcher(t).matches()) continue;
                String prefix = extractTrailingNumPrefix(t);
                if (prefix != null && seenThisPage.add(prefix)) {
                    prefixFreq.merge(prefix, 1, Integer::sum);
                }
            }
        }
        int varThreshold = Math.max(2, (int) Math.ceil(total * 0.25));
        Set<String> variablePrefixes = new HashSet<>();
        for (Map.Entry<String, Integer> e : prefixFreq.entrySet()) {
            if (e.getValue() >= varThreshold) variablePrefixes.add(e.getKey());
        }

        // ── Paso 2: eliminar líneas en zona enc./pie que coincidan ─────────────
        List<String> result = new ArrayList<>(rawPages.size());
        for (String page : rawPages) {
            String[] lines = page.split("\n");
            int len = lines.length;
            Set<Integer> toRemove = new HashSet<>();
            int tailStart = Math.max(SCAN_LINES, len - SCAN_LINES);

            for (int i = 0; i < len; i++) {
                if (i >= SCAN_LINES && i < tailStart) continue;
                String t = lines[i].trim();
                if (t.isBlank()) continue;
                if (PAGE_NUMBER_LINE.matcher(t).matches()) { toRemove.add(i); continue; }
                if (!variablePrefixes.isEmpty()) {
                    String prefix = extractTrailingNumPrefix(t);
                    if (prefix != null && variablePrefixes.contains(prefix)) toRemove.add(i);
                }
            }

            if (toRemove.isEmpty()) { result.add(page); continue; }
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < len; i++) {
                if (!toRemove.contains(i)) sb.append(lines[i]).append("\n");
            }
            result.add(sb.toString());
        }
        return result;
    }

    /**
     * Extrae el prefijo textual de una línea que termina en número variable.
     * Devuelve {@code null} si la línea no acaba en número o el prefijo sería trivial.
     */
    private String extractTrailingNumPrefix(String line) {
        java.util.regex.Matcher m = TRAILING_NUM_PATTERN.matcher(line);
        if (!m.matches()) return null;
        String prefix = m.group(1) != null ? m.group(1).trim()
                      : m.group(3) != null ? m.group(3).trim()
                      : null;
        if (prefix == null || prefix.length() < 2) return null;
        // Descartar si el prefijo es solo dígitos o solo numerales romanos (ya cubiertos)
        if (prefix.matches("^[\\d\\s]+$")
                || prefix.matches("^[IVXLCDMivxlcdm\\s]+$")) return null;
        return prefix;
    }

    /**
     * Aplica los patrones <em>habilitados</em> de {@code patterns} a las páginas
     * y devuelve una copia limpia (sin las líneas que coincidan).
     */
    public List<String> applyClean(List<String> rawPages, List<HeaderFooterPattern> patterns) {
        List<HeaderFooterPattern> active = patterns.stream()
                .filter(HeaderFooterPattern::isEnabled)
                .collect(Collectors.toList());

        if (active.isEmpty()) return rawPages;

        List<String> result = new ArrayList<>(rawPages.size());
        for (String page : rawPages) {
            String[] lines = page.split("\n");
            StringBuilder sb = new StringBuilder();
            for (String line : lines) {
                if (!matchesAny(line.trim(), active)) {
                    sb.append(line).append("\n");
                }
            }
            result.add(sb.toString());
        }
        return result;
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private boolean matchesAny(String line, List<HeaderFooterPattern> patterns) {
        if (line.isBlank()) return false;
        for (HeaderFooterPattern p : patterns) {
            if (p.isRegex()) {
                try {
                    if (java.util.regex.Pattern
                            .compile(p.getText(), java.util.regex.Pattern.CASE_INSENSITIVE)
                            .matcher(line).matches()) {
                        return true;
                    }
                } catch (PatternSyntaxException ignored) { /* regex inválida: se ignora */ }
            } else {
                if (line.equalsIgnoreCase(p.getText())) return true;
            }
        }
        return false;
    }
}
