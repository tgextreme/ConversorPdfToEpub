# ConversorPdfToEpub

Aplicación de escritorio para Windows que convierte documentos a formato **EPUB 3** de forma completamente local, sin conexión a internet. Además de PDF, acepta HTML, Markdown, DOCX, ODT y TXT, e incluye un módulo de exportación de audio TTS (Text-to-Speech).

---

## Características

| Categoría | Detalle |
|---|---|
| **Formatos de entrada** | PDF, HTML/HTM/XHTML, Markdown, DOCX, ODT/OTT, TXT |
| **Salida** | EPUB 3.4 válido (EPUBCheck) con tabla de contenidos |
| **OCR** | Soporte opcional vía Tesseract para PDFs escaneados |
| **Audio TTS** | Exportación de segmentos de voz (SAPI / Windows) a WAV, MP3, OGG |
| **Previsualización** | Editor previo a la exportación con árbol de capítulos |
| **Portátil o instalable** | Distribuible como `.exe` (Inno Setup) o `.zip` portable |
| **Sin Java externo** | JRE 21 empaquetado |

---

## Requisitos para compilar

- Java 21 JDK
- Maven 3.8+
- (Opcional) Tesseract instalado para pruebas OCR

---

## Compilar y ejecutar

```bash
# Compilar
mvn compile

# Ejecutar todos los tests
mvn test

# Generar JAR ejecutable
mvn package

# Ejecutar la aplicación
java -jar target/conversor-pdf-epub.jar
```

En Windows también se puede lanzar directamente con el launcher incluido en el paquete portable:

```
installer/build/ConversorPdfToEpub.bat
```

---

## Tests

El proyecto usa **JUnit 4**. Hay 262 tests repartidos entre:

| Paquete de test | Clases cubiertas |
|---|---|
| `domain.model` | `BookProject`, `BookMetadata`, `Chapter`, `ContentBlock`, `HeaderFooterPattern`, `TextSegment`, `SegmentationProfile`, `AudioProfile`, `VoiceProfile` |
| `domain.analyzer` | `DocumentStructureAnalyzer`, `HeaderFooterAnalyzer` |
| `domain.segmentation` | `SegmentationEngine`, `SegmentationUtils` |
| `infrastructure.epub` | `XhtmlChapterGenerator`, `PackageDocumentGenerator`, `NavigationDocumentGenerator` |
| `infrastructure.importer` | `ImporterUtils`, `HtmlImporter`, `MarkdownImporter`, `TxtImporter`, `DocxImporter`, `OdtImporter` |
| `application` | `ConversionPipelineService`, `HeuristicProcessor` |

```
Tests run: 262, Failures: 0, Errors: 0, Skipped: 0
```

---

## Arquitectura

La aplicación sigue una **arquitectura en capas** sin dependencias de framework ni inyección de dependencias externa.

```
┌─────────────────────────────────┐
│         UI (Swing)              │  MainFrame · panels · dialogs
├─────────────────────────────────┤
│     Aplicación / Casos de uso   │  ConversionPipelineService · HeuristicProcessor · JobManager
├─────────────────────────────────┤
│          Dominio                │  model · analyzer · segmentation
├─────────────────────────────────┤
│       Infraestructura           │  pdf · epub · importer · tts · ocr
└─────────────────────────────────┘
```

### Modelo intermedio

La conversión nunca es directa. Siempre pasa por un modelo estructurado en memoria:

```
BookProject
├── BookMetadata          (título, autor, idioma, ISBN, portada…)
├── Chapter[]
│   ├── id / title
│   └── ContentBlock[]    (HEADING_1/2/3, PARAGRAPH, QUOTE, LIST,
│                          IMAGE, TABLE, PAGE_BREAK, FOOTNOTE)
└── ValidationReport
```

Esto desacopla la extracción de la exportación y permite reanalizar sin recargar el documento.

---

## Estructura de paquetes

