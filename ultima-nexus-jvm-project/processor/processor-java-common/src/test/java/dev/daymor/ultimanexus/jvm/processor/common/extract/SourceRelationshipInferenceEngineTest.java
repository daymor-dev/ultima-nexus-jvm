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

package dev.daymor.ultimanexus.jvm.processor.common.extract;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceProperty;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceTypeRef;
import dev.daymor.ultimanexus.jvm.processor.source.SourceProperty;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies relationship inference over the language-neutral source model.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SourceRelationshipInferenceEngineTest {

    /** The qualified name of the framework's stack trigger. */
    private static final String STACK_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The qualified name of {@code @EntityConfig}. */
    private static final String ENTITY_CONFIG_FQN = "dev.daymor.ultimanexus.jvm.annotation.EntityConfig";

    /** The qualified name of the framework's relationship annotation. */
    private static final String RELATIONSHIP_FQN = "dev.daymor.ultimanexus.jvm.annotation.Relationship";

    /** The feature creating a parent with its children. */
    private static final String CREATE_WITH_CHILDREN = "CREATE_WITH_CHILDREN";

    /** The identifier type of the probed parent. */
    private static final String UUID_FQN = "java.util.UUID";

    /** The feature editing the ordered children of a parent in place. */
    private static final String CHILDREN_EDITOR = "CHILDREN_EDITOR";

    /** The qualified name of {@code @RestrictedField}. */
    private static final String RESTRICTED_FIELD_FQN = "dev.daymor.ultimanexus.jvm.annotation.RestrictedField";

    /** The qualified name of the target entity used by the probes. */
    private static final String CUSTOMER_FQN = "com.example.Customer";

    /** The qualified name of the type declaring the probed properties. */
    private static final String ORDER_FQN = "com.example.Order";

    /** The property name used by the single-reference probes. */
    private static final String CUSTOMER_FIELD = "customer";

    /** The property name used by the collection probes. */
    private static final String CUSTOMERS_FIELD = "customers";

    /** No extensions are registered, so only framework markers designate an entity. */
    private static final EntityGenerationExtensions NO_EXTENSIONS = EntityGenerationExtensions.empty();

    /** The collection type the one-to-many probes declare. */
    private static final String LIST_FQN = "java.util.List";

    /** The string type's qualified name. */
    private static final String STRING_FQN = "java.lang.String";

    /** An owner property's name. */
    private static final String OWNER_FIELD = "owner";

    /** The {@code @Relationship} attribute marking both sides as mapped. */
    private static final String BIDIRECTIONAL_ATTR = "bidirectional";

    /** The type declaring every probed property. */
    private static final FakeSourceType OWNER
        = FakeSourceType.of(ORDER_FQN, SourceShape.RECORD, List.of("id"), List.of());

    /** The {@code @Relationship} attribute naming the owning side's field. */
    private static final String MAPPED_BY_ATTR = "mappedBy";

    /** The {@code orderBy} attribute of {@code @Relationship}. */
    private static final String ORDER_BY_ATTR = "orderBy";

    /** The ordering property of the fixtures. */
    private static final String POSITION = "position";

    /** The {@code @Relationship} attribute listing the generated features. */
    private static final String GENERATE_ATTR = "generate";

    /** The read feature the inverse-side probes declare. */
    private static final String FIND = "FIND";

    /** The REST path the customer declares in the target-path probe. */
    private static final String CLIENTS_PATH = "/clients";

    /** The inverse collection the probes declare on the customer. */
    private static final String ORDERS_FIELD = "orders";

    private static FakeSourceType customerEntity() {

        return FakeSourceType.of(CUSTOMER_FQN, SourceShape.RECORD, List.of("id"), List.of())
            .withAnnotation(FakeSourceAnnotation.of(STACK_FQN));
    }

    private static SourceProperty referenceTo(final FakeSourceType target, final String fieldName) {

        return FakeSourceProperty.of(fieldName, target.qualifiedName())
            .ofType(new FakeSourceTypeRef(target.qualifiedName()).resolvingTo(target));
    }

    private static FakeSourceProperty collectionOf(final FakeSourceType target, final String fieldName) {

        return FakeSourceProperty.of(fieldName, LIST_FQN)
            .ofType(new FakeSourceTypeRef(LIST_FQN)
                .withTypeArguments(List.of(new FakeSourceTypeRef(target.qualifiedName()).resolvingTo(target))));
    }

    private static SourceProperty annotatedCollection(final FakeSourceAnnotation relationship) {

        return collectionOf(customerEntity(), CUSTOMERS_FIELD).withAnnotation(relationship);
    }

    @Nested
    class InferenceTests {

        @Test
        @DisplayName("Should infer a many-to-one from a single reference to an entity")
        void shouldInferManyToOneWhenPropertyReferencesEntity() {

            // Arrange
            final SourceProperty property = referenceTo(customerEntity(), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.type()).isEqualTo(RelationshipDescriptor.Type.MANY_TO_ONE);
            assertThat(result.inverseFieldName()).isEqualTo(CUSTOMER_FIELD);
        }

        @Test
        @DisplayName("Should infer a one-to-many from a collection of an entity")
        void shouldInferOneToManyWhenPropertyIsCollectionOfEntity() {

            // Arrange
            final SourceProperty property = collectionOf(customerEntity(), CUSTOMERS_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.type()).isEqualTo(RelationshipDescriptor.Type.ONE_TO_MANY);
            assertThat(result.cascade()).containsExactly("PERSIST", "MERGE");
        }

        @Test
        @DisplayName("Should carry the target's soft delete on a collection of a soft-deleting entity")
        void shouldCarryTargetSoftDeleteWhenCollectionTargetSoftDeletes() {

            // Arrange
            final FakeSourceType softDeleting
                = FakeSourceType.of(CUSTOMER_FQN, SourceShape.RECORD, List.of("id"), List.of())
                    .withAnnotation(FakeSourceAnnotation.of(STACK_FQN)
                        .with("entity", FakeSourceAnnotation.of(ENTITY_CONFIG_FQN).with("softDelete", true)));
            final SourceProperty property = collectionOf(softDeleting, CUSTOMERS_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.targetSoftDelete()).as("a link reads the target's table, which hides its trash").isTrue();
        }

        @Test
        @DisplayName("Should not carry a soft delete on a collection of an entity that hard-deletes")
        void shouldNotCarryTargetSoftDeleteWhenCollectionTargetHardDeletes() {

            // Arrange
            final SourceProperty property = collectionOf(customerEntity(), CUSTOMERS_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.targetSoftDelete()).isFalse();
        }

        @Test
        @DisplayName("Should infer nothing when the referenced type is not an entity")
        void shouldInferNothingWhenReferencedTypeIsNotEntity() {

            // Arrange
            final FakeSourceType plain = FakeSourceType.of(CUSTOMER_FQN, SourceShape.RECORD, List.of("id"), List.of());
            final SourceProperty property = referenceTo(plain, CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNull();
        }

        @Test
        @DisplayName("Should infer nothing for a scalar property")
        void shouldInferNothingWhenPropertyIsScalar() {

            // Arrange
            final SourceProperty property = FakeSourceProperty.of("code", STRING_FQN);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNull();
        }
    }

    @Nested
    class AttributeOverlayTests {

        @Test
        @DisplayName("Should resolve mappedBy to the inverse field when bidirectional and mappedBy is unset")
        void shouldResolveMappedByToInverseFieldWhenBidirectional() {

            // Arrange
            final SourceProperty property
                = annotatedCollection(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with(BIDIRECTIONAL_ATTR, true));

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.mappedBy()).isEqualTo(CUSTOMERS_FIELD);
        }

        @Test
        @DisplayName("Should keep an explicit mappedBy over the inverse field name")
        void shouldKeepExplicitMappedByWhenWritten() {

            // Arrange
            final String explicitMappedBy = OWNER_FIELD;
            final SourceProperty property = annotatedCollection(FakeSourceAnnotation.of(RELATIONSHIP_FQN)
                .with(BIDIRECTIONAL_ATTR, true)
                .with(MAPPED_BY_ATTR, explicitMappedBy));

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.mappedBy()).isEqualTo(explicitMappedBy);
        }

        @Test
        @DisplayName("Should keep the inferred type when the written type is the auto sentinel")
        void shouldKeepInferredTypeWhenWrittenTypeIsAuto() {

            // Arrange
            final SourceProperty property = FakeSourceProperty.of(CUSTOMER_FIELD, CUSTOMER_FQN)
                .ofType(new FakeSourceTypeRef(CUSTOMER_FQN).resolvingTo(customerEntity()))
                .withAnnotation(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with("type", "AUTO"));

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.type()).isEqualTo(RelationshipDescriptor.Type.MANY_TO_ONE);
        }

        @Test
        @DisplayName("Should default hateoasLink on and patchable off when neither is written")
        void shouldDefaultCodegenFlagsWhenNotWritten() {

            // Arrange
            final SourceProperty property = FakeSourceProperty.of(CUSTOMER_FIELD, CUSTOMER_FQN)
                .ofType(new FakeSourceTypeRef(CUSTOMER_FQN).resolvingTo(customerEntity()))
                .withAnnotation(FakeSourceAnnotation.of(RELATIONSHIP_FQN).with(BIDIRECTIONAL_ATTR, true));

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.hateoasLink()).isTrue();
            assertThat(result.patchable()).isFalse();
        }

        @Test
        @DisplayName("Should record on the parent's own collection that its children are edited in place")
        void shouldRecordTheChildrenEditorOnTheDeclaringCollection() {

            // Arrange
            final SourceProperty edited = annotatedCollection(
                FakeSourceAnnotation.of(RELATIONSHIP_FQN).with(GENERATE_ATTR, List.of(CHILDREN_EDITOR)));
            final SourceProperty plain = annotatedCollection(FakeSourceAnnotation.of(RELATIONSHIP_FQN));

            // Act
            final RelationshipDescriptor editedResult
                = SourceRelationshipInferenceEngine.detect(edited, OWNER, NO_EXTENSIONS);
            final RelationshipDescriptor plainResult
                = SourceRelationshipInferenceEngine.detect(plain, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(editedResult.codegen().childrenEditor()).isTrue();
            assertThat(plainResult.codegen().childrenEditor()).isFalse();
        }
    }

    @Nested
    class InverseReadsTests {

        private FakeSourceType customerDeclaring(final String elementFqn, final List<String> generate) {

            return customerDeclaring(elementFqn, generate, "");
        }

        private FakeSourceType customerDeclaring(
            final String elementFqn, final List<String> generate, final String orderBy) {

            return customerDeclaring(elementFqn, generate, orderBy, false);
        }

        private FakeSourceType customerDeclaring(
            final String elementFqn, final List<String> generate, final String orderBy, final boolean restricted) {

            FakeSourceAnnotation relationship = FakeSourceAnnotation.of(RELATIONSHIP_FQN)
                .with(MAPPED_BY_ATTR, CUSTOMER_FIELD)
                .with(GENERATE_ATTR, generate);

            if (!orderBy.isEmpty()) {

                relationship = relationship.with(ORDER_BY_ATTR, orderBy);
            }
            final FakeSourceProperty orders = FakeSourceProperty.of(ORDERS_FIELD, LIST_FQN)
                .ofType(new FakeSourceTypeRef(LIST_FQN).withTypeArguments(List.of(new FakeSourceTypeRef(elementFqn))))
                .withAnnotation(relationship);

            final List<FakeSourceProperty> properties = new ArrayList<>();

            properties.add(FakeSourceProperty.of("id", UUID_FQN));
            properties.add(orders);

            if (restricted) {

                properties.add(FakeSourceProperty.of("salary", STRING_FQN)
                    .withAnnotation(FakeSourceAnnotation.of(RESTRICTED_FIELD_FQN)));
            }

            return FakeSourceType.withProperties(CUSTOMER_FQN, SourceShape.RECORD, properties, List.of())
                .withAnnotation(FakeSourceAnnotation.of(STACK_FQN));
        }

        @Test
        @DisplayName("Should carry the reads the inverse side declared onto the side holding the key")
        void shouldCarryTheInverseSidesReadsWhenItMapsThisField() {

            // Arrange
            final SourceProperty property
                = referenceTo(customerDeclaring(ORDER_FQN, List.of(FIND, "COUNT")), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.inverseReads().fieldName()).isEqualTo(ORDERS_FIELD);
            assertThat(result.inverseReads().find()).isTrue();
            assertThat(result.inverseReads().count()).isTrue();
        }

        @Test
        @DisplayName("Should ignore an inverse collection of another type that names a field of the same name")
        void shouldIgnoreAnInverseThatPointsAtAnotherType() {

            // Arrange — a Review.customer would be mapped by a collection of Review, not of Order
            final SourceProperty property
                = referenceTo(customerDeclaring("com.example.Review", List.of(FIND)), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.inverseReads()).isEqualTo(InverseReads.NONE);
        }

        @Test
        @DisplayName("Should carry what the parent declared when it asks to be created with its children")
        void shouldCarryTheCreationTheParentDeclared() {

            // Arrange
            final SourceProperty property
                = referenceTo(customerDeclaring(ORDER_FQN, List.of(CREATE_WITH_CHILDREN)), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.inverseReads().creation()).isNotNull();
            assertThat(result.inverseReads().creation().collection()).isEqualTo(ORDERS_FIELD);
            assertThat(result.inverseReads().declared()).as("a creation asks for no read").isFalse();
        }

        @Test
        @DisplayName("Should carry what the parent declared when it asks for its children to be edited in place")
        void shouldCarryTheEditingTheParentDeclared() {

            // Arrange
            final SourceProperty property
                = referenceTo(customerDeclaring(ORDER_FQN, List.of(FIND, CHILDREN_EDITOR), POSITION), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.inverseReads().editing()).isNotNull();
            assertThat(result.inverseReads().editing().collection()).isEqualTo(ORDERS_FIELD);
            assertThat(result.inverseReads().editing().parentIdType().toString()).isEqualTo(UUID_FQN);
            assertThat(result.inverseReads().editing().accessorName())
                .isEqualTo("CustomerOrdersFrontendChildrenAccessor");
        }

        @Test
        @DisplayName("Should carry no editing when the parent did not ask for it")
        void shouldCarryNoEditingUnlessAsked() {

            // Arrange
            final SourceProperty property
                = referenceTo(customerDeclaring(ORDER_FQN, List.of(FIND), POSITION), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result.inverseReads().editing()).isNull();
        }

        @Test
        @DisplayName("Should note a parent restricting the write of a field, which a command could not check")
        void shouldNoteParentRestrictingTheWriteOfFields() {

            // Arrange
            final FakeSourceType restricting = customerDeclaring(ORDER_FQN, List.of(CREATE_WITH_CHILDREN), "", true);
            final SourceProperty plain
                = referenceTo(customerDeclaring(ORDER_FQN, List.of(CREATE_WITH_CHILDREN)), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor restrictedResult = SourceRelationshipInferenceEngine
                .detect(referenceTo(restricting, CUSTOMER_FIELD), OWNER, NO_EXTENSIONS);
            final RelationshipDescriptor plainResult
                = SourceRelationshipInferenceEngine.detect(plain, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(restrictedResult.inverseReads().creation().parentRestricted()).isTrue();
            assertThat(plainResult.inverseReads().creation().parentRestricted()).isFalse();
        }

        @Test
        @DisplayName("Should carry the order the parent declared for its children")
        void shouldCarryTheOrderTheParentDeclared() {

            // Arrange
            final SourceProperty property
                = referenceTo(customerDeclaring(ORDER_FQN, List.of(FIND), POSITION), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.inverseReads().orderBy()).isEqualTo(POSITION);
            assertThat(result.inverseReads().ordered()).isTrue();
        }

        @Test
        @DisplayName("Should ask for no creation when the parent declared only reads")
        void shouldAskForNoCreationWhenTheParentDeclaredOnlyReads() {

            // Arrange
            final SourceProperty property = referenceTo(customerDeclaring(ORDER_FQN, List.of(FIND)), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.inverseReads().creation()).isNull();
        }

        @Test
        @DisplayName("Should owe nothing when the inverse side declared a relationship but no read")
        void shouldOweNothingWhenTheInverseDeclaredNoRead() {

            // Arrange
            final SourceProperty property = referenceTo(customerDeclaring(ORDER_FQN, List.of()), CUSTOMER_FIELD);

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(property, OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.inverseReads().declared()).isFalse();
        }
    }

    @Nested
    class TargetAccessTests {

        /** The role the owned target admits to write. */
        private static final String LISTENER = "LISTENER";

        @Test
        @DisplayName("Should carry the owned target's name, owner column and write roles")
        void shouldCarryWhatActingOnOwnedTargetTakes() {

            // Arrange — a link to it changes that target's use, so it needs all three
            final FakeSourceType tag = FakeSourceType
                .withProperties(CUSTOMER_FQN, SourceShape.RECORD,
                    List.of(FakeSourceProperty.of(OWNER_FIELD, STRING_FQN)), List.of())
                .withAnnotation(FakeSourceAnnotation.of(STACK_FQN))
                .withAnnotation(
                    FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.OwnedBy").with("value", OWNER_FIELD))
                .withAnnotation(FakeSourceAnnotation.of("dev.daymor.ultimanexus.jvm.annotation.Secured")
                    .with("writeRoles", List.of(LISTENER)));

            // Act
            final RelationshipDescriptor result
                = SourceRelationshipInferenceEngine.detect(collectionOf(tag, CUSTOMERS_FIELD), OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.targetAccess().owned()).isTrue();
            assertThat(result.targetAccess().entityName()).isEqualTo("Customer");
            assertThat(result.targetAccess().ownerColumn()).isEqualTo("\"owner\"");
            assertThat(result.targetAccess().writeRoles()).containsExactly(LISTENER);
        }

        @Test
        @DisplayName("Should leave an unowned target unnarrowed")
        void shouldLeaveUnownedTargetUnnarrowed() {

            // Act
            final RelationshipDescriptor result = SourceRelationshipInferenceEngine
                .detect(referenceTo(customerEntity(), CUSTOMER_FIELD), OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull();
            assertThat(result.targetAccess()).isEqualTo(TargetAccess.NONE);
        }
    }

    @Nested
    class TargetRestPathTests {

        @Test
        @DisplayName("Should point at the path derived from the target's name when it declares none")
        void shouldCarryDerivedPathWhenTargetDeclaresNone() {

            // Act
            final RelationshipDescriptor result = SourceRelationshipInferenceEngine
                .detect(referenceTo(customerEntity(), CUSTOMER_FIELD), OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull().extracting(RelationshipDescriptor::targetRestPath).isEqualTo("/customers");
        }

        @Test
        @DisplayName("Should point at the path the target declares on its stack trigger")
        void shouldCarryDeclaredPathWhenTargetDeclaresOne() {

            // Arrange
            final FakeSourceType clients = FakeSourceType.of(CUSTOMER_FQN, SourceShape.RECORD, List.of(), List.of())
                .withAnnotation(FakeSourceAnnotation.of(STACK_FQN).with("path", CLIENTS_PATH));

            // Act
            final RelationshipDescriptor result = SourceRelationshipInferenceEngine
                .detect(collectionOf(clients, CUSTOMERS_FIELD), OWNER, NO_EXTENSIONS);

            // Assert
            assertThat(result).isNotNull().extracting(RelationshipDescriptor::targetRestPath).isEqualTo(CLIENTS_PATH);
        }
    }
}
