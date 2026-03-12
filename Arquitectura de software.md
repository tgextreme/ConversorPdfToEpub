Sí. Para **Java Swing** lo plantearía como una **aplicación de escritorio local, sin backend**, con una arquitectura por capas y un pipeline de conversión muy claro.

La base técnica tiene sentido porque **PDFBox** permite extraer texto de PDFs, pero su propio enfoque deja claro que extrae contenido textual y no preserva automáticamente la semántica editorial; por eso el problema real no es “leer el PDF”, sino **reconstruir estructura**. Además, **EPUB 3.4** define EPUB como contenido web estructurado —HTML/CSS/SVG y recursos empaquetados en un único contenedor—, así que tu aplicación debe generar documentos XHTML, navegación y paquete EPUB, no simplemente “exportar páginas”. Para cerrar el flujo, **EPUBCheck** es el validador oficial del formato y puede usarse como herramienta o biblioteca Java. ([pdfbox.apache.org][1])

## 1. Objetivo del producto

Aplicación Swing para:

* abrir un PDF
* analizarlo
* extraer texto e imágenes
* detectar capítulos y bloques
* permitir una **previsualización/corrección**
* generar un `.epub`
* validar el resultado
* exportarlo

No haría una arquitectura “monolítica de formulario”, sino una **arquitectura modular por dominios**.

---

## 2. Arquitectura general

Yo usaría este esquema:

**Presentación (Swing)**
↓
**Aplicación / Casos de uso**
↓
**Dominio de conversión**
↓
**Infraestructura (PDF, EPUB, ZIP, validación, sistema de archivos)**

### Capas

#### A. Capa de presentación

Responsable solo de la UI y de orquestar acciones del usuario.

#### B. Capa de aplicación

Coordina el flujo: importar PDF, analizar, convertir, validar, exportar.

#### C. Capa de dominio

Aquí vive la lógica importante:

* segmentación del contenido
* detección de encabezados
* normalización de párrafos
* creación del modelo intermedio del libro
* generación lógica de capítulos
* construcción del TOC

#### D. Capa de infraestructura

Implementa detalles concretos:

* lectura PDF con PDFBox
* limpieza/manipulación HTML/XHTML con jsoup
* empaquetado ZIP EPUB
* validación con EPUBCheck
* lectura/escritura de archivos

**jsoup** encaja bien en esta capa para construir y limpiar XHTML/DOM de forma segura en Java. ([jsoup][2])

---

## 3. Decisión clave: usar un modelo intermedio

No conviertas directamente:

**PDF → EPUB**

Haz esto:

**PDF → Modelo intermedio estructurado → EPUB**

Ese modelo intermedio es el corazón del proyecto.

### Modelo intermedio sugerido

```text
BookProject
├── metadata
│   ├── title
│   ├── author
│   ├── language
│   ├── identifier
│   ├── publisher
│   └── coverImage
├── sourceDocument
│   ├── originalPdfPath
│   └── totalPages
├── chapters[]
│   └── Chapter
│       ├── id
│       ├── title
│       ├── blocks[]
│       └── images[]
├── toc[]
├── assets[]
└── validationReport
```

### Bloques de contenido

```text
ContentBlock
├── type: HEADING | PARAGRAPH | IMAGE | QUOTE | LIST | PAGE_BREAK | FOOTNOTE
├── text
├── styleHints
├── sourcePage
├── confidence
└── order
```

Esto te permite:

* reanalizar sin volver a cargar el PDF
* editar antes de exportar
* soportar varios formatos futuros
* desacoplar extracción y exportación

---

## 4. Módulos funcionales

## 4.1. Módulo de proyecto

Gestiona el estado global de trabajo.

### Responsabilidades

* crear proyecto
* abrir/cerrar proyecto
* guardar proyecto en JSON/XML local
* cargar sesión previa
* gestionar rutas temporales

### Clases

* `ProjectManager`
* `ProjectRepository`
* `WorkspaceService`

---

## 4.2. Módulo de importación PDF

Encapsula toda la lectura del PDF.

### Responsabilidades

* cargar documento
* leer metadatos básicos
* extraer texto por página
* extraer imágenes
* obtener posiciones si decides enriquecer el análisis
* detectar si el PDF es de texto o parece escaneado

### Clases

* `PdfImportService`
* `PdfMetadataExtractor`
* `PdfTextExtractor`
* `PdfImageExtractor`
* `PdfScanHeuristic`

### Librería

* `Apache PDFBox`

PDFBox soporta extracción de texto y su clase `PDFTextStripper` está precisamente orientada a “strip out all of the text”, ignorando formato; eso refuerza la idea de separar extracción de reconstrucción semántica. ([pdfbox.apache.org][3])

---

## 4.3. Módulo de análisis estructural

Es el módulo más importante.

### Responsabilidades

* unir líneas partidas
* detectar párrafos
* limpiar encabezados/pies repetidos
* detectar numeración de página
* identificar títulos de capítulo
* detectar listas
* detectar citas
* detectar saltos relevantes
* partir contenido por capítulos o secciones

### Clases

* `DocumentStructureAnalyzer`
* `HeaderFooterCleaner`
* `ParagraphRebuilder`
* `HeadingDetector`
* `ChapterSplitter`
* `ListDetector`
* `FootnoteDetector`

### Estrategia

Aquí usaría **heurísticas configurables**, no IA obligatoria al principio.

Ejemplos:

* línea corta + centrada + mayúsculas = posible título
* tamaño de fuente mayor = probable heading
* repetición idéntica en muchas páginas = header/footer
* doble salto + longitud suficiente = nuevo párrafo
* prefijos “Capítulo”, “Tema”, “Unidad”, “1.” = posible inicio de sección

---

## 4.3.1. Sub-módulo: detección y limpieza de encabezados/pies de página

Módulo dedicado a identificar automáticamente los encabezados y pies de página presentes en el PDF y ofrecer al usuario control granular sobre cuáles eliminar antes del análisis estructural.

### Responsabilidades

* escanear las N primeras y últimas líneas de cada página (`SCAN_LINES = 3`)
* calcular la frecuencia de aparición de cada línea candidata
* clasificar cada patrón como `ENCABEZADO`, `PIE DE PÁGINA` o `AMBOS` según su posición
* umbral configurable: ≥ 25 % de páginas y mínimo 2 ocurrencias para considerarse patrón
* permitir búsqueda manual con texto libre o expresión regular
* habilitar/deshabilitar patrones individualmente (checkbox por fila en la UI)
* aplicar la limpieza sobre las páginas antes de que `DocumentStructureAnalyzer` procese el texto
* soportar adición de patrones regex personalizados por el usuario

### Clases

| Clase | Capa | Descripción |
|---|---|---|
| `HeaderFooterAnalyzer` | `domain/analyzer` | Detección por frecuencia, búsqueda y limpieza |
| `HeaderFooterPattern` | `domain/model` | Modelo de un patrón: texto, posición, frecuencia, habilitado |
| `PatternPosition` | `domain/model` | Enum `HEADER` / `FOOTER` / `BOTH` con etiqueta en español |
| `HeaderFooterPanel` | `ui/panel` | Panel Swing completo de gestión de patrones |

