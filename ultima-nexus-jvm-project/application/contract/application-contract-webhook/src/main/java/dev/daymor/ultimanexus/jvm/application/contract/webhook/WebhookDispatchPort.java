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
 * Performs one signed delivery attempt against a subscriber's endpoint.
 *
 * <p>
 * This port is one attempt, not the delivery as a whole: it signs the body,
 * POSTs it, and reports what came back. Deciding whether to try again, and
 * when, belongs to the pipeline that calls it — keeping the two apart is
 * what lets the retry schedule change without touching the transport, and
 * lets the transport be swapped without redefining what a retry means.
 * </p>
 *
 * <p>
 * An attempt never throws for an endpoint that misbehaves. An unreachable
 * host, a timeout and a {@code 500} are all ordinary outcomes of talking to
 * a system this application does not control, so they are reported as a
 * failed {@link WebhookDispatchResult} rather than raised.
 * </p>
 *
 * {@snippet :
 *
 * WebhookDispatchResult result = dispatchPort.dispatch(subscription, event, secret);
 *
 * if (result.accepted()) {
 *
 *     deliveryPort.recordDelivered(delivery, result.statusCode());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDispatchResult
 * @since  0.9.0
 */
@FunctionalInterface
public interface WebhookDispatchPort {

    /**
     * Signs and sends one attempt.
     *
     * @param  subscription the endpoint to deliver to.
     * @param  event        the event being delivered.
     * @param  secret       the subscription's signing secret.
     * @return              what the endpoint answered, never {@code null}.
     */
    WebhookDispatchResult dispatch(WebhookSubscription subscription, WebhookEvent event, String secret);
}
