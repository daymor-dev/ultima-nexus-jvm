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

package dev.daymor.ultimanexus.jvm.application.contract.ui;

import java.util.Objects;

/**
 * One delivery attempt as a management view renders it.
 *
 * <p>
 * What makes the row actionable is {@code replayable}: an operator needs to
 * know which failures they can do something about, and only an abandoned
 * delivery is one the pipeline will not retry on its own.
 * </p>
 *
 * {@snippet :
 *
 * WebhookDeliveryView view
 *     = new WebhookDeliveryView("dlv_1", "Order.CREATED", "DEAD_LETTERED", 6, "endpoint answered 503", true);
 * }
 *
 * @param  id         the delivery's identifier.
 * @param  eventType  the event type delivered.
 * @param  status     where the delivery stands.
 * @param  attempts   how many attempts have been made.
 * @param  detail     the last failure detail, or an empty string.
 * @param  replayable whether an operator can requeue this delivery.
 * @author            Malcolm Rozé
 * @see               FrontendWebhookAccessor
 * @since             0.9.0
 */
public record WebhookDeliveryView(
    String id, String eventType, String status, int attempts, String detail, boolean replayable) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param id         the delivery identifier.
     * @param eventType  the event type delivered.
     * @param status     the delivery status.
     * @param attempts   the attempt count.
     * @param detail     the last failure detail.
     * @param replayable whether the delivery can be requeued.
     */
    public WebhookDeliveryView {

        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(eventType, "eventType");
        Objects.requireNonNull(status, "status");
        Objects.requireNonNull(detail, "detail");
    }
}