### Comportamiento de `HeaderFooterAnalyzer`

```
detect(rawPages)
  ├── Para cada página: extraer primeras SCAN_LINES y últimas SCAN_LINES líneas
  ├── Acumular frecuencia por texto de línea, registrar posición (top/bottom)
  ├── Filtrar: frecuencia ≥ max(2, totalPages * 0.25)
  └── Devolver List<HeaderFooterPattern> ordenada por frecuencia desc

search(rawPages, query, useRegex)
  └── Devuelve List<String> con "Pág. X → «línea»" para cada ocurrencia

applyClean(rawPages, patterns)
  ├── Sólo actúa sobre patrones con enabled = true
  └── Elimina las líneas coincidentes (exacto o regex) en cada página

matchesAny(line, patterns)
  └── Comprueba exacto o compila regex (captura PatternSyntaxException)
```

### Integración con el pipeline

```
ConversionPipelineService.importAndAnalyze()
  ├── PASO 1 — PdfImportService     → extrae rawPages
  ├── PASO 2 — HeaderFooterAnalyzer → detecta patrones, los guarda en BookProject
  └── PASO 3 — DocumentStructureAnalyzer → analiza con resolveCleanPages():
        * si BookProject tiene patrones habilitados → applyClean()
        * si no → removeRepeatedHeadersFooters() (fallback interno por frecuencia)

ConversionPipelineService.reanalyzeStructure()
  └── Salta PASO 1 y PASO 2 (sin re-importar PDF)
        * usa rawPages y patterns ya cargados en BookProject
        └── re-ejecuta PASO 3 con los patrones activos en ese momento
```

### UI: `HeaderFooterPanel`

```
┌──────────────────────────────────────────────────────────────────────┐
│  [Buscar: _________________________] [☑ Regex] [Buscar] [✕ Limpiar]  │
├──────────────────────────────────────┬───────────────────────────────┤
│  Tabla de patrones detectados        │  Vista previa de ocurrencias  │
│  [✓][Posición][Págs.][%][Tipo][Texto]│  Pág. X → «línea completa»   │
│  [✓] Encabezado  45/100  45% Exacto  │  ...                          │
│  [ ] Pie pág.    98/100  98% Exacto  │                               │
├──────────────────────────────────────┴───────────────────────────────┤
│  [+ Añadir regex] [✕ Eliminar] [Marcar todos] [Desmarcar todos]      │
│                                        [Limpiar y re-analizar →]     │
└──────────────────────────────────────────────────────────────────────┘
```

Acciones disponibles:
- **Buscar** — busca texto libre o regex en todas las páginas y muestra ocurrencias en la vista previa
- **Checkbox por fila** — habilita/deshabilita un patrón individualmente
- **Marcar/Desmarcar todos** — activa o desactiva todos los patrones
- **Añadir patrón regex** — diálogo para ingresar un regex personalizado con posición
- **Eliminar seleccionado** — elimina el patrón de la lista del proyecto
- **Limpiar y re-analizar →** — aplica los patrones habilitados y re-ejecuta el análisis estructural (SwingWorker en `MainFrame.reanalyzeWithCurrentPatterns()`)

---

## 4.3.2. Sub-módulo: procesado heurístico del texto

Módulo equivalente al "Heuristic Processing" de Calibre. Aplica transformaciones al texto crudo **después** de la limpieza de enc./pie y la eliminación de índices, y **antes** del análisis estructural. Cada transformación es configurable de manera independiente.

### Responsabilidades

* unir líneas partidas por el límite de columna o de página (`joinLines`)
* eliminar guiones tipográficos de partición de palabras (p. ej. `"pala-\nbra"` → `"palabra"`)
* eliminar márgenes falsos: 2+ espacios/tabuladores al inicio de línea que son artefactos del layout del PDF
* colapsar líneas en blanco redundantes (más de una → una sola)
* detectar y normalizar cambios de escena (`*`, `---`, `~~~`, etc.) a un marcador uniforme
* añadir líneas en blanco alrededor de cabeceras sin formato para ayudar al analizador estructural
* almacenar opciones de nivel EPUB (`renumberH1H2Sequences`, `italicizeCommonWords`, `replaceEntityIndents`) para su uso durante la exportación

### Clases

| Clase | Capa | Descripción |
|---|---|---|
| `HeuristicOptions` | `domain/model` | Configuración completa del módulo (12 opciones + factor de unión) |
| `HeuristicProcessor` | `application` | Aplica las transformaciones de texto crudo sobre `List<String>` páginas |

### Opciones configurables

| Opción | Nivel | Por defecto | Descripción |
|---|---|---|---|
| `heuristicEnabled` | — | `true` | Activa/desactiva todo el módulo |
| `joinLines` | texto | `true` | Une líneas dentro del mismo párrafo |
| `joinLineFactor` | texto | `0.40` | Factor de longitud mínima para unión (0.10–0.90) |
| `removeUnnecessaryHyphens` | texto | `true` | Elimina guiones tipográficos de partición |
| `removeFalseMargins` | texto | `true` | Elimina 2+ espacios/tabs al inicio de línea |
| `deleteBlankLinesBetween` | texto | `true` | Colapsa múltiples blancos a uno solo |
| `ensureSceneBreaks` | texto | `true` | Normaliza marcadores de cambio de escena |
| `sceneBreakReplacement` | texto | `""` (→ `* * *`) | Texto de sustitución del marcador |
| `detectUnformattedHeadings` | texto | `true` | Rodea cabeceras sin formato de líneas en blanco |
| `renumberH1H2Sequences` | EPUB | `true` | Renumera h1/h2 consecutivos en el HTML del EPUB |
| `italicizeCommonWords` | EPUB | `true` | Pone `<em>` a palabras y patrones habituales |
| `replaceEntityIndents` | EPUB | `true` | Sustituye `&emsp;`/`&nbsp;` por CSS `text-indent` |

### Integración con el pipeline

```
ConversionPipelineService.importAndAnalyze()
  ├── PASO 1 — PdfImportService              → extrae rawPages
  ├── PASO 2 — [OCR opcional]               → reemplaza rawPages con texto Tesseract
  ├── PASO 3 — HeaderFooterAnalyzer          → detecta y elimina enc./pie
  ├── PASO 4 — DocumentStructureAnalyzer     → elimina páginas de índice (si activo)
  ├── PASO 5 — HeuristicProcessor            → transforma texto crudo  ← NUEVO
  └── PASO 6 — DocumentStructureAnalyzer     → análisis estructural final
```

### UI: sección en `ImportOptionsDialog`

```
┌─ Procesado heurístico ─────────────────────────────────────────────────────┐
│  [✓] Activar procesado heurístico                                           │
│                                                                             │
│  [✓] Unir líneas         Factor: [0.40]                                     │
│  [✓] Eliminar guiones innecesarios                                          │
│  [✓] Eliminar márgenes falsos                                               │
│  [✓] Borrar líneas en blanco redundantes                                    │
│  [✓] Normalizar cambios de escena    Marcador: [________]                   │
│  [✓] Detectar cabeceras sin formato                                         │
│  ──────────────────────────────────────────────────────────────────────────  │
│  Opciones que se aplican al HTML del EPUB:                                  │
│  [✓] Renumerar h1/h2 consecutivos (EPUB)                                   │
│  [✓] Poner en cursiva palabras habituales (EPUB)                            │
│  [✓] Reemplazar sangrías por CSS (EPUB)                                     │
└─────────────────────────────────────────────────────────────────────────────┘
```

