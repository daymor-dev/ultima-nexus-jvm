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

import java.util.Objects;

/**
 * A due delivery one drainer has taken, and the token that proves it still
 * holds it.
 *
 * <p>
 * Claiming stamps the stored delivery with a fresh token and a lease. Only
 * the holder of the current token may record the attempt's outcome, and a
 * lease that lapses — its drainer stopped mid-attempt — makes the delivery
 * claimable again under a new token. So two drainers never send one delivery
 * at the same time, and a drainer that resumes after its lease was taken over
 * cannot overwrite the outcome the new holder records.
 * </p>
 *
 * {@snippet :
 *
 * for (WebhookClaim claim: deliveryPort.claimDue(now, now.plus(lease), 100)) {
 *
 *     deliveryPort.finish(claim, claim.delivery().delivered(204));
 * }
 * }
 *
 * @param  delivery the claimed delivery, as stored when it was claimed.
 * @param  token    the claim token the outcome must be recorded under.
 * @author          Malcolm Rozé
 * @see             WebhookDeliveryPort
 * @since           0.9.0
 */
public record WebhookClaim(WebhookDelivery delivery, String token) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param delivery the claimed delivery.
     * @param token    the claim token.
     */
    public WebhookClaim {

        Objects.requireNonNull(delivery, "delivery");
        Objects.requireNonNull(token, "token");
    }
}
