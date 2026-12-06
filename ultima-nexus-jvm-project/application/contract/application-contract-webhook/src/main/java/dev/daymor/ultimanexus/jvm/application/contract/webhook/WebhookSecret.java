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
 * The fresh signing secret a rotation answers with, disclosed this once.
 *
 * <p>
 * A consumer who lost the secret given at registration rotates it; the
 * registry stores the new one and returns it here, in the rotation's
 * response and nowhere else. The text form leaves the secret out, so the
 * value can be logged without leaking the credential.
 * </p>
 *
 * {@snippet :
 *
 * WebhookSecret rotated = client.rotateWebhookSecret(subscriptionId);
 *
 * String signingSecret = rotated.secret();
 * }
 *
 * @param  secret the new signing secret.
 * @author        Malcolm Rozé
 * @see           WebhookSubscriptionPort#rotateSecret(String, String)
 * @since         0.9.0
 */
public record WebhookSecret(String secret) {

    /**
     * Canonical constructor enforcing the required component.
     *
     * @param secret the new signing secret.
     */
    public WebhookSecret {

        Objects.requireNonNull(secret, "secret");
    }

    @Override
    public String toString() {

        return "WebhookSecret[secret=<redacted>]";
    }
}