---

## 4.4. Módulo de normalización editorial

Transforma contenido sucio en contenido editorialmente útil.

### Responsabilidades

* corregir guiones de final de línea
* recomponer palabras cortadas
* normalizar espacios
* normalizar comillas
* corregir saltos de línea erróneos
* unificar codificación y caracteres raros

### Clases

* `TextNormalizationService`
* `HyphenationFixer`
* `WhitespaceNormalizer`
* `CharacterSanitizer`

---

## 4.5. Módulo de edición/previsualización

Muy recomendable. Sin esto, el conversor será demasiado “caja negra”.

### Responsabilidades

* mostrar el contenido detectado
* permitir editar metadatos
* renombrar capítulos
* fusionar/dividir bloques
* marcar encabezados manualmente
* reordenar secciones
* eliminar pies o basura detectada
* previsualizar HTML/XHTML de salida

### Clases

* `PreviewController`
* `ChapterEditorPanel`
* `MetadataEditorPanel`
* `BlockInspectorPanel`

---

## 4.6. Módulo generador EPUB

Convierte el modelo intermedio a EPUB válido.

### Responsabilidades

* generar XHTML por capítulo
* generar `nav.xhtml`
* generar `content.opf`
* generar CSS
* copiar assets
* crear `mimetype`
* crear `META-INF/container.xml`
* empaquetar el EPUB en el orden correcto

### Clases

* `EpubBuilder`
* `XhtmlChapterGenerator`
* `NavigationDocumentGenerator`
* `PackageDocumentGenerator`
* `CssGenerator`
* `AssetCopier`
* `EpubZipPackager`

### Estructura de salida

```text
book.epub
├── mimetype
├── META-INF/
│   └── container.xml
└── OEBPS/
    ├── content.opf
    ├── nav.xhtml
    ├── styles/
    │   └── book.css
    ├── text/
    │   ├── chapter1.xhtml
    │   ├── chapter2.xhtml
    │   └── ...
    └── images/
        └── ...
```

Esto está alineado con el hecho de que EPUB 3 usa contenido estructurado web y documentos de navegación/paquete como parte del estándar. ([W3C][4])

---

## 4.7. Módulo de validación

Imprescindible para un producto serio.

### Responsabilidades

* ejecutar validación al terminar
* mostrar errores y warnings
* enlazar errores con capítulos o recursos
* bloquear exportación “final” si hay fallos críticos
* permitir exportación “forzada” en modo avanzado

### Clases

* `EpubValidationService`
* `ValidationReportMapper`
* `ValidationResult`

### Librería

* `EPUBCheck`

EPUBCheck es el verificador oficial de conformidad EPUB y puede integrarse como biblioteca Java, así que encaja perfectamente como paso final del pipeline. ([GitHub][5])

---

## 4.8. Módulo de exportación

Responsable de la salida final.

### Responsabilidades

* elegir ruta de destino
* generar nombre de archivo
* copiar recursos temporales
* limpiar temporales
* exportar informe de validación opcional

### Clases

* `ExportService`
* `FileNamingStrategy`
* `TemporaryResourceCleaner`

---

## 5. Arquitectura de la interfaz Swing

Diseño inspirado en **Calibre**: toolbar grande con botones emoji, menú mínimo, sin panel inspector lateral.

```
┌──────────────────────────────────────────────────────────────────┐
│  Menú: Archivo  |  Ayuda                                         │
├──────────────────────────────────────────────────────────────────┤
│  [📂 Abrir PDF]  [🔄 Re-analizar]  [🔎 Enc./Pies]  [💾 EPUB]  │
├─────────────────┬────────────────────────────────────────────────┤
│  Árbol de       │  [ Vista previa ]  [ Metadatos ]               │
│  capítulos      │                                                │
│  (JTree)        │  (JTabbedPane — solo 2 pestañas)               │
├─────────────────┴────────────────────────────────────────────────┤
│  Consola de proceso  (LogPanel, colapsable)                      │
├──────────────────────────────────────────────────────────────────┤
│  Barra de estado                      [barra de progreso]        │
└──────────────────────────────────────────────────────────────────┘
```

## Ventana principal

`MainFrame`

### Zonas implementadas

#### 1. Menú (mínimo)

Solo shortcuts de teclado; la acción real está en el toolbar.

* **Archivo:** Abrir PDF (`Ctrl+O`), Exportar EPUB (`Ctrl+E`), Salir
* **Ayuda:** Acerca de

#### 2. Toolbar estilo Calibre

Botones grandes con emoji + texto. Deshabilitados hasta que haya proyecto cargado (excepto Abrir PDF).

| Botón | Emoji | Acción |
|---|---|---|
| Abrir PDF | 📂 | Abre un PDF, importa y analiza |
| Re-analizar | 🔄 | Re-ejecuta el análisis sobre el proyecto actual |
| Enc. / Pies | 🔎 | Abre ventana flotante de encabezados/pies |
| Exportar EPUB | 💾 | Genera y guarda el archivo EPUB |

#### 3. Panel lateral izquierdo

`BookTreePanel` — árbol `JTree` con los capítulos del libro.

#### 4. Panel central (2 pestañas)

`JTabbedPane` con únicamente:

* **Vista previa** — tabla de bloques del capítulo seleccionado + área de texto (`PreviewPanel`)
* **Metadatos** — formulario editable con los datos del libro (`MetadataPanel`)

#### 5. Ventana flotante: Enc. / Pies

`JDialog` no-modal (se puede tener abierta mientras se trabaja en la ventana principal). Contiene `HeaderFooterPanel` completo.

* Se crea la primera vez que se pulsa el botón, luego se reutiliza
* Al pulsar **Limpiar y re-analizar →** llama a `MainFrame.reanalyzeWithCurrentPatterns()` vía callback

#### 6. Panel inferior

`LogPanel` — consola de proceso compacta (120 px), colapsable con el divisor.
---


## 6. Patrón de diseño recomendado en Swing

Para Swing te recomiendo una mezcla de:

* **MVC/MVP**
* **servicios de aplicación**
* **event bus simple** o listeners internos

### Estructura

#### Vista

Componentes Swing puros:

* `MainFrame`
* `ImportPanel`
* `PreviewPanel`
* `MetadataPanel`
* `ValidationPanel`

#### Controladores / Presenters

* `MainController`
* `ImportController`
* `PreviewController`
* `ExportController`

#### Servicios

* `PdfImportService`
* `ConversionPipelineService`
* `EpubBuilder`
* `ValidationService`

#### Modelos de vista

* `ProjectViewModel`
* `ChapterViewModel`
* `ValidationViewModel`

---

## 7. Flujo principal de ejecución

### Caso de uso 1: importar PDF

