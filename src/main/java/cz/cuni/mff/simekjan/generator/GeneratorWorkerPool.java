package cz.cuni.mff.simekjan.generator;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

/**
 * Shared worker pool that runs generation tasks concurrently, up to its capacity.
 */
@Component
public class GeneratorWorkerPool {

    private final ExecutorService executor;

    public GeneratorWorkerPool(@Value("${generator.pool-size:0}") int poolSize) {
        int size = poolSize > 0 ? poolSize : Runtime.getRuntime().availableProcessors();
        this.executor = Executors.newFixedThreadPool(size);
    }

    /**
     * Submits all tasks together and waits for all of them. On the first failure the remaining tasks
     * are cancelled and the failure is rethrown.
     */
    public void runAll(List<Runnable> tasks) {
        List<Future<?>> futures = new ArrayList<>(tasks.size());
        for (Runnable task : tasks) {
            futures.add(executor.submit(task));
        }
        try {
            for (Future<?> future : futures) {
                future.get();
            }
        } catch (InterruptedException e) {
            cancel(futures);
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Generation was interrupted", e);
        } catch (ExecutionException e) {
            cancel(futures);
            Throwable cause = e.getCause();
            if (cause instanceof RuntimeException runtimeException) {
                throw runtimeException;
            }
            if (cause instanceof Error error) {
                throw error;
            }
            throw new IllegalStateException("Generation failed", cause);
        }
    }

    private static void cancel(List<Future<?>> futures) {
        futures.forEach(future -> future.cancel(true));
    }

    @PreDestroy
    void shutdown() {
        executor.shutdownNow();
    }
}
