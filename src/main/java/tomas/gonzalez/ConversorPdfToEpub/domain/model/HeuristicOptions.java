package tomas.gonzalez.ConversorPdfToEpub.domain.model;

/**
 * Opciones del módulo de procesado heurístico del texto, equivalente al
 * "Heuristic Processing" de Calibre.
 *
 * <p>Las operaciones marcadas como <em>(EPUB)</em> se aplican al HTML generado
 * durante la fase de exportación EPUB y no tienen efecto sobre el texto crudo.</p>
 *
 * <p>Las demás operaciones actúan sobre las páginas de texto plano, después de la
 * limpieza de enc./pie y la eliminación de índices, y antes del análisis
 * estructural.</p>
 */
public class HeuristicOptions {

    /** Activa o desactiva todo el procesado heurístico. */
    private boolean heuristicEnabled = true;

    /**
     * Une líneas que fueron partidas en el PDF por el límite de columna o de página.
     * El factor controla la longitud mínima relativa de una línea para considerarla
     * "párrafo en curso"; cuanto menor sea, más agresivo es el pegado.
     */
    private boolean joinLines = true;
    private double  joinLineFactor = 0.40;

    /**
     * Detecta y rodea de líneas en blanco las líneas que tienen aspecto de cabecera
     * o subcabecera de capítulo sin formato explícito (todo-mayúsculas, numeradas,
     * con palabras clave de sección…), para que el analizador estructural las
     * identifique con mayor fiabilidad.
     */
    private boolean detectUnformattedHeadings = true;

    /**
     * Re-numera secuencias consecutivas de elementos h1/h2 en el EPUB para evitar
     * que los lectores los interpreten como divisiones independientes.
     * <em>(EPUB)</em>
     */
    private boolean renumberH1H2Sequences = true;

    /**
     * Elimina líneas en blanco redundantes (más de una línea en blanco seguida
     * se colapsa a una sola).
     */
    private boolean deleteBlankLinesBetween = true;

    /**
     * Detecta patrones de cambio de escena (líneas formadas sólo por {@code *},
     * {@code ---}, {@code ~~~}, etc.) y los normaliza a un único marcador uniforme.
     */
    private boolean ensureSceneBreaks = true;

    /**
     * Texto que sustituye a cualquier marcador de cambio de escena detectado.
     * Si está vacío se usa {@code "* * *"} por defecto.
     */
    private String sceneBreakReplacement = "";

    /**
     * Elimina guiones de fin de línea que son particiones tipográficas de palabras
     * (p. ej. {@code "pala-\nbra"} → {@code "palabra"}).
     */
    private boolean removeUnnecessaryHyphens = true;

    /**
     * Pone en cursiva ({@code <em>}) palabras y patrones habituales
     * (palabras en lengua extranjera, títulos de obras, etc.).
     * <em>(EPUB)</em>
     */
    private boolean italicizeCommonWords = true;

    /**
     * Sustituye sangrías codificadas como entidades ({@code &emsp;}, {@code &nbsp;},
     * múltiples espacios al inicio del párrafo) por sangría CSS {@code text-indent}.
     * <em>(EPUB)</em>
     */
    private boolean replaceEntityIndents = true;

    /**
     * Elimina márgenes falsos: espacios o tabuladores al inicio de cada línea
     * que provienen de la maquetación del PDF y no son sangría real del párrafo.
     */
    private boolean removeFalseMargins = true;

    public HeuristicOptions() {}

    /** Opciones con todos los procesados activados (valores por defecto). */
    public static HeuristicOptions defaults() { return new HeuristicOptions(); }

    /** Opciones con todo el procesado desactivado. */
    public static HeuristicOptions disabled() {
        HeuristicOptions o = new HeuristicOptions();
        o.heuristicEnabled = false;
        return o;
    }

    // ── Getters / setters ────────────────────────────────────────────────────

    public boolean isHeuristicEnabled()                { return heuristicEnabled; }
    public void setHeuristicEnabled(boolean v)         { this.heuristicEnabled = v; }

    public boolean isJoinLines()                       { return joinLines; }
    public void setJoinLines(boolean v)                { this.joinLines = v; }

    public double getJoinLineFactor()                  { return joinLineFactor; }
    public void setJoinLineFactor(double v)            { this.joinLineFactor = Math.max(0.1, Math.min(0.9, v)); }

    public boolean isDetectUnformattedHeadings()       { return detectUnformattedHeadings; }
    public void setDetectUnformattedHeadings(boolean v){ this.detectUnformattedHeadings = v; }

    public boolean isRenumberH1H2Sequences()           { return renumberH1H2Sequences; }
    public void setRenumberH1H2Sequences(boolean v)    { this.renumberH1H2Sequences = v; }

    public boolean isDeleteBlankLinesBetween()         { return deleteBlankLinesBetween; }
    public void setDeleteBlankLinesBetween(boolean v)  { this.deleteBlankLinesBetween = v; }

    public boolean isEnsureSceneBreaks()               { return ensureSceneBreaks; }
    public void setEnsureSceneBreaks(boolean v)        { this.ensureSceneBreaks = v; }

    public String getSceneBreakReplacement()           { return sceneBreakReplacement; }
    public void setSceneBreakReplacement(String v)     { this.sceneBreakReplacement = v == null ? "" : v; }

    public boolean isRemoveUnnecessaryHyphens()        { return removeUnnecessaryHyphens; }
    public void setRemoveUnnecessaryHyphens(boolean v) { this.removeUnnecessaryHyphens = v; }

    public boolean isItalicizeCommonWords()            { return italicizeCommonWords; }
    public void setItalicizeCommonWords(boolean v)     { this.italicizeCommonWords = v; }

    public boolean isReplaceEntityIndents()            { return replaceEntityIndents; }
    public void setReplaceEntityIndents(boolean v)     { this.replaceEntityIndents = v; }

    public boolean isRemoveFalseMargins()              { return removeFalseMargins; }
    public void setRemoveFalseMargins(boolean v)       { this.removeFalseMargins = v; }
}