1. Usuario selecciona PDF.
2. `ImportController` llama a `PdfImportService`.
3. Se carga metadato y texto bruto.
4. Se crea `BookProject`.
5. Se muestra resumen.

### Caso de uso 2: analizar documento

1. `ConversionPipelineService` lanza:

   * limpieza
   * reconstrucción de párrafos
   * detección de headings
   * creación de capítulos
2. Se genera modelo intermedio.
3. La UI actualiza árbol y preview.

### Caso de uso 3: edición manual

1. Usuario corrige títulos o bloques.
2. Se actualiza `BookProject`.
3. Se marca proyecto como modificado.

### Caso de uso 4: exportar EPUB

1. `EpubBuilder` genera estructura XHTML/CSS/OPF/NAV.
2. `EpubZipPackager` empaqueta.
3. `EpubValidationService` valida.
4. Si todo va bien, se exporta resultado.

---

## 8. Pipeline de conversión

Lo dejaría así:

```text
[1] Cargar PDF
    ↓
[2] Extraer texto e imágenes
    ↓
[3] OCR (opcional — si PDF escaneado o baja calidad de texto)
    ↓
[4] Limpiar ruido (enc./pie de página)
    ↓
[5] Eliminar páginas de índice (opcional)
    ↓
[6] Procesado heurístico (unir líneas, guiones, márgenes, escenas…)
    ↓
[7] Detectar títulos y capítulos / análisis estructural
    ↓
[8] Construir modelo intermedio BookProject
    ↓
[9] Previsualización / edición manual
    ↓
[10] Generar XHTML + CSS + OPF + NAV
    ↓
[11] Empaquetar EPUB
    ↓
[12] Validar con EPUBCheck
    ↓
[13] Exportar
```

---

## 9. Estructura de paquetes Java

Yo lo organizaría así:

```text
com.tomasgd.pdf2epub
├── app
│   ├── Main.java
│   ├── AppBootstrap.java
│   └── AppContext.java
├── ui
│   ├── frame
│   ├── panel
│   ├── dialog
│   ├── model
│   └── controller
├── application
│   ├── service
│   ├── usecase
│   └── dto
├── domain
│   ├── model
│   ├── enum
│   ├── rule
│   ├── analyzer
│   └── builder
├── infrastructure
│   ├── pdf
│   ├── epub
│   ├── validation
│   ├── fs
│   └── serializer
├── common
│   ├── util
│   ├── exception
│   ├── event
│   └── logging
└── test
```

---

## 10. Clases núcleo mínimas

Estas serían mis clases base para un primer MVP serio:

### Núcleo de aplicación

* `MainController`
* `ConversionPipelineService`
* `ProjectManager`

### PDF

* `PdfImportService`
* `PdfTextExtractor`
* `PdfImageExtractor`

### Dominio

* `BookProject`
* `Chapter`
* `ContentBlock`
* `BookMetadata`

### Análisis

* `DocumentStructureAnalyzer`
* `ParagraphRebuilder`
* `HeadingDetector`
* `HeaderFooterCleaner`

### EPUB

* `EpubBuilder`
* `XhtmlChapterGenerator`
* `NavigationDocumentGenerator`
* `PackageDocumentGenerator`
* `EpubZipPackager`

### Validación

* `EpubValidationService`
* `ValidationReport`

### UI

* `MainFrame`
* `ProjectTreePanel`
* `PreviewPanel`
* `MetadataPanel`
* `ValidationPanel`

---

## 11. Concurrencia en Swing

Esto es importante.

No hagas análisis ni exportación en el hilo de UI.

### Recomendación

Usa:

* `SwingWorker`
* `ExecutorService` para tareas largas
* publicación de progreso hacia barra/progreso/log

### Tareas en background

* carga de PDF
* extracción de texto
* análisis estructural
* generación EPUB
* validación

### Tareas en EDT

* refrescar paneles
* mostrar diálogos
* actualizar tablas/árboles

---

## 12. Persistencia local

No necesitas base de datos al principio.

Usaría:

* JSON para guardar el proyecto
* carpeta temporal de trabajo
* caché de imágenes extraídas

### Ejemplo de workspace

```text
workspace/
└── proyecto-uuid/
    ├── source/
    │   └── original.pdf
    ├── extracted/
    │   ├── pages.json
    │   └── images/
    ├── normalized/
    │   └── book-project.json
    ├── build/
    │   └── epub/
    └── reports/
        └── validation-report.json
```

---

## 13. Configuración del sistema

Añadiría un `settings.json` con:

* idioma por defecto del EPUB
* estrategia de detección de capítulos
* eliminar headers/footers sí/no
* agresividad de reconstrucción de párrafos
* generar portada automática sí/no
* validación automática sí/no
* directorio de exportación por defecto

---

## 14. Gestión de errores

Necesitas una jerarquía clara:

* `PdfImportException`
* `DocumentAnalysisException`
* `EpubBuildException`
* `ValidationException`
* `ExportException`

Y un `ErrorDialogService` en UI para:

* error técnico
* mensaje amigable
* detalle expandible
* log interno

---

## 15. Funcionalidades del MVP

Para no perderte, el **MVP realista** sería este:

### Versión 1

* abrir PDF de texto
* extraer texto
* detectar capítulos básicos
* editar metadatos
* generar XHTML
* generar EPUB
* validar
* exportar

### No meter todavía

* OCR
* tablas complejas
* fórmulas
* PDFs escaneados
* fixed layout
* edición visual avanzada WYSIWYG
* notas complejas
* detección perfecta de estilos

---

## 16. Funcionalidades avanzadas futuras

Cuando el MVP funcione, puedes añadir:

* OCR para PDFs escaneados
* portada generada automáticamente
* perfiles de exportación
* modo “libro”, “manual”, “apuntes”
* corrección semántica con IA
* comparación PDF original vs EPUB generado
* editor HTML integrado
* batch conversion
* CLI aparte reutilizando el mismo dominio

---

## 17. Stack técnico recomendado

### Base

* **Java 21 LTS**
* **Swing**
* **Maven**

### Librerías

* **Apache PDFBox** para PDF ([pdfbox.apache.org][3])
* **jsoup** para construir/limpiar XHTML ([jsoup][2])
* **EPUBCheck** para validación ([GitHub][5])
* Jackson o Gson para JSON
* SLF4J + Logback para logs

---

## 18. Arquitectura resumida en una frase

La arquitectura correcta es:

**Swing para la UI + servicios de aplicación para orquestación + dominio con modelo intermedio de libro + infraestructura aislada para PDF/EPUB/validación.**

Eso te da:

* mantenibilidad
* escalabilidad
* posibilidad de depurar
* posibilidad de añadir IA u OCR después
* reutilización futura para CLI o JavaFX

---

## 19. Recomendación final de enfoque

Yo lo empezaría así:

**Fase 1**
Conversor local para PDFs de texto simples.

**Fase 2**
Editor de estructura manual.

**Fase 3**
Mejoras heurísticas.

**Fase 4**
OCR/IA opcional.

Ese orden es el bueno.
Si intentas empezar por “que convierta cualquier PDF perfectamente”, el proyecto se te va a disparar.

