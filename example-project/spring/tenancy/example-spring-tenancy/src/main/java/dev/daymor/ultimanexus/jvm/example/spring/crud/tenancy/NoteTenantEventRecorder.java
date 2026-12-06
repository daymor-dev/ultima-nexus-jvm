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

package dev.daymor.ultimanexus.jvm.example.spring.crud.tenancy;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;

import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async.OnEntityEvent;

/**
 * Hand-written consumer that records the tenant resolved on the
 * asynchronous delivery thread of each {@code Note} domain event.
 *
 * <p>
 * The write that produced the event ran under a request tenant; the
 * event is delivered after commit on the framework's event executor, a
 * different thread. This recorder reads {@link TenantContext} on that
 * delivery thread, so a recorded non-null tenant proves the framework
 * restored the request's tenant onto the executor thread — without which
 * a tenant-scoped repository or cache lookup on a listener thread would
 * resolve the wrong tenant.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Component
public class NoteTenantEventRecorder {

    /** The tenant resolved on the delivery thread of the most recent event. */
    private final AtomicReference<@Nullable String> deliveredTenantRef = new AtomicReference<>();

    /** The name of the thread the most recent event was delivered on. */
    private final AtomicReference<@Nullable String> deliveryThreadRef = new AtomicReference<>();

    /** Counts down once per delivered event so the test can await it. */
    private final AtomicReference<CountDownLatch> latch = new AtomicReference<>(new CountDownLatch(1));

    /** The tenant context read on the delivery thread. */
    private final TenantContext tenantContext;

    /**
     * Creates the recorder over the framework tenant context.
     *
     * @param tenantContext the tenant context read on the delivery
     *                      thread.
     */
    public NoteTenantEventRecorder(final TenantContext tenantContext) {

        this.tenantContext = tenantContext;
    }

    /**
     * Records the tenant and delivery thread of each {@code Note} event,
     * off the request thread, after its transaction commits.
     *
     * @param event the published note event.
     */
    @OnEntityEvent
    public void onNoteEvent(final EntityEvent<?> event) {

        if (event.entity() instanceof NoteEntity) {

            deliveredTenantRef.set(tenantContext.getCurrentTenantId());
            deliveryThreadRef.set(Thread.currentThread().getName());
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
     * Returns the tenant resolved on the most recent event's delivery
     * thread, or {@code null} if none has arrived.
     *
     * @return the delivered tenant, or {@code null}.
     */
    public @Nullable String deliveredTenant() {

        return deliveredTenantRef.get();
    }

    /**
     * Returns the name of the thread the most recent event was delivered
     * on, or {@code null} if none has arrived.
     *
     * @return the last delivery thread name, or {@code null}.
     */
    public @Nullable String deliveryThread() {

        return deliveryThreadRef.get();
    }

    /**
     * Resets the recorder and arms a fresh latch for the next event.
     */
    public void reset() {

        deliveredTenantRef.set(null);
        deliveryThreadRef.set(null);
        latch.set(new CountDownLatch(1));
    }
}
