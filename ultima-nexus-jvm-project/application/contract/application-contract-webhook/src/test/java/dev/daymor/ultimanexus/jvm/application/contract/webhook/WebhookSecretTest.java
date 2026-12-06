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

import java.net.URI;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link WebhookSecret} and the secret-bearing {@link WebhookRegistration}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookSecretTest {

    /** The subscription the test registration is for. */
    private static final String SUBSCRIPTION_ID = "sub_1";

    /** The signing secret the test values carry. */
    private static final String SECRET = "whsec_c2VjcmV0";

    @Test
    void shouldCarryTheSecretWhenRotated() {

        assertThat(new WebhookSecret(SECRET).secret()).isEqualTo(SECRET);
    }

    @Test
    void shouldRejectTheSecretWhenItIsMissing() {

        assertThatThrownBy(() -> new WebhookSecret(null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldKeepTheSecretOutOfItsTextWhenLogged() {

        // A logged or printed value must never disclose the one-time secret.
        assertThat(new WebhookSecret(SECRET)).hasToString("WebhookSecret[secret=<redacted>]");
    }

    @Test
    void shouldKeepTheSecretOutOfTheRegistrationTextWhenLogged() {

        final WebhookSubscription subscription
            = new WebhookSubscription(SUBSCRIPTION_ID, URI.create("https://consumer.example.com/hooks"),
                List.of("Order.CREATED"), null, true, null, Instant.EPOCH);

        final String text = new WebhookRegistration(subscription, SECRET).toString();

        assertThat(text).doesNotContain(SECRET).contains(SUBSCRIPTION_ID).contains("secret=<redacted>");
    }
}