Puedo darte ahora la **estructura completa de carpetas y clases Java** para empezar el proyecto en Eclipse o IntelliJ, con nombres de clases, responsabilidades y orden de implementación.

[1]: https://pdfbox.apache.org/docs/2.0.0/javadocs/org/apache/pdfbox/text/PDFTextStripper.html?utm_source=chatgpt.com "PDFTextStripper (Apache PDFBox 2.0.0 API)"
[2]: https://jsoup.org/?utm_source=chatgpt.com "jsoup: Java HTML parser, built for HTML editing, cleaning ..."
[3]: https://pdfbox.apache.org/?utm_source=chatgpt.com "Apache PDFBox | A Java PDF Library"
[4]: https://www.w3.org/TR/epub-34/?utm_source=chatgpt.com "EPUB 3.4"
[5]: https://github.com/w3c/epubcheck?utm_source=chatgpt.com "w3c/epubcheck: The conformance checker for EPUB ..."

---

## 20. Nuevas funcionalidades implementadas (iteración 2)

Las siete funcionalidades siguientes han sido añadidas al proyecto en la segunda iteración de desarrollo. El número de tests sigue en BUILD SUCCESS (96 tests, 0 fallos).

---

### 20.1. Extracción de imágenes del PDF *(Feature 1)*

**Objetivo:** que el EPUB final incluya las imágenes que contiene el PDF original.

#### Clases involucradas

| Clase | Capa | Rol |
|---|---|---|
| `PdfImageExtractor` | `infrastructure/pdf` | Extrae portada e imágenes embebidas usando PDFBox |
| `BookProject` | `domain/model` | Almacena `coverImageBytes` y `pageImages` (transient) |
| `PdfImportService` | `infrastructure/pdf` | Llama al extractor dentro del bloque `try (PDDocument …)` |
| `EpubBuilder` | `infrastructure/epub` | Escribe las imágenes como entradas ZIP en `OEBPS/images/` |
| `PackageDocumentGenerator` | `infrastructure/epub` | Añade ítems `<item>` al manifiesto OPF por cada imagen de página |

#### Comportamiento de `PdfImageExtractor`

- **`extractCoverImage(PDDocument)`** → renderiza la página 0 a 120 DPI como JPEG (`PDFRenderer.renderImageWithDPI`).
- **`extractPageImages(PDDocument)`** → itera los `XObject` de cada página, filtra los `PDImageXObject` con dimensión ≥ 80 px y los convierte a JPEG (calidad 0.75).
- Los bytes se convierten a RGB antes de comprimir (JPEG no admite canal alfa).

#### Integración en el pipeline

```
PdfImportService.importPdf()
  └── dentro del try (PDDocument …)
        ├── PdfImageExtractor.extractCoverImage() → project.setCoverImageBytes()
        └── PdfImageExtractor.extractPageImages() → project.setPageImages()

DocumentStructureAnalyzer.analyze()
  └── injectImageBlocks(chapters, project.getPageImages())
        → inserta ContentBlock(IMAGE, "pX_iY.jpg") en el capítulo correspondiente
```

#### Nombres de fichero

- Portada: `OEBPS/images/cover.jpg`
- Imágenes de página: `OEBPS/images/p{pagina}_i{indice}.jpg` (base 1)

---

### 20.2. Detección de tablas *(Feature 2)*

**Objetivo:** detectar contenido tabular extraído del PDF y exportarlo como `<table>` HTML en el EPUB.

#### Tipo de bloque añadido

`ContentBlockType.TABLE("Tabla")` — añadido entre `LIST` y `PAGE_BREAK`.

#### Clases involucradas

| Clase | Capa | Rol |
|---|---|---|
| `DocumentStructureAnalyzer` | `domain/analyzer` | Detecta párrafos tabulares antes de `joinLines` |
| `XhtmlChapterGenerator` | `infrastructure/epub` | Genera `<table><tr><td>` a partir del texto bruto |
| `EpubBuilder` | `infrastructure/epub` | CSS de tabla añadido a `book.css` |

#### Heurística de detección (`isTableParagraph`)

Un párrafo sin procesar se clasifica como tabla si:
1. Tiene ≥ 2 líneas no vacías.
2. ≥ 60 % de esas líneas contienen 3 o más espacios/tabuladores consecutivos entre caracteres (`MULTI_SPACE`).

El texto original (con saltos de línea) se preserva como valor del bloque TABLE para que el generador XHTML pueda dividirlo en filas y celdas.

#### CSS añadido

```css
table { width:100%; border-collapse:collapse; margin:1em 0; font-size:0.9em; }
td, th { border:1px solid #ccc; padding:0.4em 0.8em; }
tr:nth-child(even) td { background-color:#f8f8f8; }
```

---

### 20.3. Notas al pie mejoradas *(Feature 3)*

**Objetivo:** detectar automáticamente notas al pie en el texto extraído del PDF.

#### Patrón `FOOTNOTE_MARKER`

```java
[\\d\\u00B9\\u00B2\\u00B3\\u2070-\\u2079]+[.)\\s].*  // 1. 2) 3 texto…
| [*†‡§][\\s.].*                                      // * † ‡ § texto
| \\[\\d+\\]\\s.*                                     // [1] texto
```

#### Heurística (`isFootnoteParagraph`)

- El párrafo tiene ≤ 8 líneas.
- La primera línea coincide con el patrón anterior.
- Se evalúa **después** de la detección de títulos para evitar falsos positivos con secciones numeradas como "1. Introducción".

#### Resultado en el EPUB

```html
<aside epub:type="footnote"><p>1. Texto de la nota.</p></aside>
```

El CSS ya existente de `aside[epub|type~='footnote']` aplica automáticamente el estilo reducido.

---

### 20.4. Vista previa HTML en la aplicación *(Feature 4)*

**Objetivo:** que la pestaña de vista previa muestre el capítulo renderizado como HTML además de la tabla de bloques y el texto plano.

#### Cambios en `PreviewPanel`

- Nueva pestaña **"Vista HTML"** con `JEditorPane` (tipo MIME `text/html`, no editable).
- Método `generateHtml(Chapter)`: genera HTML completo con estilos inline (body, h1/h2/h3, p, blockquote, table, figure, small).
- Método `blockToHtml(ContentBlock)`: convierte cada tipo de bloque a su tag HTML correspondiente.

#### Correspondencia de tipos

| `ContentBlockType` | HTML generado |
|---|---|
| `HEADING_1/2/3` | `<h1>/<h2>/<h3>` |
| `PARAGRAPH` | `<p>` |
| `QUOTE` | `<blockquote><p>` |
| `FOOTNOTE` | `<p><small><i>` |
| `LIST` | `<ul><li>` |
| `TABLE` | `<table><tr><td>` |
| `IMAGE` | `<figure>[Imagen: …]</figure>` |

---

### 20.5. Editor de metadatos completo *(Feature 5)*

**Objetivo:** añadir el campo identificador (ISBN/UUID) y la selección manual de portada en el panel de metadatos.

#### Cambios en `MetadataPanel`

**Campo identificador:**
- `JTextField identifierField` — muestra y permite editar `BookMetadata.identifier` (UUID generado por defecto al crear el proyecto, pero editable para ISBN reales).

