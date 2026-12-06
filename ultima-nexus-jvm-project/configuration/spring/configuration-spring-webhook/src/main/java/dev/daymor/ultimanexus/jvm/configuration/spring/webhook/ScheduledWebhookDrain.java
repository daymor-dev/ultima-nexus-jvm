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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook;

import org.springframework.scheduling.annotation.Scheduled;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.SystemWorkScope;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook.WebhookDeliveryPipeline;

/**
 * Attempts the deliveries that have come due, on a fixed schedule.
 *
 * <p>
 * Delivery is driven by a poll rather than by the event that raised it, so a
 * retry has something to run it: an endpoint that failed an hour ago has no
 * in-flight request left to resume from, only a row that has become due
 * again.
 * </p>
 *
 * <p>
 * Running on several instances is safe — the store claims due rows with
 * {@code SKIP LOCKED}, so each pass takes a disjoint set and no delivery is
 * sent twice by two workers.
 * </p>
 *
 * <p>
 * The delivery rows belong to no tenant, so each pass runs inside the
 * {@link SystemWorkScope}: under a JPA tenancy runtime the transactions the
 * delivery store begins open their Hibernate session with no tenant bound.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.webhook.poll-interval=PT5S
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDeliveryPipeline
 * @since  0.9.0
 */
public final class ScheduledWebhookDrain {

    /** Attempts the deliveries that are due. */
    private final WebhookDeliveryPipeline pipeline;

    /** How many deliveries one pass attempts. */
    private final int batchSize;

    /** The scope each pass runs in, as work that belongs to no tenant. */
    private final SystemWorkScope systemWorkScope;

    /**
     * Creates a drain over the delivery pipeline.
     *
     * @param pipeline        attempts the due deliveries.
     * @param batchSize       how many to attempt per pass.
     * @param systemWorkScope the scope each pass runs in.
     */
    public ScheduledWebhookDrain(
        final WebhookDeliveryPipeline pipeline, final int batchSize, final SystemWorkScope systemWorkScope) {

        this.pipeline = pipeline;
        this.batchSize = batchSize;
        this.systemWorkScope = systemWorkScope;
    }

    /**
     * Attempts one batch of due deliveries.
     */
    @Scheduled(fixedDelayString = "${ultima-nexus.webhook.poll-interval:PT5S}")
    public void poll() {

        try (SystemWorkScope.Scope _ = systemWorkScope.enter()) {

            pipeline.drain(batchSize);
        }
    }
}
