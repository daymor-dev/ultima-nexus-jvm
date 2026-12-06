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
import java.util.concurrent.Flow;

import org.jspecify.annotations.Nullable;

/**
 * The reactive peer of the delivery record.
 *
 * <p>
 * Fan-out is where a reactive pipeline earns its keep: one event may be owed
 * to many endpoints, and a non-blocking delivery loop can have all of those
 * requests in flight without holding a thread per subscriber.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<WebhookClaim> due = deliveryPort.claimDue(now, now.plus(Duration.ofMinutes(2)), 100);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDeliveryPort
 * @since  0.9.0
 */
public interface ReactiveWebhookDeliveryPort {

    /**
     * Records a delivery owed to a subscription.
     *
     * @param  subscription the target subscription.
     * @param  event        the event to deliver.
     * @return              the stored delivery awaiting its first attempt.
     */
    Flow.Publisher<WebhookDelivery> enqueue(WebhookSubscription subscription, WebhookEvent event);

    /**
     * Claims up to {@code limit} deliveries whose next attempt is due, oldest
     * first — see {@link WebhookDeliveryPort#claimDue(Instant, Instant, int)}.
     *
     * @param  now        the current instant.
     * @param  leaseUntil when the claims lapse unless finished.
     * @param  limit      the greatest number to claim.
     * @return            the claims, oldest delivery first.
     */
    Flow.Publisher<WebhookClaim> claimDue(Instant now, Instant leaseUntil, int limit);

    /**
     * Records the outcome of a claimed attempt and releases the claim — see
     * {@link WebhookDeliveryPort#finish(WebhookClaim, WebhookDelivery)}.
     *
     * @param  claim   the claim the attempt ran under.
     * @param  outcome the delivery in its post-attempt state.
     * @return         {@code true} when recorded; {@code false} when the
     *                 claim had already lapsed and been taken over.
     */
    Flow.Publisher<Boolean> finish(WebhookClaim claim, WebhookDelivery outcome);

    /**
     * Returns one tenant's deliveries for a subscription.
     *
     * @param  subscriptionId the subscription identifier.
     * @param  tenant         the owning tenant, or {@code null}.
     * @return                the deliveries, most recent first.
     */
    Flow.Publisher<WebhookDelivery> findBySubscription(String subscriptionId, @Nullable String tenant);

    /**
     * Returns one delivery owned by the tenant.
     *
     * @param  id     the delivery identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the delivery, empty when absent or foreign.
     */
    Flow.Publisher<WebhookDelivery> find(String id, @Nullable String tenant);

    /**
     * Makes a dead-lettered delivery due again.
     *
     * @param  id     the delivery identifier.
     * @param  tenant the owning tenant, or {@code null}.
     * @return        the requeued delivery, empty when absent or foreign.
     */
    Flow.Publisher<WebhookDelivery> replay(String id, @Nullable String tenant);
}