**Selector de portada:**
- `JLabel coverStatusLabel` — muestra "Portada detectada del PDF" (verde) o "Sin portada" (gris).
- `JButton coverButton` — abre `JFileChooser` para elegir JPG/PNG.
- Método `chooseCoverImage()` → lee el archivo, lo convierte a JPEG (RGB, sin alpha) y lo guarda en `pendingCoverBytes`.
- Método `imageFileToJpeg(File)` → convierte PNG/JPEG a bytes JPEG usando `ImageIO` + `BufferedImage`.

**En `applyChanges()`:**
- Si `pendingCoverBytes != null` → llama a `currentProject.setCoverImageBytes(pendingCoverBytes)`.
- El identificador no vacío actualiza `BookMetadata.identifier`.

---

### 20.6. Detección y asignación de portada *(Feature 6)*

**Objetivo:** que el EPUB incluya una portada procedente del PDF (primera página renderizada) o elegida manualmente por el usuario.

#### Fuentes de portada (orden de precedencia)

1. **Automática**: `PdfImageExtractor.extractCoverImage()` renderiza la página 0 del PDF a 120 DPI → bytes JPEG → `BookProject.coverImageBytes`.
2. **Manual**: `MetadataPanel.chooseCoverImage()` carga un JPG/PNG del disco.

#### Integración en el EPUB

- `EpubBuilder.build()`: escribe `OEBPS/images/cover.jpg` si `coverImageBytes != null`.
- `PackageDocumentGenerator.generate()`:
  - Metadatos: `<meta name="cover" content="cover-image"/>`.
  - Manifiesto: `<item id="cover-image" href="images/cover.jpg" media-type="image/jpeg" properties="cover-image"/>`.

#### CSS de figuras añadido

```css
figure { margin:1em 0; text-align:center; }
figure img { max-width:100%; height:auto; }
```

---

### 20.7. Historial de archivos recientes *(Feature 7)*

**Objetivo:** que la aplicación recuerde los últimos PDFs abiertos y permita reabrirlos con un clic.

#### Clase `RecentFilesManager`

- Package: `ui`
- Almacenamiento: `java.util.prefs.Preferences` (persiste entre sesiones sin fichero adicional).
- Capacidad: últimos 8 archivos.
- `getRecentFiles()` → devuelve `List<File>` filtrada a archivos que siguen existiendo en disco.
- `addRecentFile(File)` → inserta al principio, elimina duplicados, trunca a 8.

#### Integración en `MainFrame`

- Campo `private final RecentFilesManager recentFiles`.
- Campo `private JMenu recentMenu` — submenú "Recientes" en el menú Archivo.
- `refreshRecentMenu()` — repuebla el submenú; si no hay recientes muestra "(ninguno)" deshabilitado.
- `openPdfFile(File)` — abre directamente un PDF de los recientes sin mostrar el selector de archivo.
- Se llama a `addRecentFile` y `refreshRecentMenu` tras cada apertura exitosa de PDF (tanto desde `openPdf()` como desde `openPdfFile()`).

---

### Resumen del estado del proyecto tras la iteración 2

| Módulo | Clases nuevas | Clases modificadas |
|---|---|---|
| `infrastructure/pdf` | `PdfImageExtractor` | `PdfImportService` |
| `domain/model` | — | `BookProject`, `ContentBlockType` |
| `domain/analyzer` | — | `DocumentStructureAnalyzer` |
| `infrastructure/epub` | — | `EpubBuilder`, `PackageDocumentGenerator`, `XhtmlChapterGenerator` |
| `ui/panel` | — | `PreviewPanel`, `MetadataPanel` |
| `ui` | `RecentFilesManager` | `MainFrame` |

**Tests:** 96 pasando, 0 fallos, BUILD SUCCESS.

---

## 21. Ampliación: EPUB Audio Suite

Esta sección documenta la evolución del programa desde un conversor PDF→EPUB hacia una **plataforma de procesamiento de EPUB con salida de audio**, equivalente en funcionalidad a lo que herramientas como Balabolka hacen con documentos de texto.

### 21.1. Objetivo de la ampliación

Pasar de:

**EPUB Merger** → unir varios EPUB en uno

a:

**EPUB Audio Suite**
→ unir EPUB
→ extraer y limpiar texto
→ segmentar por reglas
→ convertir a voz
→ exportar audio por capítulos o bloques
→ generar audioapuntes
→ procesar por lotes
→ reutilizar perfiles de voz y reglas

---

### 21.2. Estilo arquitectónico recomendado

**Monolito modular de escritorio** con patrón **Hexagonal + pipeline de procesamiento + motor de trabajos**.

- **UI** separada del núcleo
- **Casos de uso** claros por función
- **Adaptadores** para EPUB, TTS, FFmpeg, almacenamiento, exportación
- **Pipeline**: `EPUB → Texto normalizado → Segmentos → Audio → Paquete final`

---

### 21.3. Vista general de módulos

```text
[UI Escritorio]
   |
   v
[Application Layer / Use Cases]
   |
   +--> [Project Management]
   +--> [EPUB Processing]
   +--> [Text Processing]
   +--> [Segmentation Engine]
   +--> [TTS Orchestrator]
   +--> [Audio Post-Processing]
   +--> [Batch Jobs / Queue]
   +--> [Export / Packaging]
   +--> [Profiles / Settings / Dictionaries]
   |
   v
[Domain Model]
   |
   v
[Infrastructure Adapters]
   +--> EPUB parser
   +--> SQLite/H2
   +--> Local TTS engines
   +--> Cloud TTS engines
   +--> FFmpeg
   +--> File system
   +--> Logging
```

---

### 21.4. Nuevas entidades del dominio

#### `TextSegment`

Unidad mínima procesable de texto.

| Campo | Tipo | Descripción |
|---|---|---|
| `id` | String | Identificador único |
| `projectId` | String | Proyecto al que pertenece |
| `orderIndex` | int | Posición en la secuencia |
| `chapterId` | String | Capítulo de origen |
| `title` | String | Título del segmento |
| `content` | String | Texto del segmento |
| `charCount` | int | Número de caracteres |
| `estimatedDuration` | double | Duración estimada en segundos |
| `startMarker` | String | Marca de inicio en el texto original |
| `endMarker` | String | Marca de fin en el texto original |
| `type` | enum | `CHAPTER`, `PARAGRAPH`, `MANUAL`, `AUDIO_NOTE` |

#### `VoiceProfile`

Configuración de síntesis de voz reutilizable.

| Campo | Tipo | Descripción |
|---|---|---|
| `engineType` | String | Motor TTS (SAPI, Edge, OpenAI, etc.) |
| `voiceId` | String | Identificador de la voz |
| `language` | String | Idioma (es-ES, en-US, etc.) |
| `rate` | float | Velocidad (0.5–2.0) |
| `pitch` | float | Tono |
| `volume` | float | Volumen |
| `style` | String | Estilo de narración (neutral, académico, etc.) |
| `pronunciationDictionaryId` | String | Diccionario de pronunciación asociado |
| `pauseRules` | Map | Reglas de pausa por símbolo |
| `ssmlEnabled` | boolean | Si admite SSML |

