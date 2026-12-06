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

import java.util.concurrent.Flow;

/**
 * The reactive peer of one signed delivery attempt.
 *
 * <p>
 * Like its blocking counterpart, an attempt reports a misbehaving endpoint
 * as a failed result rather than an error signal: an unreachable subscriber
 * is an expected outcome of the pipeline's work, and terminating the
 * delivery stream on it would stop every other subscriber's delivery too.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<WebhookDispatchResult> result = dispatchPort.dispatch(subscription, event, secret);
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookDispatchPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveWebhookDispatchPort {

    /**
     * Signs and sends one attempt.
     *
     * @param  subscription the endpoint to deliver to.
     * @param  event        the event being delivered.
     * @param  secret       the subscription's signing secret.
     * @return              what the endpoint answered.
     */
    Flow.Publisher<WebhookDispatchResult> dispatch(WebhookSubscription subscription, WebhookEvent event, String secret);
}
