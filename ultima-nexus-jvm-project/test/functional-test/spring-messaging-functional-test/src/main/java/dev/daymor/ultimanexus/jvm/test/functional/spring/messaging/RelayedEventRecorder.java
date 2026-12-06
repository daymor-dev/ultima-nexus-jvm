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

package dev.daymor.ultimanexus.jvm.test.functional.spring.messaging;

import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.jspecify.annotations.Nullable;
import org.springframework.context.event.EventListener;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;

/**
 * Records every entity event the application publishes, so a functional test can
 * assert what a store-free messaging entity relayed for each inbound command.
 *
 * <p>
 * A store-free {@code @ExposeMessaging(direction = "BOTH")} entity persists
 * nothing: its output adapter turns each write into a {@code Created} /
 * {@code Updated} / {@code Deleted} event published through the
 * {@code EventPublisherPort}. There is no row to read back, so the published
 * event is the only observable outcome. The recorder listens on
 * {@link EntityEvent} with a plain {@link EventListener}, not an after-commit
 * one: a store-free write commits nothing, so the event is recorded the moment
 * it is published, and a duplicate publication is counted whether or not a
 * transaction happens to surround the write. Events queue in arrival order, so a suite can await the one it asks about
 * and then check nothing else of that type followed.
 * </p>
 *
 * {@snippet :
 * recorder.clear();
 * sendMessage(EventType.CREATED, "Save", "", getSavePayload());
 * EntityEvent<?> relayed = recorder.awaitNext(EventType.CREATED, Duration.ofSeconds(15));
 * assert relayed != null && recorder.pending(EventType.CREATED) == 0L;
 * }
 *
 * @author Malcolm Rozé
 * @see    RelayEventRecorderTestConfig
 * @since  0.9.0
 */
public class RelayedEventRecorder {

    /** The events received so far, in arrival order. */
    private final BlockingQueue<EntityEvent<?>> received = new LinkedBlockingQueue<>();

    /**
     * Records a published entity event.
     *
     * @param event the published entity event
     */
    @EventListener
    public void onEntityEvent(final EntityEvent<?> event) {

        received.add(event);
    }

    /**
     * Waits up to {@code timeout} for the next event of {@code expected},
     * discarding any event of another type that arrives first, and returns it —
     * or {@code null} when none arrives in time.
     *
     * @param  expected             the lifecycle type to wait for
     * @param  timeout              the maximum total time to wait
     * @return                      the first matching event, or {@code null} on
     *                              timeout
     * @throws InterruptedException if the wait is interrupted
     */
    public @Nullable EntityEvent<?> awaitNext(final EventType expected, final Duration timeout)
        throws InterruptedException {

        final long deadline = System.nanoTime() + timeout.toNanos();
        @Nullable
        EntityEvent<?> match = null;
        boolean waiting = true;

        while (match == null && waiting) {

            final @Nullable EntityEvent<?> next = received.poll(deadline - System.nanoTime(), TimeUnit.NANOSECONDS);

            if (next == null) {

                waiting = false;
            } else if (next.type() == expected) {

                match = next;
            }
        }
        return match;
    }

    /**
     * Counts the queued events of {@code type} not yet consumed by
     * {@link #awaitNext(EventType, Duration)} — how many more times the
     * application published that change.
     *
     * @param  type the lifecycle type to count
     * @return      the number of queued events of that type
     */
    public long pending(final EventType type) {

        return received.stream().filter(event -> event.type() == type).count();
    }

    /**
     * Clears the recorded events, so a test observes only the events of its own
     * command.
     */
    public void clear() {

        received.clear();
    }
}
