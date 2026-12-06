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

/**
 * Where one delivery stands between being raised and being given up on.
 *
 * <p>
 * The distinction that matters operationally is between {@link #FAILED} and
 * {@link #DEAD_LETTERED}: a failed delivery will be attempted again on its
 * own, while a dead-lettered one never will. Only the second is a state an
 * operator has to act on, so keeping them apart is what makes the failure
 * view actionable rather than merely long.
 * </p>
 *
 * {@snippet :
 *
 * if (delivery.status() == WebhookDeliveryStatus.DEAD_LETTERED) {
 *
 *     deliveryPort.replay(delivery.id());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDelivery
 * @since  0.9.0
 */
public enum WebhookDeliveryStatus {

    /** Raised and waiting for its first attempt. */
    PENDING,

    /** Accepted by the endpoint; no further attempt is made. */
    DELIVERED,

    /** The last attempt failed and another one is due. */
    FAILED,

    /**
     * Abandoned after exhausting the retry budget.
     *
     * <p>
     * Retrying stops here so a permanently broken endpoint cannot consume
     * delivery capacity forever. The record is kept rather than dropped
     * because an operator still needs to see what was lost and replay it
     * once the endpoint is fixed.
     * </p>
     */
    DEAD_LETTERED
}
