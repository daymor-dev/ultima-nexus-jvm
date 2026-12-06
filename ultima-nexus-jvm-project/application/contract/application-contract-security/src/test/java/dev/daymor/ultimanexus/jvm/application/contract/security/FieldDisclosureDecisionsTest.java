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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link FieldDisclosureDecisions}, the single rule
 * every output format consults before putting a restricted field in
 * front of a caller.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FieldDisclosureDecisionsTest {

    /** The role that lifts the restriction in these tests. */
    private static final String PAYROLL_ROLE = "PAYROLL";

    /** The restricted field's name. */
    private static final String SALARY_FIELD = "salary";

    private static Principal principal() {

        return new Principal("id", "name", Set.of(PAYROLL_ROLE), Map.of());
    }

    private static RuntimeRestrictedFieldConfig readRestricted(final MaskStrategy mask) {

        return new RuntimeRestrictedFieldConfig(Set.of(PAYROLL_ROLE), true, false, mask);
    }

    private static SecurityContextAccessor caller(final boolean authenticated, final boolean holdsRole) {

        return new SecurityContextAccessor() {

            @Override
            public Optional<Principal> currentPrincipal() {

                if (authenticated) {

                    return Optional.of(principal());
                }
                return Optional.empty();
            }

            @Override
            public boolean hasRole(final String role) {

                return holdsRole;
            }

            @Override
            public Set<String> currentRoles() {

                if (holdsRole) {

                    return Set.of(PAYROLL_ROLE);
                }
                return Set.of();
            }
        };
    }

    private static RestrictedFieldRegistry registryOf(final @Nullable RuntimeRestrictedFieldConfig config) {

        return dtoType -> {

            if (config == null) {

                return Map.of();
            }
            return Map.of(SALARY_FIELD, config);
        };
    }

    /**
     * A registry with nothing registered, for the cases that pass the
     * configuration in directly and never consult it.
     *
     * @return an empty registry.
     */
    private static RestrictedFieldRegistry emptyRegistry() {

        return registryOf(null);
    }

    @Test
    void shouldDiscloseWhenFieldCarriesNoRestriction() {

        // Arrange
        final FieldDisclosureDecisions decisions = new FieldDisclosureDecisions(emptyRegistry(), caller(true, false));

        // Act
        final FieldDisclosure disclosure = decisions.decide(null);

        // Assert
        assertThat(disclosure).isEqualTo(FieldDisclosure.VISIBLE);
    }

    @Test
    void shouldDiscloseWhenRestrictionAppliesOnlyToWrites() {

        // Arrange
        final FieldDisclosureDecisions decisions = new FieldDisclosureDecisions(emptyRegistry(), caller(true, false));
        final RuntimeRestrictedFieldConfig writeOnly
            = new RuntimeRestrictedFieldConfig(Set.of(PAYROLL_ROLE), false, true, MaskStrategy.FULL);

        // Act
        final FieldDisclosure disclosure = decisions.decide(writeOnly);

        // Assert
        assertThat(disclosure).isEqualTo(FieldDisclosure.VISIBLE);
    }

    @Test
    void shouldDiscloseWhenPrincipalHoldsRequiredRole() {

        // Arrange
        final FieldDisclosureDecisions decisions = new FieldDisclosureDecisions(emptyRegistry(), caller(true, true));

        // Act
        final FieldDisclosure disclosure = decisions.decide(readRestricted(MaskStrategy.FULL));

        // Assert
        assertThat(disclosure).isEqualTo(FieldDisclosure.VISIBLE);
    }

    @Test
    void shouldMaskWhenPrincipalLacksRoleAndStrategyRenders() {

        // Arrange
        final FieldDisclosureDecisions decisions = new FieldDisclosureDecisions(emptyRegistry(), caller(true, false));

        // Act
        final FieldDisclosure disclosure = decisions.decide(readRestricted(MaskStrategy.LAST_FOUR));

        // Assert
        assertThat(disclosure).isEqualTo(FieldDisclosure.MASKED);
    }

    @Test
    void shouldHideWhenPrincipalLacksRoleAndStrategyExcludes() {

        // Arrange
        final FieldDisclosureDecisions decisions = new FieldDisclosureDecisions(emptyRegistry(), caller(true, false));

        // Act
        final FieldDisclosure disclosure = decisions.decide(readRestricted(MaskStrategy.EXCLUDE));

        // Assert
        assertThat(disclosure).isEqualTo(FieldDisclosure.HIDDEN);
    }

    @Test
    void shouldNotDiscloseToUnauthenticatedCaller() {

        // Arrange
        final FieldDisclosureDecisions decisions = new FieldDisclosureDecisions(emptyRegistry(), caller(false, false));

        // Act
        final FieldDisclosure disclosure = decisions.decide(readRestricted(MaskStrategy.FULL));

        // Assert
        assertThat(disclosure).isEqualTo(FieldDisclosure.MASKED);
    }

    @Test
    void shouldResolveConfigFromRegistryWhenDecidingByFieldName() {

        // Arrange
        final FieldDisclosureDecisions decisions
            = new FieldDisclosureDecisions(registryOf(readRestricted(MaskStrategy.EXCLUDE)), caller(false, false));

        // Act
        final FieldDisclosure disclosure = decisions.decide(String.class, SALARY_FIELD);

        // Assert
        assertThat(disclosure).isEqualTo(FieldDisclosure.HIDDEN);
    }

    @Test
    void shouldReportMaskStrategyForRestrictedField() {

        // Arrange
        final FieldDisclosureDecisions decisions
            = new FieldDisclosureDecisions(registryOf(readRestricted(MaskStrategy.LAST_FOUR)), caller(true, false));

        // Act
        final MaskStrategy mask = decisions.maskOf(String.class, SALARY_FIELD);

        // Assert
        assertThat(mask).isEqualTo(MaskStrategy.LAST_FOUR);
    }
}
