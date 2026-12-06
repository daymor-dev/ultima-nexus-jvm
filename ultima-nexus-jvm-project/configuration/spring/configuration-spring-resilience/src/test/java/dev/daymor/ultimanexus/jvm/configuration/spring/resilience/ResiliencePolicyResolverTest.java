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

package dev.daymor.ultimanexus.jvm.configuration.spring.resilience;

import java.time.Duration;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.resilience.ResilienceProperties.PolicyProperties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ResiliencePolicyResolver} covering the named lookup,
 * the {@code default} fallback, and the inert outcomes that keep an
 * unconfigured opt-in from silently throttling an application.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ResiliencePolicyResolverTest {

    /** The name of the configured strict policy. */
    private static final String STRICT = "strict";

    /** The configured concurrency bound of the strict policy. */
    private static final int STRICT_LIMIT = 8;

    /** The configured wait for a slot under the strict policy. */
    private static final Duration ACQUIRE_WAIT = Duration.ofMillis(50);

    /** The configured call budget of the strict policy. */
    private static final Duration BUDGET = Duration.ofSeconds(2);

    @Test
    void shouldResolveTheNamedPolicyWhenItIsConfigured() {

        final ResiliencePolicy resolved = resolverWith(Map.of(STRICT, strictProperties())).resolve(STRICT);

        assertThat(resolved.name()).isEqualTo(STRICT);
        assertThat(resolved.maxConcurrent()).isEqualTo(STRICT_LIMIT);
        assertThat(resolved.callTimeout()).isEqualTo(BUDGET);
    }

    @Test
    void shouldFallBackToTheDefaultPolicyWhenTheNameIsUndefined() {

        final Map<String, PolicyProperties> configured = Map.of(ResiliencePolicy.DEFAULT_NAME, strictProperties());

        final ResiliencePolicy resolved = resolverWith(configured).resolve("typo");

        assertThat(resolved.name()).isEqualTo(ResiliencePolicy.DEFAULT_NAME);
        assertThat(resolved.maxConcurrent()).isEqualTo(STRICT_LIMIT);
    }

    @Test
    void shouldResolveTheDefaultPolicyWhenNoNameIsSelected() {

        final Map<String, PolicyProperties> configured = Map.of(ResiliencePolicy.DEFAULT_NAME, strictProperties());

        assertThat(resolverWith(configured).resolve("").name()).isEqualTo(ResiliencePolicy.DEFAULT_NAME);
    }

    @Test
    void shouldResolveAnInertPolicyWhenNothingIsConfigured() {

        final ResiliencePolicy resolved = resolverWith(Map.of()).resolve(STRICT);

        assertThat(resolved.hasAnyLimit()).isFalse();
    }

    @Test
    void shouldResolveAnInertPolicyWhenTheRuntimeIsDisabled() {

        final ResilienceProperties properties = new ResilienceProperties(false, Map.of(STRICT, strictProperties()));

        assertThat(new ResiliencePolicyResolver(properties).resolve(STRICT).hasAnyLimit()).isFalse();
    }

    private static ResiliencePolicyResolver resolverWith(final Map<String, PolicyProperties> configured) {

        return new ResiliencePolicyResolver(new ResilienceProperties(true, configured));
    }

    private static PolicyProperties strictProperties() {

        return new PolicyProperties(STRICT_LIMIT, ACQUIRE_WAIT, BUDGET);
    }
}
