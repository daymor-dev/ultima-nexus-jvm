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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webhook;

import java.security.SecureRandom;
import java.util.UUID;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.StandardWebhookSigner;

/**
 * Mints the identifiers and signing secrets a new subscription needs.
 *
 * <p>
 * Secrets come from {@link SecureRandom} rather than a general-purpose
 * generator, because a predictable secret is a forgeable signature: anyone
 * who can guess it can deliver events that appear to come from this
 * application. The generated value carries the specification's
 * {@code whsec_} prefix so it is recognisable if it ever leaks into a log.
 * </p>
 *
 * {@snippet :
 *
 * WebhookCredentialFactory credentials = new WebhookCredentialFactory();
 *
 * String subscriptionId = credentials.newSubscriptionId();
 *
 * String secret = credentials.newSecret();
 * }
 *
 * @author Malcolm Rozé
 * @see    StandardWebhookSigner
 * @since  0.9.0
 */
public class WebhookCredentialFactory {

    /** The key length in bytes, matching HMAC-SHA256's block-sized key. */
    private static final int SECRET_BYTES = 32;

    /** The source every secret's key material is drawn from. */
    private final SecureRandom random = new SecureRandom();

    /**
     * Returns an identifier for a new subscription.
     *
     * @return the subscription identifier.
     */
    public String newSubscriptionId() {

        return UUID.randomUUID().toString();
    }

    /**
     * Returns an identifier for a new delivery.
     *
     * @return the delivery identifier.
     */
    public String newDeliveryId() {

        return UUID.randomUUID().toString();
    }

    /**
     * Returns an identifier for a new event.
     *
     * @return the event identifier.
     */
    public String newEventId() {

        return UUID.randomUUID().toString();
    }

    /**
     * Returns a fresh signing secret.
     *
     * @return the {@code whsec_}-prefixed secret.
     */
    public String newSecret() {

        final byte[] material = new byte[SECRET_BYTES];
        random.nextBytes(material);
        return StandardWebhookSigner.toSecret(material);
    }
}
