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

package dev.daymor.ultimanexus.jvm.configuration.spring.webhook;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.webhook.WebhookEndpointPolicy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebhookEndpointProperties}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookEndpointPropertiesTest {

    /** The scheme of the strict policy. */
    private static final String HTTPS = "https";

    @Test
    void shouldBuildTheStrictPolicyFromTheDefaults() {

        final WebhookEndpointPolicy policy = new WebhookEndpointProperties(HTTPS, false, false).toPolicy();

        assertThat(policy.allowedSchemes()).containsExactly(HTTPS);
        assertThat(policy.allowsPrivateAddresses()).isFalse();
        assertThat(policy.followRedirects()).isFalse();
    }

    @Test
    void shouldSplitAndLowerCaseTheConfiguredSchemes() {

        final WebhookEndpointPolicy policy = new WebhookEndpointProperties("HTTPS, Http ,", true, true).toPolicy();

        assertThat(policy.allowedSchemes()).containsExactlyInAnyOrder(HTTPS, "http");
        assertThat(policy.allowsPrivateAddresses()).isTrue();
        assertThat(policy.followRedirects()).isTrue();
    }
}
