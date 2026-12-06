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

package dev.daymor.ultimanexus.jvm.processor.common.security;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SecurityPreAuthConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityPreAuthConfigTest {

    /** Sample SpEL expression for the save slot. */
    private static final String SAVE_SPEL = "hasRole('ADMIN')";

    @Nested
    class FactoryDefaults {

        @Test
        void shouldReturnAllEmptySlotsWhenNone() {

            final SecurityPreAuthConfig config = SecurityPreAuthConfig.none();

            assertThat(config.findById()).isEmpty();
            assertThat(config.findAll()).isEmpty();
            assertThat(config.save()).isEmpty();
            assertThat(config.updateById()).isEmpty();
            assertThat(config.patchById()).isEmpty();
            assertThat(config.deleteById()).isEmpty();
            assertThat(config.hasAnyExpression()).isFalse();
        }

        @Test
        void shouldReturnSameNoneInstanceAcrossCalls() {

            assertThat(SecurityPreAuthConfig.none()).isSameAs(SecurityPreAuthConfig.none());
        }
    }

    @Nested
    class CanonicalConstructorInvariants {

        @Test
        void shouldRejectNullFindById() {

            assertThatThrownBy(() -> new SecurityPreAuthConfig(null, "", "", "", "", ""))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("findById");
        }

        @Test
        void shouldRejectNullSave() {

            assertThatThrownBy(() -> new SecurityPreAuthConfig("", "", null, "", "", ""))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("save");
        }
    }

    @Nested
    class HasAnyExpression {

        @Test
        void shouldReportTrueWhenSingleSlotSet() {

            final SecurityPreAuthConfig config = new SecurityPreAuthConfig("", "", SAVE_SPEL, "", "", "");

            assertThat(config.hasAnyExpression()).isTrue();
            assertThat(config.hasSave()).isTrue();
            assertThat(config.hasFindById()).isFalse();
        }

        @Test
        void shouldReportFalseWhenAllSlotsEmpty() {

            final SecurityPreAuthConfig config = new SecurityPreAuthConfig("", "", "", "", "", "");

            assertThat(config.hasAnyExpression()).isFalse();
        }
    }
}
