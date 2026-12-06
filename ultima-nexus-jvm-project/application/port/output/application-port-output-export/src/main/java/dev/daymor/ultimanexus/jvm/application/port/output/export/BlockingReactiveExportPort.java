/*
 * Copyright (C) 2025 daymor.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.daymor.ultimanexus.jvm.application.port.output.export;

import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

import dev.daymor.ultimanexus.jvm.annotation.ExportFormat;

/**
 * Presents a blocking {@link ExportPort} as a {@link ReactiveExportPort}.
 *
 * <p>
 * A document format whose library writes into an {@link java.io.OutputStream}
 * — a streaming workbook, a paginated PDF — cannot emit chunks on its own.
 * This adapter runs such a renderer on the supplied executor, writing into a
 * pipe whose read end is drained into the returned publisher, so the document
 * streams to the caller while it is still being produced and is never held
 * whole in memory.
 * </p>
 *
 * <p>
 * The renderer blocks while the pipe is full, so a slow consumer stops the
 * renderer rather than filling a buffer. Give it a virtual-thread executor:
 * the blocked thread costs almost nothing and never occupies an event-loop
 * thread.
 * </p>
 *
 * <p>
 * The rows are drained from their publisher into the blocking renderer, so
 * this adapter buffers rows in the pipe rather than in a list. A format that
 * can emit chunks natively — CSV — should implement
 * {@link ReactiveExportPort} directly instead, since a native implementation
 * needs no extra thread.
 * </p>
 *
 * {@snippet :
 *
 * ReactiveExportPort reactive
 *     = new BlockingReactiveExportPort(excelExportPort, Executors.newVirtualThreadPerTaskExecutor());
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveExportPort
 * @since  0.9.0
 */
// A broad catch is deliberate on both render paths: an unreported failure would leave the subscriber
// waiting on a stream that will never complete, which is worse than surfacing an unexpected error.
// Each drained chunk is necessarily a fresh array — the shared read buffer is overwritten on the next
// read, so handing it to a subscriber would corrupt an already-emitted chunk.
@SuppressWarnings({
    "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException", "PMD.AvoidInstantiatingObjectsInLoops"
})
public final class BlockingReactiveExportPort implements ReactiveExportPort {

    /** The size of one emitted chunk, in bytes. */
    private static final int CHUNK_SIZE = 8192;

    /** The blocking renderer this adapter drives. */
    private final ExportPort delegate;

    /** Runs the blocking render off the subscriber's thread. */
    private final Executor executor;

    /**
     * Creates an adapter over a blocking renderer.
     *
     * @param exportPort     the blocking renderer to drive.
     * @param renderExecutor runs the render; a virtual-thread executor is
     *                       the intended choice, because the render thread
     *                       blocks whenever the consumer is slower than the
     *                       renderer.
     */
    public BlockingReactiveExportPort(final ExportPort exportPort, final Executor renderExecutor) {

        this.delegate = Objects.requireNonNull(exportPort, "exportPort");
        this.executor = Objects.requireNonNull(renderExecutor, "renderExecutor");
    }

    @Override
    public ExportFormat format() {

        return delegate.format();
    }

    @Override
    public String contentType() {

        return delegate.contentType();
    }

    @Override
    public String fileExtension() {

        return delegate.fileExtension();
    }

    @Override
    public Flow.Publisher<byte[]> write(final List<ExportColumn> columns, final Flow.Publisher<ExportRow> rows) {

        final List<ExportColumn> resolved = List.copyOf(columns);
        return subscriber -> {

            // Subscribe to the rows on this thread, before the render is
            // handed to the executor: a hot source that has already finished
            // emitting would drop every row to a subscriber that arrives late.
            final BlockingRowIterator iterator = new BlockingRowIterator();
            rows.subscribe(iterator);

            final SubmissionPublisher<byte[]> chunks = new SubmissionPublisher<>();
            chunks.subscribe(subscriber);
            executor.execute(() -> render(resolved, iterator, chunks));
        };
    }

    private void render(
        final List<ExportColumn> columns, final BlockingRowIterator rows, final SubmissionPublisher<byte[]> chunks) {

        try (PipedInputStream source = new PipedInputStream(CHUNK_SIZE); BlockingRowIterator iterator = rows) {

            startWriter(columns, iterator, source);
            drain(source, chunks);
            chunks.close();
            // A renderer failure must reach the subscriber as an error signal
            // rather than be lost on the render thread, leaving the consumer
            // waiting forever. IOException is what the port declares;
            // RuntimeException covers a renderer that fails on its own input.
        } catch (final IOException | RuntimeException failure) {

            chunks.closeExceptionally(failure);
        }
    }

    private void startWriter(
        final List<ExportColumn> columns, final BlockingRowIterator rows, final PipedInputStream source)
        throws IOException {

        final PipedOutputStream sink = new PipedOutputStream(source);

        executor.execute(() -> {

            try (PipedOutputStream out = sink) {

                delegate.write(columns, rows, out);
                // Same reason: the row publisher must be released rather than
                // left blocked when the renderer fails part-way through.
            } catch (final IOException | RuntimeException failure) {

                rows.abort(failure);
            }
        });
    }

    private static void drain(final PipedInputStream source, final SubmissionPublisher<byte[]> chunks)
        throws IOException {

        final byte[] buffer = new byte[CHUNK_SIZE];
        int read = source.read(buffer);

        while (read >= 0) {

            if (read > 0) {

                final byte[] chunk = new byte[read];
                System.arraycopy(buffer, 0, chunk, 0, read);
                chunks.submit(chunk);
            }
            read = source.read(buffer);
        }
    }
}
