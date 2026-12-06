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

package dev.daymor.ultimanexus.jvm.processor.common.spi;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SpecialFieldsContribution} — verify
 * the {@link SpecialFieldsContribution#NONE} singleton semantics
 * and the {@link SpecialFieldsContribution#isEmpty()} helper.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SpecialFieldsContributionTest {

    @Test
    void shouldReportNoneInstanceAsEmpty() {

        // Act / Assert
        assertThat(SpecialFieldsContribution.NONE.isEmpty()).isTrue();
        assertThat(SpecialFieldsContribution.NONE.fields()).isEmpty();
        assertThat(SpecialFieldsContribution.NONE.getters()).isEmpty();
        assertThat(SpecialFieldsContribution.NONE.builderProperties()).isEmpty();
        assertThat(SpecialFieldsContribution.NONE.entityListeners()).isEmpty();
    }

    @Test
    void shouldReportEmptyWhenAllListsAreEmpty() {

        // Arrange
        final SpecialFieldsContribution contribution
            = new SpecialFieldsContribution(List.of(), List.of(), List.of(), List.of());

        // Assert
        assertThat(contribution.isEmpty()).isTrue();
    }

    @Test
    void shouldReportNotEmptyWhenAtLeastOneFieldPresent() {

        // Arrange
        final FieldSpec versionField = FieldSpec.builder(long.class, "version", Modifier.PRIVATE).build();
        final SpecialFieldsContribution contribution
            = new SpecialFieldsContribution(List.of(versionField), List.of(), List.of(), List.of());

        // Assert
        assertThat(contribution.isEmpty()).isFalse();
        assertThat(contribution.fields()).containsExactly(versionField);
    }

    @Test
    void shouldDefensivelyCopyLists() {

        // Arrange
        final FieldSpec field = FieldSpec.builder(String.class, "name", Modifier.PRIVATE).build();
        final MethodSpec getter = MethodSpec.methodBuilder("getName").returns(String.class).build();
        final ClassName listener = ClassName.get("com.example", "AuditListener");

        // Act
        final SpecialFieldsContribution contribution
            = new SpecialFieldsContribution(List.of(field), List.of(getter), List.of(), List.of(listener));

        // Assert — the stored collections are unmodifiable copies
        assertThat(contribution.fields()).containsExactly(field);
        assertThat(contribution.getters()).containsExactly(getter);
        assertThat(contribution.entityListeners()).containsExactly(listener);
    }
}
