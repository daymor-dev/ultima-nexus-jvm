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

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookRetryPolicy;

/**
 * The per-environment values the managed-webhook delivery pipeline reads.
 *
 * <p>
 * These are the knobs whose right value differs between deployments — how
 * hard to retry, how long to wait on an endpoint, how many deliveries to
 * attempt per pass. What an entity offers to consumers stays on the
 * annotation, so the two never disagree about the same setting.
 * </p>
 *
 * {@snippet lang=properties :
 *
 * ultima-nexus.webhook.max-attempts=6
 * ultima-nexus.webhook.initial-delay=30s
 * ultima-nexus.webhook.max-delay=2h
 * ultima-nexus.webhook.request-timeout=10s
 * ultima-nexus.webhook.batch-size=100
 * ultima-nexus.webhook.claim-lease=2m
 * }
 *
 * @param  maxAttempts    how many attempts a delivery gets before it is
 *                        dead-lettered.
 * @param  initialDelay   the wait before the second attempt.
 * @param  multiplier     how much each successive wait grows by.
 * @param  maxDelay       the longest wait between two attempts.
 * @param  requestTimeout how long one delivery attempt may take.
 * @param  batchSize      how many deliveries one drain pass attempts.
 * @param  claimLease     how long a claimed delivery stays held by the
 *                        instance attempting it; a delivery whose claimer
 *                        stops is attempted again once this lapses. Must
 *                        exceed the request timeout, so a live attempt is
 *                        never taken over.
 * @author                Malcolm Rozé
 * @see                   WebhookRetryPolicy
 * @since                 0.9.0
 */
@ConfigurationProperties(prefix = "ultima-nexus.webhook")
public record WebhookProperties(
    @DefaultValue("6") int maxAttempts, @DefaultValue("30s") Duration initialDelay,
    @DefaultValue("3.0") double multiplier, @DefaultValue("2h") Duration maxDelay,
    @DefaultValue("10s") Duration requestTimeout, @DefaultValue("100") int batchSize,
    @DefaultValue("2m") Duration claimLease) {

    /**
     * Validates that a claim outlasts the attempt it covers.
     *
     * @param maxAttempts    how many attempts a delivery gets.
     * @param initialDelay   the wait before the second attempt.
     * @param multiplier     how much each successive wait grows by.
     * @param maxDelay       the longest wait between two attempts.
     * @param requestTimeout how long one delivery attempt may take.
     * @param batchSize      how many deliveries one drain pass attempts.
     * @param claimLease     how long a claimed delivery stays held.
     */
    public WebhookProperties {

        if (!claimLease.minus(requestTimeout).isPositive()) {

            throw new IllegalArgumentException("ultima-nexus.webhook.claim-lease ("
                + claimLease
                + ") must be longer than ultima-nexus.webhook.request-timeout ("
                + requestTimeout
                + "): a claim that lapses while its attempt is still running lets a second instance send the same "
                + "delivery.");
        }
    }

    /**
     * Returns the configured retry schedule.
     *
     * @return the retry policy the pipeline applies.
     */
    public WebhookRetryPolicy toRetryPolicy() {

        return new WebhookRetryPolicy(maxAttempts, initialDelay, multiplier, maxDelay);
    }
}
