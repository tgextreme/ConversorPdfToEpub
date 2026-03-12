package tomas.gonzalez.ConversorPdfToEpub.application.job;

import tomas.gonzalez.ConversorPdfToEpub.domain.model.AudioProfile;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.TextSegment;
import tomas.gonzalez.ConversorPdfToEpub.domain.model.VoiceProfile;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts.AudioArtifact;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts.TtsEngine;
import tomas.gonzalez.ConversorPdfToEpub.infrastructure.tts.WindowsSapiTtsEngine;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

/**
 * Gestor de la cola de trabajos de síntesis de audio.
 *
 * Crea un pool de workers (por defecto 1 hilo para SAPI, que no es thread-safe con múltiples voces)
 * y procesa los jobs en orden secuencial. Notifica el progreso por callbacks en el hilo del worker
 * (el invocador debe usar SwingUtilities.invokeLater si actualiza la UI).
 */
public class JobManager {

    private final TtsEngine engine;
    private final ExecutorService executor;

    private final List<SynthesizeSegmentJob> queue = Collections.synchronizedList(new ArrayList<>());
    private volatile boolean running = false;

    /** Callback: (job, totalJobs) → para actualizar la UI con el progreso. */
    private BiConsumer<SynthesizeSegmentJob, Integer> onJobComplete;
    /** Callback invocado cuando todos los jobs han terminado. */
    private Consumer<List<AudioArtifact>> onAllComplete;

    public JobManager() {
        this(new WindowsSapiTtsEngine());
    }

    public JobManager(TtsEngine engine) {
        this.engine = engine;
        // 1 hilo secuencial: SAPI no es thread-safe y hay que respetarlo
        this.executor = Executors.newSingleThreadExecutor(r -> {
            Thread t = new Thread(r, "tts-worker");
            t.setDaemon(true);
            return t;
        });
    }

    /** Registra callbacks de progreso y finalización. */
    public void setCallbacks(BiConsumer<SynthesizeSegmentJob, Integer> onJobComplete,
                             Consumer<List<AudioArtifact>> onAllComplete) {
        this.onJobComplete = onJobComplete;
        this.onAllComplete = onAllComplete;
    }

    /**
     * Encola todos los segmentos para síntesis y empieza a procesarlos.
     *
     * @param segments  segmentos a sintetizar
     * @param voice     perfil de voz
     * @param audio     perfil de salida
     * @param outputDir directorio de salida
     */
    public void submitAll(List<TextSegment> segments, VoiceProfile voice,
                          AudioProfile audio, File outputDir) {
        if (running) throw new IllegalStateException("Ya hay una cola en proceso");
        queue.clear();
        for (TextSegment seg : segments) {
            queue.add(new SynthesizeSegmentJob(seg, voice, audio, outputDir));
        }
        running = true;
        int total = queue.size();

        executor.submit(() -> {
            List<AudioArtifact> results = new ArrayList<>();
            for (SynthesizeSegmentJob job : queue) {
                if (job.getStatus() == JobStatus.CANCELLED) continue;
                job.execute(engine);
                if (job.getResult() != null) results.add(job.getResult());
                if (onJobComplete != null) onJobComplete.accept(job, total);
            }
            running = false;
            if (onAllComplete != null) onAllComplete.accept(results);
        });
    }

    /** Cancela los jobs pendientes (los que ya están RUNNING no se interrumpen). */
    public void cancelPending() {
        queue.forEach(j -> {
            if (j.getStatus() == JobStatus.PENDING) j.cancel();
        });
    }

    /** Devuelve una vista de la cola actual (inmutable). */
    public List<SynthesizeSegmentJob> getQueue() {
        return List.copyOf(queue);
    }

    public boolean isRunning() { return running; }

    public String getEngineName() { return engine.getEngineName(); }

    /** Libera el executor. Llamar al cerrar la aplicación. */
    public void shutdown() {
        executor.shutdownNow();
    }
}
