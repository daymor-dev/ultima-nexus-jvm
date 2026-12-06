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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebhookControllerClassGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookControllerClassGeneratorTest {

    /** The package the controller is emitted into. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity offering managed webhooks. */
    private static final String ENTITY = "Order";

    /** The request path the registry is mounted under. */
    private static final String BASE_PATH = "/orders";

    /** The blocking controller base the generated class implements. */
    private static final String BLOCKING_BASE = "implements MvcControllerWebhookSubscription";

    /** The accessor the generated controller overrides. */
    private static final String POLICY_ACCESSOR = "public WebhookEndpointPolicy getWebhookEndpointPolicy()";

    /** The canonical processor name stamped onto the generated class. */
    private static final String PROCESSOR = "dev.daymor.Processor";

    @Test
    void shouldNameTheControllerAfterTheEntityWhenGenerating() {

        assertThat(generate(false)).contains("class OrderWebhookController");
    }

    @Test
    void shouldMountTheRegistryUnderTheEntityPathWhenGenerating() {

        // The subscription endpoints sit beside the resource they concern rather than at an unrelated root.
        assertThat(generate(false)).contains("@RequestMapping(\"/orders\")");
    }

    @Test
    void shouldImplementTheBlockingBaseWhenNotReactive() {

        final String code = generate(false);

        assertThat(code).contains(BLOCKING_BASE);
        assertThat(code).doesNotContain("ReactiveControllerWebhookSubscription");
    }

    @Test
    void shouldImplementTheReactiveBaseWhenReactive() {

        final String code = generate(true);

        assertThat(code).contains("implements ReactiveControllerWebhookSubscription");
        assertThat(code).contains("ReactiveWebhookSubscriptionPort");
        // The reactive controller must not fall back to the blocking ports, which would block the event loop.
        assertThat(code).doesNotContain(BLOCKING_BASE);
    }

    @Test
    void shouldInjectBothPortsWhenGenerating() {

        final String code = generate(false);

        assertThat(code).contains("WebhookSubscriptionPort webhookSubscriptionPort");
        assertThat(code).contains("WebhookDeliveryPort webhookDeliveryPort");
    }

    @Test
    void shouldResolveTheTenantLazilyWhenGenerating() {

        final String code = generate(false);

        // ObjectProvider rather than a direct injection, so a single-tenant application needs no TenantContext bean.
        assertThat(code).contains("ObjectProvider<TenantContext>");
        assertThat(code).contains("getIfAvailable()");
    }

    @Test
    void shouldReportNoTenantWhenTheContextIsAbsent() {

        final String code = generate(false);

        assertThat(code).contains("if (context == null)");
        assertThat(code).contains("return \"\"");
    }

    @Test
    void shouldStampTheProcessorNameWhenGenerating() {

        assertThat(generate(false)).contains("@Generated(\"dev.daymor.Processor\")");
    }

    private static String generate(final boolean reactive) {

        return new WebhookControllerClassGenerator(PACKAGE_NAME, ENTITY, BASE_PATH, reactive, PROCESSOR).generate()
            .toString();
    }

    @Test
    void shouldInjectTheEndpointPolicyAndExposeItToTheBaseWhenGenerating() {

        final String code = generate(false);

        assertThat(code).contains("private final WebhookEndpointPolicy webhookEndpointPolicy;")
            .contains("final WebhookEndpointPolicy webhookEndpointPolicy")
            .contains(POLICY_ACCESSOR)
            .contains("return webhookEndpointPolicy;");
    }

    @Test
    void shouldInjectTheEndpointPolicyWhenReactive() {

        assertThat(generate(true)).contains(POLICY_ACCESSOR);
    }
}
