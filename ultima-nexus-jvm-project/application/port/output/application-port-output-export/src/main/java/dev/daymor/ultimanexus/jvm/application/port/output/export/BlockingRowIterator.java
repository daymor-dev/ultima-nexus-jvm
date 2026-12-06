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

import java.util.Iterator;
import java.util.NoSuchElementException;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Flow;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.jspecify.annotations.Nullable;

/**
 * Presents a publisher of rows as the blocking {@link Iterator} a
 * stream-writing renderer consumes.
 *
 * <p>
 * The renderer pulls rows one at a time; this iterator blocks on each pull
 * until the publisher emits, and requests one more row each time one is
 * consumed. Demand therefore matches consumption exactly: the read side runs
 * only as far ahead as the renderer, so neither the result set nor a queue of
 * rows accumulates.
 * </p>
 *
 * <p>
 * The bounded handover queue is what makes that true. It holds a single row,
 * so a fast publisher cannot outrun a slow renderer.
 * </p>
 *
 * {@snippet :
 * BlockingRowIterator rows = new BlockingRowIterator();
 *
 * publisher.subscribe(rows);
 * exportPort.write(columns, rows, out);
 * }
 *
 * @author Malcolm Rozé
 * @see    BlockingReactiveExportPort
 * @since  0.9.0
 */
@SuppressFBWarnings(value = {
    "RV_RETURN_VALUE_IGNORED_BAD_PRACTICE", "THROWS_METHOD_THROWS_RUNTIMEEXCEPTION"
},
    justification = "The final offer is best-effort — the render thread is already advancing when it fails. "
        + "rethrowFailure deliberately rethrows the source's own unchecked failure, so a renderer sees the "
        + "cause rather than a wrapper.")
public final class BlockingRowIterator implements Flow.Subscriber<ExportRow>, Iterator<ExportRow>, AutoCloseable {

    /** Marks the end of the stream in the handover queue. */
    private static final Object END = new Object();

    /** Hands one row at a time from the publisher to the renderer. */
    private final BlockingQueue<Object> handover = new ArrayBlockingQueue<>(1);

    /** The subscription rows are requested through. */
    private final AtomicReference<Flow.Subscription> subscription = new AtomicReference<>();

    /** The failure that ended the stream, or {@code null}. */
    private final AtomicReference<Throwable> failure = new AtomicReference<>();

    /**
     * The row {@link #hasNext()} has taken but {@link #next()} has not
     * returned. Confined to the render thread — only that thread iterates —
     * so it needs no memory barrier of its own; the handover queue publishes
     * every row safely across the publisher/render boundary.
     */
    private final AtomicReference<@Nullable ExportRow> pending = new AtomicReference<>();

    /**
     * Whether the end of the stream has been reached. Confined to the render
     * thread for the same reason as {@link #pending}.
     */
    private final AtomicBoolean finished = new AtomicBoolean();

    @Override
    public void onSubscribe(final Flow.Subscription rowSubscription) {

        subscription.set(rowSubscription);
        rowSubscription.request(1);
    }

    @Override
    public void onNext(final ExportRow row) {

        put(row);
    }

    @Override
    public void onError(final Throwable throwable) {

        failure.compareAndSet(null, throwable);
        put(END);
    }

    @Override
    public void onComplete() {

        put(END);
    }

    @Override
    public boolean hasNext() {

        if (pending.get() == null && !finished.get()) {

            awaitNext();
        }
        return pending.get() != null;
    }

    private void awaitNext() {

        final Object taken = take();

        if (taken == END) {

            finished.set(true);
            rethrowFailure();
            return;
        }
        pending.set((ExportRow) taken);
    }

    @Override
    public ExportRow next() {

        if (!hasNext()) {

            throw new NoSuchElementException("No further export rows are available.");
        }
        final ExportRow row = pending.getAndSet(null);
        requestOneMore();
        return row;
    }

    /**
     * Ends the stream early, so a renderer that fails mid-document releases
     * the publisher instead of leaving it blocked on a full queue.
     *
     * @param cause the failure that ended the render.
     */
    public void abort(final Throwable cause) {

        failure.compareAndSet(null, cause);
        cancel();

        // A full queue already holds a row the render thread will take, and the
        // cancelled subscription sends nothing more, so the render either ends
        // on that row or takes this marker. Both paths terminate.
        if (!handover.offer(END) && handover.poll() != null) {

            // Best-effort: if the render thread took the freed slot first, it is
            // already advancing and will observe the cancelled subscription.
            handover.offer(END);
        }
    }

    @Override
    public void close() {

        cancel();
    }

    private void cancel() {

        final Flow.Subscription current = subscription.getAndSet(null);

        if (current != null) {

            current.cancel();
        }
    }

    private void requestOneMore() {

        final Flow.Subscription current = subscription.get();

        if (current != null) {

            current.request(1);
        }
    }

    private void put(final Object item) {

        try {

            handover.put(item);
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
        }
    }

    private Object take() {

        try {

            return handover.take();
        } catch (final InterruptedException interrupted) {

            Thread.currentThread().interrupt();
            return END;
        }
    }

    private void rethrowFailure() {

        final Throwable cause = failure.get();

        if (cause instanceof final RuntimeException runtime) {

            throw runtime;
        }

        if (cause != null) {

            throw new IllegalStateException("The export row source failed.", cause);
        }
    }
}
