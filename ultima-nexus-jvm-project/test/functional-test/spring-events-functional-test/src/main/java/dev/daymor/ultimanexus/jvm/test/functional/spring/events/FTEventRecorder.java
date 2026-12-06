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

package dev.daymor.ultimanexus.jvm.test.functional.spring.events;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.Nullable;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Records the {@code AFTER_COMMIT} {@code @Events} deliveries of any entity, so a
 * functional test can assert the publish-after-commit contract without a
 * hand-written per-entity listener.
 *
 * <p>
 * Listening on {@code EntityEvent<?>} catches every generated lifecycle event
 * ({@code CREATED} / {@code UPDATED} / {@code DELETED}) uniformly, regardless of
 * entity type. Binding to {@link TransactionPhase#AFTER_COMMIT} means a recorded
 * event proves the change committed. Events arrive on an internal queue so the
 * suite can {@link #awaitNext(long, TimeUnit)} the next delivery — an
 * {@code @Events(async = true)} entity delivers to the application's own consumer
 * off-thread, but this recorder always runs in the after-commit phase and records
 * the same event either way.
 * </p>
 *
 * {@snippet :
 * recorder.clear();
 * // ... perform a create ...
 * EventType type = recorder.awaitNext(2, TimeUnit.SECONDS);
 * assert type == EventType.CREATED;
 * }
 *
 * @author Malcolm Rozé
 * @see    EntityEvent
 * @since  0.9.0
 */
public class FTEventRecorder {

    /** The event types received after commit, in arrival order. */
    private final BlockingQueue<EventType> received = new LinkedBlockingQueue<>();

    /**
     * Records a delivered event's lifecycle type.
     *
     * @param event the delivered entity event
     */
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onEntityEvent(final EntityEvent<?> event) {

        received.add(event.type());
    }

    /**
     * Waits up to the given timeout for the next event and returns its type, or
     * {@code null} when none arrives in time.
     *
     * @param  timeout              the maximum time to wait
     * @param  unit                 the time unit of {@code timeout}
     * @return                      the next event type, or {@code null} on timeout
     * @throws InterruptedException if the wait is interrupted
     */
    public @Nullable EventType awaitNext(final long timeout, final TimeUnit unit) throws InterruptedException {

        return received.poll(timeout, unit);
    }

    /**
     * Waits up to the given timeout for the next event of {@code expected},
     * discarding any other event that arrives first, and returns it — or
     * {@code null} when none arrives in time.
     *
     * <p>
     * One write does not always publish exactly one event. An entity that also
     * carries a state machine publishes an event per committed transition too,
     * so a create that lands the entity in its initial state emits its lifecycle
     * event <em>and</em> a transition event, in an order the test cannot rely on.
     * A lifecycle assertion means "this write published a CREATED", not "the very
     * next event on the wire was CREATED", so it must skip past the events it is
     * not asking about rather than fail on the first one that does not match.
     * </p>
     *
     * @param  expected             the lifecycle event type to wait for
     * @param  timeout              the maximum total time to wait
     * @param  unit                 the time unit of {@code timeout}
     * @return                      {@code expected} once it arrives, else {@code null}
     * @throws InterruptedException if the wait is interrupted
     */
    public @Nullable EventType awaitNext(final EventType expected, final long timeout, final TimeUnit unit)
        throws InterruptedException {

        final long deadline = System.nanoTime() + unit.toNanos(timeout);

        while (System.nanoTime() < deadline) {

            final EventType next = received.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);

            if (next == null) {

                return null;
            }

            if (next == expected) {

                return next;
            }
        }
        return null;
    }

    /**
     * Clears the recorded events, so a test can isolate the events of one action.
     */
    public void clear() {

        received.clear();
    }
}
