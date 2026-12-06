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

package dev.daymor.ultimanexus.jvm.processor.common.schema;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link BusinessKeyConfig}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BusinessKeyConfigTest {

    /** Field name used in single-field tests. */
    private static final String FIELD_EMAIL = "email";

    /** Second field name used in compound tests. */
    private static final String FIELD_TENANT = "tenantId";

    @Test
    void shouldBeEmptyWhenNoFields() {

        // Arrange / Act
        final BusinessKeyConfig config = BusinessKeyConfig.EMPTY;

        // Assert
        assertThat(config.isEmpty()).isTrue();
        assertThat(config.fieldNames()).isEmpty();
        assertThat(config.cached()).isFalse();
    }

    @Test
    void shouldContainDeclaredField() {

        // Arrange
        final BusinessKeyConfig config = new BusinessKeyConfig(List.of(FIELD_EMAIL), false);

        // Act / Assert
        assertThat(config.contains(FIELD_EMAIL)).isTrue();
        assertThat(config.contains("other")).isFalse();
    }

    @Test
    void shouldPreserveDeclarationOrder() {

        // Arrange / Act
        final BusinessKeyConfig config = new BusinessKeyConfig(List.of(FIELD_TENANT, FIELD_EMAIL), false);

        // Assert
        assertThat(config.fieldNames()).containsExactly(FIELD_TENANT, FIELD_EMAIL);
    }

    @Test
    void shouldExposeFieldsAsSet() {

        // Arrange
        final BusinessKeyConfig config = new BusinessKeyConfig(List.of(FIELD_TENANT, FIELD_EMAIL), true);

        // Act / Assert
        assertThat(config.asSet()).containsExactlyInAnyOrder(FIELD_TENANT, FIELD_EMAIL);
        assertThat(config.cached()).isTrue();
    }

    @Test
    void shouldDefensivelyCopyFieldNames() {

        // Arrange
        final List<String> mutable = new ArrayList<>();
        mutable.add(FIELD_EMAIL);
        final BusinessKeyConfig config = new BusinessKeyConfig(mutable, false);

        // Act
        mutable.add("injected");

        // Assert
        assertThat(config.fieldNames()).containsExactly(FIELD_EMAIL);
    }

    @Test
    void shouldRejectMutationOfReturnedList() {

        // Arrange
        final BusinessKeyConfig config = new BusinessKeyConfig(List.of(FIELD_EMAIL), false);

        // Act / Assert
        assertThatThrownBy(() -> config.fieldNames().add("mutated")).isInstanceOf(UnsupportedOperationException.class);
    }
}