```
src/main/java/tomas/gonzalez/ConversorPdfToEpub/
│
├── App.java                          Punto de entrada
│
├── application/
│   ├── ConversionPipelineService     Orquesta el flujo completo
│   ├── HeuristicProcessor            Detección de patrones de cabeceras/pies
│   └── job/
│       ├── JobManager                Cola de tareas asíncronas
│       ├── JobStatus                 Estado de cada tarea
│       └── SynthesizeSegmentJob      Tarea de síntesis TTS
│
├── domain/
│   ├── model/
│   │   ├── BookProject               Raíz del modelo de dominio
│   │   ├── BookMetadata              Metadatos del libro
│   │   ├── Chapter                   Capítulo con sus bloques
│   │   ├── ContentBlock              Bloque de contenido tipado
│   │   ├── ContentBlockType          Enum de tipos de bloque
│   │   ├── AppSettings               Configuración persistida
│   │   ├── ImportOptions             Opciones de importación PDF
│   │   ├── HeuristicOptions          Opciones del análisis heurístico
│   │   ├── HeaderFooterPattern       Patrón de cabecera/pie detectado
│   │   ├── PageSection               Sección de página (header/body/footer)
│   │   ├── PatternPosition           Posición de un patrón en el texto
│   │   ├── TextSegment               Segmento de audio TTS
│   │   ├── SegmentType               Enum de tipos de segmento (CHAPTER, SECTION…)
│   │   ├── SegmentationProfile       Perfil de segmentación (BY_CHAPTER, HYBRID…)
│   │   ├── SplitMode                 Enum de modos de corte
│   │   ├── AudioProfile              Perfil de exportación de audio
│   │   ├── AudioOutputFormat         Enum de formatos (WAV, MP3, OGG)
│   │   └── VoiceProfile              Perfil de voz TTS
│   │
│   ├── analyzer/
│   │   ├── DocumentStructureAnalyzer Reconstruye capítulos y bloques desde el texto plano
│   │   └── HeaderFooterAnalyzer      Detecta y elimina cabeceras/pies repetidos
│   │
│   └── segmentation/
│       ├── SegmentationEngine        Orquestador: selecciona estrategia y segmenta
│       ├── SegmentationStrategy      Interfaz de estrategia
│       ├── ByChapterStrategy         1 segmento por capítulo
│       ├── ByCharacterCountStrategy  Corte por límite de caracteres
│       ├── HybridSegmentationStrategy Capítulo si cabe; corte si no
│       └── SegmentationUtils         Utilidades (package-private)
│
└── infrastructure/
    ├── pdf/
    │   └── PdfImportService          Extracción de texto e imágenes con PDFBox
    │
    ├── importer/
    │   ├── DocumentImporter          Interfaz de importador
    │   ├── HtmlImporter              HTML/HTM/XHTML → BookProject
    │   ├── MarkdownImporter          Markdown (con YAML front matter) → BookProject
    │   ├── DocxImporter              DOCX → BookProject
    │   ├── OdtImporter               ODT/OTT → BookProject
    │   ├── TxtImporter               TXT plano (heurístico) → BookProject
    │   └── ImporterUtils             Helpers compartidos (package-private)
    │
    ├── epub/
    │   ├── EpubBuilder               Coordina la generación del EPUB
    │   ├── EpubZipPackager           Empaqueta el ZIP según la spec EPUB 3
    │   ├── XhtmlChapterGenerator     Genera los xhtml de cada capítulo
    │   ├── PackageDocumentGenerator  Genera content.opf
    │   └── NavigationDocumentGenerator Genera nav.xhtml (TOC)
    │
    ├── ocr/
    │   └── TesseractOcrService       OCR de páginas escaneadas via Tesseract
    │
    └── tts/
        ├── TtsEngine                 Interfaz del motor TTS
        ├── WindowsSapiTtsEngine      Implementación SAPI (Windows)
        ├── FfmpegAudioAdapter        Post-proceso con FFmpeg (normalización, silencio)
        └── AudioArtifact             Artefacto de salida de una síntesis
```

---

## UI — Paneles principales

| Panel | Responsabilidad |
|---|---|
| `MainFrame` | Ventana principal, barra de menú, pestañas |
| `BookTreePanel` | Árbol de capítulos y bloques |
| `PreviewPanel` | Previsualización del contenido antes de exportar |
| `MetadataPanel` | Edición de metadatos (título, autor, idioma…) |
| `HeaderFooterPanel` | Revisión y eliminación de cabeceras/pies |
| `SegmentationPanel` | Configuración del perfil de segmentación TTS |
| `VoiceProfilePanel` | Configuración de la voz TTS |
| `AudioExportPanel` | Selección del perfil de audio y exportación |
| `LogPanel` | Consola de log en tiempo real |
| `SettingsDialog` | Configuración global de la aplicación |

---

## Tecnologías

| Biblioteca | Versión | Uso |
|---|---|---|
| Java | 21 | Lenguaje |
| Apache PDFBox | 3.0.3 | Extracción de texto/imágenes de PDF |
| jsoup | 1.18.1 | Construcción y limpieza de XHTML |
| Jackson Databind | 2.17.2 | Serialización JSON del proyecto |
| FlatLaf | 3.4.1 | Look & Feel moderno para Swing |
| SLF4J + Logback | 2.0.13 / 1.5.6 | Logging |
| JUnit | 4.13.2 | Tests unitarios |
| Tesseract | — | OCR (incluido en el paquete) |
| Inno Setup | — | Generación del instalador `.exe` |

---

## Distribución

El script `create_installer.py` automatiza el proceso de empaquetado:

1. Compila con Maven (`mvn package`)
2. Descarga el JRE 21 si no está en caché (`installer/jdk-cache/`)
3. Copia el JRE, el JAR y los recursos de Tesseract al directorio `build/`
4. Genera el portable `.zip` y el instalador `.exe` (con Inno Setup)

```bash
python create_installer.py
```

Los artefactos finales quedan en `installer/output/`.

---

## Licencia

Distribuido bajo los términos descritos en [LICENSE.txt](LICENSE.txt).

---

*Desarrollado por Tomás González*
