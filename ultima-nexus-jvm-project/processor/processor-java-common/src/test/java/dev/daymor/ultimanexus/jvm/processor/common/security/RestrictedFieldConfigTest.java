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

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link RestrictedFieldConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RestrictedFieldConfigTest {

    /** Sample role used across tests. */
    private static final String ADMIN_ROLE = "ADMIN";

    @Test
    void shouldRejectNullRoles() {

        assertThatThrownBy(() -> new RestrictedFieldConfig(null, true, true, MaskStrategy.EXCLUDE))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("roles");
    }

    @Test
    void shouldRejectNullMask() {

        assertThatThrownBy(() -> new RestrictedFieldConfig(List.of(ADMIN_ROLE), true, true, null))
            .isInstanceOf(NullPointerException.class)
            .hasMessageContaining("mask");
    }

    @Test
    void shouldDefensivelyCopyRolesSoSourceMutationsDoNotLeak() {

        final List<String> source = new ArrayList<>(List.of(ADMIN_ROLE));
        final RestrictedFieldConfig config = new RestrictedFieldConfig(source, true, true, MaskStrategy.LAST_FOUR);

        source.add("OPS");

        assertThat(config.roles()).containsExactly(ADMIN_ROLE);
    }

    @Test
    void shouldRetainAllAttributesVerbatim() {

        final RestrictedFieldConfig config
            = new RestrictedFieldConfig(List.of(ADMIN_ROLE), true, false, MaskStrategy.LAST_FOUR);

        assertThat(config.roles()).containsExactly(ADMIN_ROLE);
        assertThat(config.onRead()).isTrue();
        assertThat(config.onWrite()).isFalse();
        assertThat(config.mask()).isEqualTo(MaskStrategy.LAST_FOUR);
    }
}
