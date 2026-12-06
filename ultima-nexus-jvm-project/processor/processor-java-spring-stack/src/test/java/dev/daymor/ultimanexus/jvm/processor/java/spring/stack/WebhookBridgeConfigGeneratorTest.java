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

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link WebhookBridgeConfigGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class WebhookBridgeConfigGeneratorTest {

    /** The package the configuration is emitted into. */
    private static final String PACKAGE_NAME = "com.example";

    /** An entity offering managed webhooks. */
    private static final String ORDER = "Order";

    /** A second entity offering managed webhooks. */
    private static final String SHIPMENT = "Shipment";

    /** The canonical processor name stamped onto the generated class. */
    private static final String PROCESSOR = "dev.daymor.Processor";

    @Test
    void shouldPublishTheSubscribableTypesBeanWhenGenerating() {

        // Only the compile-time set is generated; each stack's auto-configuration wires the bridge that suits it.
        assertThat(generate(List.of(ORDER)))
            .contains("@Configuration", "WebhookSubscribableTypes ultimaNexusWebhookSubscribableTypes()")
            .doesNotContain("WebhookEventBridge");
    }

    @Test
    void shouldNotEmitTheFinalConfigurationClassWhenGenerating() {

        // Spring cannot subclass a final @Configuration class to intercept its bean methods, so it refuses to
        // start — a failure only a booting test would otherwise catch.
        assertThat(generate(List.of(ORDER))).doesNotContain("public final class");
    }

    @Test
    void shouldNameEverySubscribableEntityWhenGenerating() {

        final String code = generate(List.of(ORDER, SHIPMENT));

        assertThat(code).contains("Set.of(\"Order\", \"Shipment\")");
    }

    @Test
    void shouldOfferNothingWhenNoEntityIsSubscribable() {

        final String code = generate(List.of());

        // An empty set is the correct shape: a bridge wired over it offers no entity, so no event escapes.
        assertThat(code).contains("Set.of()");
    }

    @Test
    void shouldPreserveTheDeclaredOrderWhenGenerating() {

        final String code = generate(List.of(SHIPMENT, ORDER));

        // Stable emission is what lets a generated-source diff be a meaningful correctness check.
        assertThat(code).contains("Set.of(\"Shipment\", \"Order\")");
    }

    @Test
    void shouldStampTheProcessorNameWhenGenerating() {

        assertThat(generate(List.of(ORDER))).contains("@Generated(\"dev.daymor.Processor\")");
    }

    private static String generate(final List<String> subscribableTypes) {

        return new WebhookBridgeConfigGenerator(PACKAGE_NAME, subscribableTypes, PROCESSOR).generate().toString();
    }
}
