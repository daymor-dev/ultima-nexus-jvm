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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceTypeRef;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral type-argument reader, which answers "what did this type
 * bind the target interface's type parameter to".
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceTypeHierarchyReaderTest {

    /** The interface whose type argument is being resolved. */
    private static final String IDENTIFIABLE_FQN = "com.example.Identifiable";

    /** An interface the hierarchy walks through but never matches. */
    private static final String UNRELATED_FQN = "com.example.Unrelated";

    /** The type under test. */
    private static final String COMPANY_FQN = "com.example.Company";

    /** An intermediate type in the hierarchy. */
    private static final String BASE_FQN = "com.example.BaseEntity";

    /** The bound type argument. */
    private static final String UUID_FQN = "java.util.UUID";

    /** The expected resolved type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    private static FakeSourceType type(final String qualifiedName) {

        return FakeSourceType.of(qualifiedName, SourceShape.RECORD, List.of(), List.of());
    }

    private static FakeSourceTypeRef identifiableOf(final String argumentFqn) {

        return new FakeSourceTypeRef(IDENTIFIABLE_FQN).withTypeArguments(List.of(new FakeSourceTypeRef(argumentFqn)));
    }

    @Test
    @DisplayName("Should resolve the argument bound directly on the implemented interface")
    void shouldResolveDirectlyBoundArgument() {

        // Arrange
        final FakeSourceType company = type(COMPANY_FQN).withInterfaces(List.of(identifiableOf(UUID_FQN)));

        // Assert
        assertThat(SourceTypeHierarchyReader.resolveTypeArgument(company, IDENTIFIABLE_FQN, 0)).isEqualTo(UUID_TYPE);
    }

    @Test
    @DisplayName("Should report nothing when the target interface is absent from the hierarchy")
    void shouldReportNothingWhenTargetAbsent() {

        // Arrange
        final FakeSourceType company = type(COMPANY_FQN).withInterfaces(List.of(new FakeSourceTypeRef(UNRELATED_FQN)));

        // Assert
        assertThat(SourceTypeHierarchyReader.resolveTypeArgument(company, IDENTIFIABLE_FQN, 0)).isNull();
    }

    @Test
    @DisplayName("Should resolve the argument through an inherited interface")
    void shouldResolveThroughInheritedInterface() {

        // Arrange
        final FakeSourceType base = type(BASE_FQN).withInterfaces(List.of(identifiableOf(UUID_FQN)));
        final FakeSourceType company
            = type(COMPANY_FQN).withInterfaces(List.of(new FakeSourceTypeRef(BASE_FQN).resolvingTo(base)));

        // Assert
        assertThat(SourceTypeHierarchyReader.resolveTypeArgument(company, IDENTIFIABLE_FQN, 0)).isEqualTo(UUID_TYPE);
    }

    @Test
    @DisplayName("Should resolve the argument through the superclass")
    void shouldResolveThroughSuperclass() {

        // Arrange
        final FakeSourceType base = type(BASE_FQN).withInterfaces(List.of(identifiableOf(UUID_FQN)));
        final FakeSourceType company
            = type(COMPANY_FQN).withSuperclass(new FakeSourceTypeRef(BASE_FQN).resolvingTo(base));

        // Assert
        assertThat(SourceTypeHierarchyReader.resolveTypeArgument(company, IDENTIFIABLE_FQN, 0)).isEqualTo(UUID_TYPE);
    }

    @Test
    @DisplayName("Should report nothing when the requested index exceeds the bound arguments")
    void shouldReportNothingWhenIndexOutOfRange() {

        // Arrange
        final FakeSourceType company = type(COMPANY_FQN).withInterfaces(List.of(identifiableOf(UUID_FQN)));

        // Assert
        assertThat(SourceTypeHierarchyReader.resolveTypeArgument(company, IDENTIFIABLE_FQN, 1)).isNull();
    }
}
