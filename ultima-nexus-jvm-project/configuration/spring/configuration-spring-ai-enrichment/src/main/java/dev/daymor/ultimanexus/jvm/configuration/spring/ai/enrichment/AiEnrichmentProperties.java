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

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobRetryPolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.admin.AdminProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.ai.enrichment.EnrichmentSettings;

/**
 * The settings of the background AI enrichment, all under {@code ultima-nexus.ai.enrichment}.
 *
 * <p>
 * Off by default: nothing is scheduled and nothing is sent to a model until {@code enabled} is {@code true}. The
 * operator routes (run now, enqueue) exist only when {@code admin.role} names a role, and a row is enqueued on its
 * creation only for a declared {@code EnrichmentTrigger}.
 * </p>
 *
 * {@snippet lang=properties :
 * ultima-nexus.ai.enrichment.enabled=true
 * ultima-nexus.ai.enrichment.reserve-requests=10
 * ultima-nexus.ai.enrichment.retry.max-attempts=3
 * ultima-nexus.ai.enrichment.sweep.interval=15m
 * ultima-nexus.ai.enrichment.admin.role=ADMIN
 * }
 *
 * @param  enabled         whether the engine, its job handler and its sweep schedules exist.
 * @param  reserveRequests the quota requests a sweep leaves for interactive use.
 * @param  deadline        how long one batch attempt may run.
 * @param  retry           the retry schedule of a batch job.
 * @param  sweep           the schedule of the sweep of each source.
 * @param  admin           the operator route group (list, run now, enqueue); it has no routes while its role is unset.
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.ai.enrichment")
public record AiEnrichmentProperties(
    @DefaultValue("false") boolean enabled, @DefaultValue("10") int reserveRequests,
    @DefaultValue("PT10M") Duration deadline, @DefaultValue Retry retry, @DefaultValue Sweep sweep,
    @DefaultValue AdminProperties.Group admin) {

    /**
     * Validates the settings.
     *
     * @param enabled         whether the engine exists.
     * @param reserveRequests the requests kept for interactive use, not negative.
     * @param deadline        the attempt deadline, positive.
     * @param retry           the retry schedule of a batch job.
     * @param sweep           the sweep schedule of each source.
     * @param admin           the operator route group.
     */
    public AiEnrichmentProperties {

        if (reserveRequests < 0) {

            throw new IllegalArgumentException("ultima-nexus.ai.enrichment.reserve-requests must not be negative.");
        }

        if (deadline.isZero() || deadline.isNegative()) {

            throw new IllegalArgumentException("ultima-nexus.ai.enrichment.deadline must be positive.");
        }
    }

    /**
     * Returns the settings of the batch jobs.
     *
     * {@snippet :
     *
     * EnrichmentSettings settings = properties.toSettings();
     * }
     *
     * @return the deadline and the retry schedule.
     */
    public EnrichmentSettings toSettings() {

        return new EnrichmentSettings(deadline,
            new JobRetryPolicy(retry.maxAttempts(), retry.delay(), EnrichmentSettings.BACKOFF, retry.maxDelay()));
    }

    /**
     * The retry schedule of a batch job.
     *
     * @param maxAttempts the attempts before the job is given up, at least one.
     * @param delay       the delay before the second attempt; it doubles up to {@code maxDelay}.
     * @param maxDelay    the longest backoff.
     */
    public record Retry(
        @DefaultValue("3") int maxAttempts, @DefaultValue("PT5M") Duration delay,
        @DefaultValue("PT1H") Duration maxDelay) {}

    /**
     * The schedule of the sweep of each source.
     *
     * @param interval     the pause between two scheduled sweeps of a source, positive.
     * @param initialDelay the pause before the first scheduled sweep, not negative.
     */
    public record Sweep(@DefaultValue("PT15M") Duration interval, @DefaultValue("PT1M") Duration initialDelay) {

        /**
         * Validates the schedule.
         *
         * @param interval     the pause between sweeps.
         * @param initialDelay the first pause.
         */
        public Sweep {

            if (interval.isZero() || interval.isNegative() || initialDelay.isNegative()) {

                throw new IllegalArgumentException("ultima-nexus.ai.enrichment.sweep durations must be positive.");
            }
        }
    }
}
