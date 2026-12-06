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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceTypeRef;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the neutral inverse-relationship resolver.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceInverseRelationshipResolverTest {

    /** The stack-generation annotation FQN, marking a type as an entity. */
    private static final String STACK_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The {@code @Relationship} annotation FQN. */
    private static final String RELATIONSHIP_FQN = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The {@code @Filter} annotation FQN. */
    private static final String FILTER_FQN = "dev.daymor.ultimanexus.jvm.annotation.Filter";

    /** The company entity's qualified name. */
    private static final String COMPANY_FQN = "com.example.Company";

    /** The department entity's qualified name. */
    private static final String DEPARTMENT_FQN = "com.example.Department";

    /** The owning-side field pointing at the company. */
    private static final String COMPANY_FIELD = "company";

    /** The auto-derived inverse path for a department owner. */
    private static final String DEPARTMENTS_PATH = "departments";

    /** The collection field a bidirectional company declares. */
    private static final String BRANCHES_FIELD = "branches";

    /** The set container's qualified name. */
    private static final String SET_FQN = "java.util.Set";

    private static FakeSourceType entity(final String qualifiedName, final FakeSourceProperty... properties) {

        return FakeSourceType.withProperties(qualifiedName, SourceShape.RECORD, List.of(properties), List.of())
            .withAnnotation(FakeSourceAnnotation.of(STACK_FQN));
    }

    private static FakeSourceProperty reference(final String fieldName, final FakeSourceType target) {

        return FakeSourceProperty.of(fieldName, target.qualifiedName())
            .ofType(new FakeSourceTypeRef(target.qualifiedName()).resolvingTo(target));
    }

    private static FakeSourceProperty collection(final String fieldName, final FakeSourceType element) {

        return FakeSourceProperty.of(fieldName, SET_FQN)
            .ofType(new FakeSourceTypeRef(SET_FQN)
                .withTypeArguments(List.of(new FakeSourceTypeRef(element.qualifiedName()).resolvingTo(element))));
    }

    private static EntityGenerationExtensions noExtensions() {

        return EntityGenerationExtensions.empty();
    }

    @Test
    @DisplayName("Should register an inverse on the target of a singular reference")
    void shouldRegisterInverseOnTargetOfSingularReference() {

        // Arrange
        final FakeSourceType company = entity(COMPANY_FQN);
        final FakeSourceType department = entity(DEPARTMENT_FQN, reference(COMPANY_FIELD, company));

        // Act
        final SourceInverseRelationshipResolver resolver
            = SourceInverseRelationshipResolver.scan(List.of(company, department), noExtensions());

        // Assert
        assertThat(resolver.inversesOf(company)).singleElement().satisfies(inverse -> {

            assertThat(inverse.ownerFieldName()).isEqualTo(COMPANY_FIELD);
            assertThat(inverse.inversePathName()).isEqualTo(DEPARTMENTS_PATH);
            assertThat(inverse.ownerSource().qualifiedName()).isEqualTo(DEPARTMENT_FQN);
        });
    }

    /**
     * The graph is keyed by qualified name precisely because a neutral type is
     * a per-call view with no {@code equals}. Looking the target up through a
     * freshly built, equal-but-not-identical type must still find the inverses.
     */
    @Test
    @DisplayName("Should find the inverses through a different instance of the same target type")
    void shouldFindInversesThroughDifferentInstanceOfSameTarget() {

        // Arrange
        final FakeSourceType company = entity(COMPANY_FQN);
        final FakeSourceType department = entity(DEPARTMENT_FQN, reference(COMPANY_FIELD, company));
        final SourceInverseRelationshipResolver resolver
            = SourceInverseRelationshipResolver.scan(List.of(company, department), noExtensions());

        // Act — a separate instance standing for the same declaration
        final List<SourceInverseRelationship> found = resolver.inversesOf(entity(COMPANY_FQN));

        // Assert
        assertThat(found).hasSize(1);
    }

    @Test
    @DisplayName("Should prefer the target's declared collection name over the auto-derived one")
    void shouldPreferDeclaredCollectionNameOverAutoDerived() {

        // Arrange
        final FakeSourceType company = entity(COMPANY_FQN);
        final FakeSourceType department = entity(DEPARTMENT_FQN, reference(COMPANY_FIELD, company));
        final FakeSourceType bidirectional = entity(COMPANY_FQN, collection(BRANCHES_FIELD, department));

        // Act
        final SourceInverseRelationshipResolver resolver
            = SourceInverseRelationshipResolver.scan(List.of(bidirectional, department), noExtensions());

        // Assert
        assertThat(resolver.inversesOf(bidirectional)).singleElement()
            .satisfies(inverse -> assertThat(inverse.inversePathName()).isEqualTo(BRANCHES_FIELD));
    }

    @Test
    @DisplayName("Should register no inverse for a mapped-by inverse-side component")
    void shouldRegisterNoInverseForMappedBySide() {

        // Arrange
        final FakeSourceType company = entity(COMPANY_FQN);
        final FakeSourceType department = entity(DEPARTMENT_FQN, reference(COMPANY_FIELD, company)
            .withAnnotation(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with("mappedBy", DEPARTMENTS_PATH)));

        // Act
        final SourceInverseRelationshipResolver resolver
            = SourceInverseRelationshipResolver.scan(List.of(company, department), noExtensions());

        // Assert
        assertThat(resolver.inversesOf(company)).isEmpty();
    }

    @Test
    @DisplayName("Should skip the inverse when registration is explicitly disabled")
    void shouldSkipInverseWhenRegistrationDisabled() {

        // Arrange
        final FakeSourceType company = entity(COMPANY_FQN);
        final FakeSourceType department = entity(DEPARTMENT_FQN, reference(COMPANY_FIELD, company)
            .withAnnotation(FakeSourceAnnotation.of(FILTER_FQN).with("inverseRegister", false)));

        // Act
        final SourceInverseRelationshipResolver resolver
            = SourceInverseRelationshipResolver.scan(List.of(company, department), noExtensions());

        // Assert
        assertThat(resolver.inversesOf(company)).isEmpty();
    }

    @Test
    @DisplayName("Should carry the deep-traversal flag onto the registered inverse")
    void shouldCarryDeepTraversalFlagOntoInverse() {

        // Arrange
        final FakeSourceType company = entity(COMPANY_FQN);
        final FakeSourceType department = entity(DEPARTMENT_FQN, reference(COMPANY_FIELD, company)
            .withAnnotation(FakeSourceAnnotation.of(FILTER_FQN).with("inverseTraversable", true)));

        // Act
        final SourceInverseRelationshipResolver resolver
            = SourceInverseRelationshipResolver.scan(List.of(company, department), noExtensions());

        // Assert
        assertThat(resolver.inversesOf(company)).singleElement()
            .satisfies(inverse -> assertThat(inverse.inverseTraversable()).isTrue());
    }

    @Test
    @DisplayName("Should report a conflict when two owners auto-derive the same inverse path")
    void shouldReportConflictWhenTwoOwnersDeriveSamePath() {

        // Arrange — two distinct owners with the same simple name derive the same path
        final FakeSourceType company = entity(COMPANY_FQN);
        final FakeSourceType first = entity("com.a.Department", reference(COMPANY_FIELD, company));
        final FakeSourceType second = entity("com.b.Department", reference(COMPANY_FIELD, company));

        // Act
        final SourceInverseRelationshipResolver resolver
            = SourceInverseRelationshipResolver.scan(List.of(company, first, second), noExtensions());

        // Assert
        assertThat(resolver.conflicts()).singleElement()
            .satisfies(conflict -> assertThat(conflict.conflictingPath()).isEqualTo(DEPARTMENTS_PATH));
        assertThat(resolver.inversesOf(company)).hasSize(1);
    }

    @Test
    @DisplayName("Should report an empty graph for a resolver that never scanned")
    void shouldReportEmptyGraphForEmptyResolver() {

        // Assert
        assertThat(SourceInverseRelationshipResolver.empty().inversesOf(entity(COMPANY_FQN))).isEmpty();
        assertThat(SourceInverseRelationshipResolver.empty().conflicts()).isEmpty();
    }

    @Test
    @DisplayName("Should register a many-to-many inverse from a collection-typed owner field")
    void shouldRegisterManyToManyInverseFromCollectionField() {

        // Arrange
        final FakeSourceType company = entity(COMPANY_FQN);
        final FakeSourceType department = entity(DEPARTMENT_FQN, collection("companies", company));

        // Act
        final SourceInverseRelationshipResolver resolver
            = SourceInverseRelationshipResolver.scan(List.of(company, department), noExtensions());

        // Assert
        assertThat(resolver.inversesOf(company)).singleElement()
            .satisfies(inverse -> assertThat(inverse.cardinality())
                .isEqualTo(SourceInverseRelationship.Cardinality.MANY_TO_MANY));
    }
}
