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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CustomDependency;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceMethod;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the language-neutral custom-base-type resolver: which declarations
 * count as a custom base, and which of their methods are read as injected
 * dependencies.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CustomBaseTypeResolverTest {

    /** The suffix a base type of this layer carries. */
    private static final String LAYER_SUFFIX = "Service";

    /** The declaration under test. */
    private static final String BASE_FQN = "com.example.OrderService";

    /** The declaration's simple name, which carries the layer suffix. */
    private static final String BASE_SIMPLE_NAME = "OrderService";

    /** The type a detected dependency accessor returns. */
    private static final String DEPENDENCY_TYPE = "com.example.AuditLog";

    /** The value meaning the entity attribute was not written. */
    private static final String NO_ENTITY_ATTR = "";

    private static FakeSourceType base(final SourceShape shape, final FakeSourceMethod... methods) {

        return FakeSourceType.of(BASE_FQN, shape, List.of(), List.of(methods));
    }

    @Test
    @DisplayName("Should treat an interface whose name carries the layer suffix as a custom base")
    void shouldTreatSuffixedInterfaceAsCustomBase() {

        // Arrange
        final FakeSourceType type = base(SourceShape.INTERFACE);

        // Act
        final boolean custom
            = CustomBaseTypeResolver.isCustomBase(type, NO_ENTITY_ATTR, BASE_SIMPLE_NAME, LAYER_SUFFIX);

        // Assert
        assertThat(custom).isTrue();
    }

    @Test
    @DisplayName("Should treat an abstract class whose name carries the layer suffix as a custom base")
    void shouldTreatSuffixedAbstractClassAsCustomBase() {

        // Arrange
        final FakeSourceType type = base(SourceShape.ABSTRACT_CLASS);

        // Act
        final boolean custom
            = CustomBaseTypeResolver.isCustomBase(type, NO_ENTITY_ATTR, BASE_SIMPLE_NAME, LAYER_SUFFIX);

        // Assert
        assertThat(custom).isTrue();
    }

    @Test
    @DisplayName("Should not treat a concrete class as a custom base")
    void shouldNotTreatConcreteClassAsCustomBase() {

        // Arrange
        final FakeSourceType type = base(SourceShape.CONCRETE_CLASS);

        // Act
        final boolean custom
            = CustomBaseTypeResolver.isCustomBase(type, NO_ENTITY_ATTR, BASE_SIMPLE_NAME, LAYER_SUFFIX);

        // Assert
        assertThat(custom).isFalse();
    }

    @Test
    @DisplayName("Should treat any declaration naming an entity attribute as a custom base")
    void shouldTreatDeclaredEntityAttributeAsCustomBase() {

        // Arrange
        final FakeSourceType type = base(SourceShape.CONCRETE_CLASS);

        // Act
        final boolean custom = CustomBaseTypeResolver.isCustomBase(type, "com.example.Order", "Anything", LAYER_SUFFIX);

        // Assert
        assertThat(custom).isTrue();
    }

    @Test
    @DisplayName("Should read an abstract no-argument getter as a custom dependency")
    void shouldReadAbstractGetterAsCustomDependency() {

        // Arrange
        final FakeSourceType type
            = base(SourceShape.INTERFACE, FakeSourceMethod.of("getAuditLog", DEPENDENCY_TYPE).asAbstract());

        // Act
        final List<CustomDependency> dependencies = CustomBaseTypeResolver.detectCustomDependencies(type);

        // Assert
        assertThat(dependencies).singleElement()
            .satisfies(dependency -> assertThat(dependency.fieldName()).isEqualTo("auditLog"));
    }

    @Test
    @DisplayName("Should ignore a method that is not abstract, returns void, or is not a getter")
    void shouldIgnoreMethodsThatAreNotDependencyAccessors() {

        // Arrange
        final FakeSourceType type = base(SourceShape.INTERFACE, FakeSourceMethod.of("getConcrete", DEPENDENCY_TYPE),
            FakeSourceMethod.of("getNothing", "void").asAbstract(),
            FakeSourceMethod.of("computeTotal", DEPENDENCY_TYPE).asAbstract());

        // Act
        final List<CustomDependency> dependencies = CustomBaseTypeResolver.detectCustomDependencies(type);

        // Assert
        assertThat(dependencies).isEmpty();
    }
}
