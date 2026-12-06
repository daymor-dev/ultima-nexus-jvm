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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook.r2dbc;

import java.util.Objects;

import org.springframework.scheduling.annotation.Scheduled;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.webhook.ReactiveWebhookDeliveryPipeline;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

/**
 * Attempts the deliveries that have come due, on a fixed schedule, without
 * blocking.
 *
 * <p>
 * The reactive peer of the blocking drain. Delivery is driven by a poll
 * rather than by the event that raised it, so a retry has something to run
 * it: an endpoint that failed an hour ago has no in-flight request left to
 * resume from, only a row that has become due again.
 * </p>
 *
 * <p>
 * The poll returns the drain as a {@link Mono}, which Spring subscribes to on
 * each tick and waits on before scheduling the next one, so passes never
 * overlap and no thread is held while the batch is in flight. Spring calls a
 * reactive {@code @Scheduled} method once and re-subscribes to the publisher
 * it returned, so the drain is deferred: every tick starts a new pass that
 * reads the clock then, rather than replaying the pass built at startup. Running on
 * several instances is safe — the store claims due rows with
 * {@code SKIP LOCKED}, so each pass takes a disjoint set.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.webhook.poll-interval=PT5S
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveWebhookDeliveryPipeline
 * @since  0.9.0
 */
public final class ScheduledReactiveWebhookDrain {

    /** Attempts the deliveries that are due. */
    private final ReactiveWebhookDeliveryPipeline pipeline;

    /** How many deliveries one pass attempts. */
    private final int batchSize;

    /**
     * Creates a drain over the reactive delivery pipeline.
     *
     * @param pipeline  attempts the due deliveries.
     * @param batchSize how many to attempt per pass.
     */
    public ScheduledReactiveWebhookDrain(final ReactiveWebhookDeliveryPipeline pipeline, final int batchSize) {

        this.pipeline = Objects.requireNonNull(pipeline, "pipeline");
        this.batchSize = batchSize;
    }

    /**
     * Attempts one batch of due deliveries.
     *
     * {@snippet :
     *
     * Mono<Void> pass = drain.poll();
     * }
     *
     * @return a {@link Mono} completing once the batch has been attempted.
     */
    @Scheduled(fixedDelayString = "${ultima-nexus.webhook.poll-interval:PT5S}")
    public Mono<Void> poll() {

        return Mono.defer(() -> ReactorFlow.toMono(pipeline.drain(batchSize))).then();
    }
}
