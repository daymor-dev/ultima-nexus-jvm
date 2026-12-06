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
 * A newly registered subscription together with its one-time secret.
 *
 * <p>
 * The secret appears in this record and, after a rotation, in
 * {@link WebhookSecret}; no read of the registry ever returns it. A secret
 * that can be re-read is a secret an attacker with read access can steal,
 * so the consumer is expected to store it at this moment and rotate it if
 * lost. The text form leaves the secret out, so the value can be logged
 * without leaking the credential.
 * </p>
 *
 * {@snippet :
 *
 * WebhookRegistration registration = subscriptionPort.register(endpoint, eventTypes, tenant, null);
 *
 * String subscriptionId = registration.subscription().id();
 *
 * String signingSecret = registration.secret();
 * }
 *
 * @param  subscription the stored subscription.
 * @param  secret       the signing secret, disclosed only here.
 * @author              Malcolm Rozé
 * @see                 WebhookSubscriptionPort
 * @see                 WebhookSecret
 * @since               0.9.0
 */
public record WebhookRegistration(WebhookSubscription subscription, String secret) {

    /**
     * Canonical constructor enforcing the required components.
     *
     * @param subscription the stored subscription.
     * @param secret       the one-time signing secret.
     */
    public WebhookRegistration {

        Objects.requireNonNull(subscription, "subscription");
        Objects.requireNonNull(secret, "secret");
    }

    @Override
    public String toString() {

        return "WebhookRegistration[subscription=" + subscription + ", secret=<redacted>]";
    }
}
