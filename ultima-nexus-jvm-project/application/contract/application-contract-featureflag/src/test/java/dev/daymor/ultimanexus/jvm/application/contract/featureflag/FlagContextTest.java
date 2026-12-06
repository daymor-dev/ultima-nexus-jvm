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

package dev.daymor.ultimanexus.jvm.application.contract.featureflag;

import java.util.LinkedHashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FlagContext}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FlagContextTest {

    /** The tenant under test. */
    private static final String ACME = "acme";

    /** The subject identity under test. */
    private static final String USER = "user-42";

    /** The targeting attribute name under test. */
    private static final String PLAN = "plan";

    /** The targeting attribute value under test. */
    private static final String PREMIUM = "premium";

    @Test
    void shouldUseTenantAsTargetingKeyWhenBuiltForTenant() {

        final FlagContext context = FlagContext.forTenant(ACME);

        assertThat(context.targetingKey()).isEqualTo(ACME);
        assertThat(context.tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldFallBackToTenantWhenNoExplicitTargetingKeyIsPresent() {

        final FlagContext context = new FlagContext(null, ACME, Map.of());

        assertThat(context.effectiveTargetingKey()).contains(ACME);
    }

    @Test
    void shouldPreferExplicitTargetingKeyOverTenant() {

        final FlagContext context = FlagContext.builder().targetingKey(USER).tenant(ACME).build();

        assertThat(context.effectiveTargetingKey()).contains(USER);
    }

    @Test
    void shouldReportNoTargetingKeyWhenContextIsEmpty() {

        assertThat(FlagContext.EMPTY.effectiveTargetingKey()).isEmpty();
    }

    @Test
    void shouldExposeAttributeWhenPresent() {

        final FlagContext context = FlagContext.builder().attribute(PLAN, PREMIUM).build();

        assertThat(context.attribute(PLAN)).contains(PREMIUM);
        assertThat(context.attribute("absent")).isEmpty();
    }

    @Test
    void shouldPreserveAttributeInsertionOrder() {

        final FlagContext context
            = FlagContext.builder().attribute("z", "1").attribute("a", "2").attribute("m", "3").build();

        assertThat(context.attributes().keySet()).containsExactly("z", "a", "m");
    }

    @Test
    void shouldRejectMutationOfTheAttributesAfterConstruction() {

        final Map<String, String> source = new LinkedHashMap<>();
        source.put(PLAN, PREMIUM);
        final FlagContext context = new FlagContext(USER, null, source);

        source.put("added", "later");

        assertThat(context.attributes()).containsOnlyKeys(PLAN);
    }
}
