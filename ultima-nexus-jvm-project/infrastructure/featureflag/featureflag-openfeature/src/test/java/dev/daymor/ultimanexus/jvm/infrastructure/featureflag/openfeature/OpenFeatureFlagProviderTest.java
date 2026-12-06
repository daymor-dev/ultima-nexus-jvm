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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag.openfeature;

import java.util.HashMap;
import java.util.Map;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.OpenFeatureAPI;
import dev.openfeature.sdk.providers.memory.Flag;
import dev.openfeature.sdk.providers.memory.InMemoryProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagDecision;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagReason;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OpenFeatureFlagProvider}.
 *
 * <p>
 * Runs against OpenFeature's own in-memory provider rather than a mocked
 * client, so the neutral-context mapping is proven against the real SDK
 * types an installed vendor provider would receive.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OpenFeatureFlagProviderTest {

    /** A flag the in-memory provider reports as on. */
    private static final String ON_FLAG = "new-checkout";

    /** A flag the in-memory provider reports as off. */
    private static final String OFF_FLAG = "beta-search";

    /** A flag no provider rule defines. */
    private static final String UNKNOWN_FLAG = "not-declared";

    /** The variant key for an enabled flag. */
    private static final String ON_VARIANT = "on";

    /** The variant key for a disabled flag. */
    private static final String OFF_VARIANT = "off";

    /** The tenant under test. */
    private static final String ACME = "acme";

    /** The OpenFeature client under test. */
    private Client client;

    @BeforeEach
    void configureProvider() {

        final Map<String, Flag<?>> flags = new HashMap<>();
        flags.put(ON_FLAG,
            Flag.<Boolean>builder()
                .variant(ON_VARIANT, true)
                .variant(OFF_VARIANT, false)
                .defaultVariant(ON_VARIANT)
                .build());
        flags.put(OFF_FLAG,
            Flag.<Boolean>builder()
                .variant(ON_VARIANT, true)
                .variant(OFF_VARIANT, false)
                .defaultVariant(OFF_VARIANT)
                .build());
        final OpenFeatureAPI api = OpenFeatureAPI.getInstance();
        api.setProviderAndWait(new InMemoryProvider(flags));
        client = api.getClient();
    }

    @Test
    void shouldReportEnabledWhenTheProviderResolvesTrue() {

        final FlagDecision decision = new OpenFeatureFlagProvider(client).evaluate(ON_FLAG, FlagContext.EMPTY);

        assertThat(decision.enabled()).isTrue();
        assertThat(decision.reason()).isEqualTo(FlagReason.ENABLED);
    }

    @Test
    void shouldReportDisabledWhenTheProviderResolvesFalse() {

        final FlagDecision decision = new OpenFeatureFlagProvider(client).evaluate(OFF_FLAG, FlagContext.EMPTY);

        assertThat(decision.enabled()).isFalse();
        assertThat(decision.reason()).isEqualTo(FlagReason.DISABLED);
    }

    @Test
    void shouldApplyTheFallbackWhenTheProviderCannotResolveTheFlag() {

        final FlagDecision decision
            = new OpenFeatureFlagProvider(client, true).evaluate(UNKNOWN_FLAG, FlagContext.EMPTY);

        assertThat(decision.enabled()).isTrue();
        assertThat(decision.reason()).isEqualTo(FlagReason.ERROR);
    }

    @Test
    void shouldCloseTheCapabilityByDefaultWhenTheProviderCannotResolveTheFlag() {

        final FlagDecision decision = new OpenFeatureFlagProvider(client).evaluate(UNKNOWN_FLAG, FlagContext.EMPTY);

        assertThat(decision.enabled()).isFalse();
        assertThat(decision.reason()).isEqualTo(FlagReason.ERROR);
    }

    @Test
    void shouldEvaluateWithTenantScopedSubjectWithoutFailing() {

        final FlagDecision decision
            = new OpenFeatureFlagProvider(client).evaluate(ON_FLAG, FlagContext.forTenant(ACME));

        assertThat(decision.enabled()).isTrue();
    }

    @Test
    void shouldEvaluateWithAttributesWithoutFailing() {

        final FlagContext context
            = FlagContext.builder().targetingKey("user-42").tenant(ACME).attribute("plan", "premium").build();

        assertThat(new OpenFeatureFlagProvider(client).isEnabled(ON_FLAG, context)).isTrue();
    }
}
