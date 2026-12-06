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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async.OnEntityEvent;

/**
 * Hand-written consumer that records {@code Announcement} domain events
 * delivered off the request thread.
 *
 * <p>
 * The single {@link OnEntityEvent} meta-annotation supplies the whole
 * off-thread delivery setup — {@code @Async("ultimaNexusEventExecutor")}
 * composed with {@code @TransactionalEventListener(AFTER_COMMIT)} — so a
 * recorded delivery proves the write committed <em>and</em> the listener
 * ran on an executor thread, not the HTTP worker thread. The functional
 * test asserts both, awaiting each delivery through {@link #awaitNext}.
 * </p>
 *
 * {@snippet :
 * recorder.awaitNext(2, TimeUnit.SECONDS);
 * String thread = recorder.lastThreadName();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class AnnouncementEventRecorder {

    /** The event types received after commit, in arrival order. */
    private final List<EventType> receivedTypes = new CopyOnWriteArrayList<>();

    /** The executor thread names each event was delivered on. */
    private final List<String> threadNames = new CopyOnWriteArrayList<>();

    /** Counts down once per delivered event so the test can await it. */
    private final AtomicReference<CountDownLatch> latch = new AtomicReference<>(new CountDownLatch(1));

    /**
     * Records the type and delivery thread of each {@code Announcement}
     * event, off the request thread, after its transaction commits.
     *
     * @param event the published announcement event.
     */
    @OnEntityEvent
    public void onBulletinEvent(final EntityEvent<?> event) {

        if (event.entity() instanceof AnnouncementEntity) {

            receivedTypes.add(event.type());
            threadNames.add(Thread.currentThread().getName());
            latch.get().countDown();
        }
    }

    /**
     * Blocks until the next event is delivered or the timeout elapses.
     *
     * @param  timeout              the maximum time to wait.
     * @param  unit                 the unit of {@code timeout}.
     * @return                      {@code true} if an event arrived
     *                              before the timeout.
     * @throws InterruptedException if interrupted while waiting.
     */
    public boolean awaitNext(final long timeout, final TimeUnit unit) throws InterruptedException {

        return latch.get().await(timeout, unit);
    }

    /**
     * Returns the event types received so far, in arrival order.
     *
     * @return the recorded event types.
     */
    public List<EventType> received() {

        return List.copyOf(receivedTypes);
    }

    /**
     * Returns the name of the thread the most recent event was
     * delivered on, or {@code null} if none has arrived.
     *
     * @return the last delivery thread name, or {@code null}.
     */
    public @Nullable String lastThreadName() {

        if (threadNames.isEmpty()) {

            return null;
        }

        return threadNames.get(threadNames.size() - 1);
    }

    /**
     * Resets the recorder and arms a fresh latch for the next event.
     */
    public void reset() {

        receivedTypes.clear();
        threadNames.clear();
        latch.set(new CountDownLatch(1));
    }
}