#### `SegmentationProfile`

Cómo se divide el texto.

| Campo | Tipo | Descripción |
|---|---|---|
| `splitMode` | enum | Modo principal de división |
| `maxChars` | int | Límite máximo de caracteres por segmento |
| `maxWords` | int | Límite máximo de palabras |
| `splitByChapter` | boolean | Dividir por capítulo |
| `splitByHeading` | boolean | Dividir por heading |
| `splitByParagraph` | boolean | Dividir por párrafo |
| `mergeShortSegments` | boolean | Fusionar segmentos demasiado cortos |
| `preserveDialogues` | boolean | No cortar dentro de diálogos |
| `targetDurationSeconds` | int | Duración objetivo en segundos |

#### `AudioProfile`

Cómo se genera la salida de audio.

| Campo | Tipo | Descripción |
|---|---|---|
| `format` | enum | `MP3`, `OGG`, `WAV`, `M4B` |
| `bitrate` | int | Kbps |
| `sampleRate` | int | Hz |
| `channels` | int | 1 = mono, 2 = estéreo |
| `normalizeLoudness` | boolean | Normalización de volumen |
| `trimSilence` | boolean | Recortar silencios |
| `insertIntroSilence` | int | ms de silencio al inicio |
| `insertOutroSilence` | int | ms de silencio al final |

#### `PronunciationDictionary`

Sustituciones y reglas de pronunciación.

| Campo | Tipo | Descripción |
|---|---|---|
| `entries` | Map<String,String> | Sustituciones simples |
| `regexRules` | List | Reglas con expresión regular |
| `homographRules` | List | Reglas para homógrafos |
| `locale` | String | Idioma al que aplica |

---

### 21.5. Nuevos casos de uso

```text
ImportEpubUseCase
MergeEpubsUseCase
ExtractTextUseCase
NormalizeTextUseCase
PreviewPronunciationUseCase
SplitTextUseCase
GenerateAudioUseCase
GenerateAudioNotesUseCase
JoinAudioSegmentsUseCase
ExportAudiobookUseCase
ProcessBatchUseCase
SaveProfileUseCase
RetryFailedJobUseCase
```

---

### 21.6. Motor de segmentación

Es el núcleo de la división de texto para audio.

#### Modos de segmentación

| Modo | Descripción |
|---|---|
| Libro completo | Un único segmento con todo el texto |
| Por capítulo | Un segmento por capítulo del TOC |
| Por heading | División en cada subtítulo detectado |
| Por párrafo | Un segmento por párrafo |
| Por N caracteres | Bloques de máximo N caracteres |
| Por N palabras | Bloques de máximo N palabras |
| Por duración estimada | Segmentos de duración objetivo |
| Manual | El usuario define los cortes |
| Híbrido | Primero por capítulo, luego por límite de caracteres |

#### Reglas de corte

- No cortar dentro de un diálogo si es evitable.
- Priorizar final de oración: `.` `?` `!` `;` salto de párrafo.
- Si se supera el límite sin separador fuerte, buscar coma.
- Si no existe, cortar por palabra.
- Fusionar segmentos que queden por debajo del mínimo configurable.

#### Clases

| Clase | Descripción |
|---|---|
| `SegmentationEngine` | Orquestador principal |
| `SegmentationStrategy` | Interfaz común |
| `ByChapterStrategy` | División por capítulo |
| `ByCharacterCountStrategy` | División por límite de caracteres |
| `ByEstimatedDurationStrategy` | División por duración estimada |
| `HybridSegmentationStrategy` | Estrategia combinada |
| `SegmentBoundaryResolver` | Resolve el punto exacto de corte |

---

### 21.7. Orquestador TTS

Abstrae cualquier motor de síntesis de voz.

#### Interfaz central

```text
TtsEngine
 + synthesize(segment, voiceProfile, outputSpec) -> AudioArtifact
 + preview(text, voiceProfile) -> AudioStream
 + listVoices() -> List<VoiceDescriptor>
 + supports(feature) -> boolean
```

#### Implementaciones previstas

| Clase | Motor |
|---|---|
| `WindowsSapiTtsEngine` | SAPI local de Windows |
| `EdgeTtsEngine` | Edge TTS (Microsoft online) |
| `OpenAiTtsEngine` | OpenAI TTS API |
| `AzureTtsEngine` | Azure Cognitive Services |
| `GoogleTtsEngine` | Google Cloud TTS |
| `OfflinePiperTtsEngine` | Piper TTS (offline, local) |
| `FallbackCompositeTtsEngine` | Fallback automático entre motores |

#### Capability Matrix

Cada motor declara sus capacidades para degradación funcional elegante:

| Capacidad | Descripción |
|---|---|
| `pitch` | Soporte de ajuste de tono |
| `rate` | Soporte de velocidad variable |
| `ssml` | Soporte de SSML |
| `phonemes` | Soporte de fonemas personalizados |
| `chapterMarkers` | Soporte de marcadores de capítulo |
| `streaming` | Soporte de streaming de audio |
| `batch` | Soporte de síntesis por lotes |

---

### 21.8. Subsistema de audioapuntes

Transforma texto académico o técnico en audio fragmentado y fácil de estudiar.

#### Modos de audioapuntes

| Modo | Descripción |
|---|---|
| Lectura continua | Lee el contenido tal cual |
| Apuntes segmentados | Convierte cada sección en una pista separada |
| Pregunta–respuesta | Detecta patrones de definición/concepto/pregunta y los formatea didácticamente |
| Repaso espaciado | Genera audios cortos por conceptos clave |
| Tarjetas sonoras | Cada bloque exportado como unidad independiente |

#### Componentes

| Clase | Descripción |
|---|---|
| `StudyModeService` | Orquesta el modo de estudio seleccionado |
| `ConceptExtractor` | Detecta definiciones, conceptos clave y listas |
| `QuestionAnswerFormatter` | Formatea pares pregunta-respuesta para audio |
| `RevisionPackBuilder` | Construye paquetes de repaso |
| `PlaylistGenerator` | Genera playlists M3U/JSON |

#### Salidas

- Carpeta con audios numerados
- Índice CSV/JSON
- Playlist M3U
- Audio único unido
- Capítulo por tema

---

### 21.9. Postprocesado de audio

Módulo posterior a la síntesis TTS.

#### Funciones

- Normalización de volumen (LUFS)
- Conversión de formato (MP3, OGG, WAV, M4B)
- Inserción de silencios entre pistas
- Fade in/out opcional
- Renombrado y ordenación
- Unión de fragmentos
- Metadatos ID3/Vorbis
- Incrustación de portada
- Capítulos embebidos (M4B)

#### Adaptador principal

`FfmpegAudioAdapter` — encapsula todas las llamadas a FFmpeg detrás de un servicio limpio. No se reparten llamadas por el resto de la aplicación.

---

### 21.10. Contratos de las interfaces nuevas

#### Normalización de texto

```text
TextNormalizer
 + normalize(rawText, normalizationProfile) -> NormalizedText
```

#### Pronunciación

```text
PronunciationService
 + apply(text, dictionaryProfile) -> String
 + validateRules(profile) -> ValidationResult
```

