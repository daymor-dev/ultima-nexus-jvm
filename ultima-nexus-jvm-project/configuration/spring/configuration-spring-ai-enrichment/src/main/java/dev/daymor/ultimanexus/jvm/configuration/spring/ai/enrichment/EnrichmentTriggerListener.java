/*
 * Copyright (C) 2026 daymor.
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

package dev.daymor.ultimanexus.jvm.configuration.spring.ai.enrichment;

import java.util.List;
import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.event.TransactionalEventListener;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentRequestException;
import dev.daymor.ultimanexus.jvm.application.contract.enrichment.EnrichmentTrigger;
import dev.daymor.ultimanexus.jvm.application.contract.event.EntityEvent;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantPropagation;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentEngine;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.job.JobTenants;

/**
 * Enqueues the enrichment of a row when a generated service has created or changed it, for every declared
 * {@link EnrichmentTrigger}.
 *
 * <p>
 * It listens to the entity events after the write commits ({@code AFTER_COMMIT}), so a rolled-back row is never
 * enqueued, on the servlet stack (a thread-bound transaction) and on the reactive stack (the reactive transaction the
 * generated service publishes the event with) alike; an event published with no transaction is handled at once. The
 * enqueue runs in a transaction of its own, after the publisher's has ended, so it never delays or fails the write. A
 * failure to enqueue is logged and left to the sweep: the row still lacks its value, so the next sweep finds it. This
 * is why no outbox is needed: the pending row is itself the durable record of the work.
 * </p>
 *
 * <p>
 * The row is queued under the tenant that wrote it: the tenant bound when the event is handled is carried into the
 * enqueue, whichever thread the enqueue then runs on, so the batch reads and writes that tenant's rows only.
 * </p>
 *
 * {@snippet :
 *
 * EnrichmentTriggerListener listener = new EnrichmentTriggerListener(engine,
 *     List.of(EnrichmentTrigger.onCreate("track-tags", Track.class, Track::id)), JobTenants.of(tenantContext));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class EnrichmentTriggerListener {

    /** Reports what could not be queued. */
    private static final Logger LOG = LoggerFactory.getLogger(EnrichmentTriggerListener.class);

    /** The engine that queues the rows. */
    private final EnrichmentEngine engine;

    /** The declared triggers. */
    private final List<EnrichmentTrigger<?>> triggers;

    /** Reads the tenant that wrote the row. */
    private final JobTenants tenants;

    /**
     * Creates the listener.
     *
     * @param enrichmentEngine the engine.
     * @param declared         the declared triggers; each names a source of the engine.
     * @param writers          reads the tenant that wrote the row.
     */
    public EnrichmentTriggerListener(
        final EnrichmentEngine enrichmentEngine, final List<EnrichmentTrigger<?>> declared, final JobTenants writers) {

        this.engine = Objects.requireNonNull(enrichmentEngine, "engine");
        this.triggers = List.copyOf(declared);
        this.tenants = Objects.requireNonNull(writers, "writers");

        for (final EnrichmentTrigger<?> trigger: triggers) {

            if (engine.definition(trigger.source()).isEmpty()) {

                throw new IllegalStateException(
                    "An enrichment trigger names the source " + trigger.source() + ", which no EnrichmentSource has.");
            }
        }
    }

    /**
     * Enqueues the row of a committed entity change for every trigger that reacts to it.
     *
     * {@snippet :
     *
     * Mono<Void> done = listener.onEntityEvent(new TrackCreatedEvent(track));
     * }
     *
     * @param  event the entity event.
     * @return       a publisher completing once every matching row is offered to the job queue; it never fails, and
     *               Spring subscribes to it.
     */
    @TransactionalEventListener(fallbackExecution = true)
    public Mono<Void> onEntityEvent(final EntityEvent<?> event) {

        final String writer = tenants.current();

        return Flux.fromIterable(triggers)
            .concatMap(trigger -> trigger.idFor(event).map(id -> enqueue(trigger.source(), id)).orElseGet(Mono::empty))
            .then()
            .contextWrite(context -> {

                if (writer == null || context.hasKey(TenantPropagation.CONTEXT_KEY)) {

                    return context;
                }
                return context.put(TenantPropagation.CONTEXT_KEY, writer);
            });
    }

    private Mono<Void> enqueue(final String source, final String id) {

        return engine.enqueue(source, List.of(id)).then().onErrorResume((final Throwable failure) -> {

            if (failure instanceof final EnrichmentRequestException refused
                && refused.reason() == EnrichmentRequestException.Reason.UNKNOWN_ID) {

                LOG.debug("The row {} of enrichment source {} no longer exists; nothing was queued.", id, source);
            } else if (LOG.isWarnEnabled()) {

                LOG.warn("The enrichment of row {} of source {} could not be queued; the next sweep picks it up.", id,
                    source, failure);
            }
            return Mono.empty();
        });
    }
}
