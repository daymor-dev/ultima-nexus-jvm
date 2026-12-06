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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;

/**
 * The durable record of every delivery and how it went.
 *
 * <p>
 * Deliveries are stored rather than merely attempted so that the pipeline
 * survives a restart: an attempt in flight when the process dies is still
 * due afterwards, because what is owed is written down before it is tried.
 * This is also what makes failures answerable — an operator can see which
 * events a broken endpoint missed, and replay them once it is fixed.
 * </p>
 *
 * {@snippet :
 *
 * List<WebhookClaim> due = deliveryPort.claimDue(now, now.plus(Duration.ofMinutes(2)), 100);
 *
 * List<WebhookDelivery> failures = deliveryPort.findBySubscription("sub_7f3a", "acme");
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDelivery
 * @since  0.9.0
 */
public interface WebhookDeliveryPort {

    /**
     * Records a delivery owed to a subscription.
     *
     * @param  subscription the target subscription.
     * @param  event        the event to deliver.
     * @return              the stored delivery awaiting its first attempt.
     */
    WebhookDelivery enqueue(WebhookSubscription subscription, WebhookEvent event);

    /**
     * Claims up to {@code limit} deliveries whose next attempt is due, oldest
     * first.
     *
     * <p>
     * Each claimed delivery is stamped with a fresh token and a lease ending
     * at {@code leaseUntil}, in the same statement that selects it, so two
     * drainers claiming at once take disjoint deliveries. A delivery whose
     * lease lapsed — its drainer stopped before recording an outcome — is due
     * again, and the lapsed claim counts as an attempt so a delivery that
     * keeps stopping its drainer is eventually dead-lettered.
     * </p>
     *
     * @param  now        the current instant.
     * @param  leaseUntil when the claims lapse unless finished.
     * @param  limit      the greatest number to claim.
     * @return            the claims, oldest delivery first.
     */
    List<WebhookClaim> claimDue(Instant now, Instant leaseUntil, int limit);

    /**
     * Records the outcome of a claimed attempt and releases the claim.
     *
     * @param  claim   the claim the attempt ran under.
     * @param  outcome the delivery in its post-attempt state.
     * @return         {@code true} when recorded; {@code false} when the claim
     *                 had already lapsed and been taken over, in which case
     *                 nothing is written.
     */
    boolean finish(WebhookClaim claim, WebhookDelivery outcome);

    /**
     * Returns one tenant's deliveries for a subscription.
     *
     * @param  subscriptionId the subscription identifier.
     * @param  tenant         the owning tenant, or {@code null}.
     * @return                the deliveries, most recent first.
     */
    List<WebhookDelivery> findBySubscription(String subscriptionId, @Nullable String tenant);

    /**
     * Returns one delivery owned by the tenant.
     *
     * @param  id     the delivery identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the delivery, or empty when it does not exist or
     *                belongs to another tenant.
     */
    Optional<WebhookDelivery> find(String id, @Nullable String tenant);

    /**
     * Makes a dead-lettered delivery due again.
     *
     * <p>
     * A delivery a drainer is attempting right now is left to that attempt
     * and returned as it stands.
     * </p>
     *
     * <p>
     * Replay resets the attempt budget rather than continuing it, because
     * the reason to replay is that the endpoint has been fixed — carrying
     * the exhausted count forward would abandon it again immediately.
     * </p>
     *
     * @param  id     the delivery identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the requeued delivery, or empty when it does not exist
     *                or belongs to another tenant.
     */
    Optional<WebhookDelivery> replay(String id, @Nullable String tenant);
}