#### Segmentación

```text
SegmentationService
 + split(text, segmentationProfile, toc) -> List<TextSegment>
```

#### TTS

```text
TtsService
 + preview(text, voiceProfile) -> PreviewHandle
 + synthesize(segment, voiceProfile, audioProfile) -> AudioArtifact
```

#### Ensamblado de audio final

```text
AudioAssembler
 + join(artifacts, joinProfile) -> AudioArtifact
 + tag(artifact, metadata) -> AudioArtifact
 + generateChapters(artifact, chapterMap) -> AudioArtifact
```

---

### 21.11. Motor de trabajos (Job Queue)

El procesamiento de audio no puede hacerse desde el hilo de UI.

#### Clases

| Clase | Descripción |
|---|---|
| `JobManager` | Gestiona el ciclo de vida de todos los jobs |
| `JobQueue` | Cola de trabajos pendientes |
| `WorkerPool` | Pool de hilos para ejecución |
| `JobProgressTracker` | Seguimiento de progreso por job y por segmento |
| `RetryPolicy` | Política de reintentos por tipo de error |
| `CancellationToken` | Cancelación cooperativa |

#### Tipos de job

| Job | Descripción |
|---|---|
| `ExtractTextJob` | Extrae texto de EPUB/PDF |
| `NormalizeTextJob` | Normaliza y aplica diccionario |
| `SegmentTextJob` | Segmenta el texto |
| `SynthesizeSegmentJob` | Sintetiza un segmento con TTS |
| `MergeAudioJob` | Une fragmentos de audio |
| `ExportPackageJob` | Empaqueta y exporta el resultado final |

#### Ventajas

- Procesamiento por lotes sin bloqueo de UI
- Pausa y reanudación
- Cancelación real en cualquier momento
- Reintento automático por fallo de red o TTS
- Progreso granular por archivo y por segmento

---

### 21.12. Pipeline de procesamiento completo (con audio)

```text
1.  Importar EPUB(s)
2.  Unir EPUB(s) si procede
3.  Extraer metadatos y TOC
4.  Extraer texto
5.  Normalizar texto
6.  Aplicar diccionario / reglas de pronunciación
7.  Segmentar
8.  Previsualizar 1 o varios segmentos
9.  Procesar TTS (por SynthesizeSegmentJob)
10. Postprocesar audio (FFmpeg)
11. Unir o empaquetar
12. Exportar
13. Guardar proyecto + logs + manifiesto
```

---

### 21.13. Persistencia extendida

#### Recomendación

**SQLite** para estado del proyecto + sistema de ficheros para artefactos pesados.

#### Qué guardar en base de datos

- Proyectos, segmentos, perfiles, diccionarios
- Jobs, historial, logs resumidos, manifiestos de exportación

#### Qué guardar en disco

- EPUB originales y unido
- Texto bruto y normalizado
- Audios intermedios y finales
- Portadas, caché TTS

#### Estructura de carpetas del proyecto

```text
/projects
  /project-001
    /sources
    /merged
    /text
      raw.txt
      normalized.txt
    /segments
      segments.json
    /audio-temp
    /audio-final
    /exports
    /logs
    manifest.json
```

---

### 21.14. Perfiles de usuario reutilizables

#### VoiceProfile (ejemplos)

- Narración neutra
- Voz académica
- Voz rápida para repaso

#### SegmentationProfile (ejemplos)

- Audiolibro largo
- Apuntes cortos
- Pistas de 2–4 minutos
- Máximo 1.500 caracteres

#### AudioProfile (ejemplos)

- MP3 móvil
- OGG ligero
- WAV máster
- M4B audiolibro

#### PronunciationProfile (ejemplos)

- Términos técnicos
- Nombres propios
- Anglicismos
- Siglas

---

### 21.15. Paquetes Java para el módulo de audio

```text
com.tomas.epubaudio
 ├── app
 │    ├── usecase
 │    ├── service
 │    └── dto
 ├── domain
 │    ├── model
 │    ├── repository
 │    ├── rule
 │    └── event
 ├── infrastructure
 │    ├── epub
 │    ├── tts
 │    ├── audio
 │    ├── persistence
 │    ├── filesystem
 │    └── logging
 ├── ui
 │    ├── main
 │    ├── project
 │    ├── editor
 │    ├── segmentation
 │    ├── voice
 │    ├── batch
 │    └── settings
 └── shared
      ├── util
      ├── concurrency
      └── config
```

---

### 21.16. Pantallas nuevas en la UI

| Nº | Pantalla | Descripción |
|---|---|---|
| 1 | Biblioteca de proyectos | Inicio con lista de proyectos |
| 2 | Importar / Unir EPUB | Selección y unión de archivos |
| 3 | Editor de texto extraído | Texto normalizado editable |
| 4 | Segmentación | Panel de configuración y previsualización de segmentos |
| 5 | Configuración de voz | Selección de motor, voz y parámetros |
| 6 | Audioapuntes | Configuración del modo de estudio |
| 7 | Procesamiento por lotes | Gestión de cola de trabajos |
| 8 | Exportación | Opciones de formato y destino |
| 9 | Logs / Diagnóstico | Consola de actividad extendida |
| 10 | Preferencias avanzadas | Perfiles, diccionarios, motores |

---

### 21.17. Riesgos técnicos y soluciones

| Riesgo | Solución |
|---|---|
| Textos demasiado largos | Segmentación obligatoria, caché por bloques, reanudación por segmento |
| Calidad irregular de pronunciación | Diccionarios, previsualización por fragmento, motor alternativo por capítulo |
| EPUB mal formados | Parser tolerante, extractor HTML fallback, validación previa |
| Motores TTS con capacidades distintas | Capability Matrix, degradación funcional elegante |
| UI bloqueada durante síntesis | Jobs asíncronos, eventos de progreso, cancelación real |

---

### 21.18. Hoja de implementación por fases

#### Fase 1 — Base de audio (partiendo del MVP PDF→EPUB ya funcional)

- Importar y unir EPUB
- Extraer y normalizar texto
- Segmentación por capítulo y por N caracteres
- Motor TTS local (Windows SAPI)
- Exportar MP3/WAV
- Cola de trabajos básica

#### Fase 2 — Nivel serio

- Diccionarios de pronunciación con soporte regex
- Perfiles reutilizables (voz, segmentación, audio)
- Procesamiento por lotes
- Unión de fragmentos con FFmpeg
- Metadatos ID3
- Logs de actividad

#### Fase 3 — Nivel pro

- Motores TTS cloud (Edge, OpenAI, Azure, Google)
- Capítulos embebidos en M4B
- Modo CLI / headless
- Audioapuntes (modos pregunta-respuesta y tarjetas sonoras)
- Caché inteligente de síntesis
- Comparador de voces
- Piper TTS offline

---

### 21.19. Principio de diseño central

> No diseñes "unidor de EPUB con botón de voz"; diseña un **motor de transformación EPUB → audio** con módulos intercambiables.

Eso permite crecer hacia:

- PDF → audio
- DOCX → audio
- Apuntes → audio
- Audiolibros por capítulos
- Podcasts automáticos
- Resúmenes leídos

