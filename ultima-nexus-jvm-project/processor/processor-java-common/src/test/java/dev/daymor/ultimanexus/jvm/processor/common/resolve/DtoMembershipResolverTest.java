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

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.DtoTarget;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoFieldOverride;
import dev.daymor.ultimanexus.jvm.processor.common.DtoMembership;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DtoMembershipResolver}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DtoMembershipResolverTest {

    /** The declaration validation errors are reported against. */
    private static final FakeSourceType SOURCE
        = FakeSourceType.of("com.example.Widget", SourceShape.RECORD, List.of(), List.of());

    /** The id field name used across tests. */
    private static final String ID_FIELD = "id";

    /** The version field name used across tests. */
    private static final String VERSION_FIELD = "version";

    /** The name field name used across tests. */
    private static final String NAME_FIELD = "name";

    /** The created-at field name used across tests. */
    private static final String CREATED_AT_FIELD = "createdAt";

    /** Marker-annotation example package used across tests. */
    private static final String EXAMPLE_PACKAGE = "example";

    /** A computed-property name reused across tests. */
    private static final String COMPUTED_FIELD = "computed";

    /** An entity-only field name reused across tests. */
    private static final String INTERNAL_KEY_FIELD = "internalKey";

    /** A write-only field name reused across tests. */
    private static final String PASSWORD_FIELD = "password";

    /** An entity-only score field name reused across tests. */
    private static final String INTERNAL_SCORE_FIELD = "internalScore";

    /** A first sample field name reused across tests. */
    private static final String FIRST_FIELD = "first";

    /** A second sample field name reused across tests. */
    private static final String SECOND_FIELD = "second";

    /** A collection-relationship field name reused across tests. */
    private static final String TAGS_FIELD = "tags";

    /** A to-one relationship field name reused across tests. */
    private static final String PARENT_FIELD = "parent";

    /** Default DtoConfig used when the test does not exercise mode-NONE. */
    private static final DtoConfig DEFAULT_CONFIG = DtoConfig.DEFAULT;

    /** {@code @Version} marker (simple-name match) used across tests. */
    private static final AnnotationSpec VERSION_ANNOTATION
        = AnnotationSpec.builder(ClassName.get(EXAMPLE_PACKAGE, "Version")).build();

    /** {@code @CreatedDate} marker used across tests. */
    private static final AnnotationSpec CREATED_DATE_ANNOTATION
        = AnnotationSpec.builder(ClassName.get(EXAMPLE_PACKAGE, "CreatedDate")).build();

    /** {@code @Formula} marker used across tests. */
    private static final AnnotationSpec FORMULA_ANNOTATION
        = AnnotationSpec.builder(ClassName.get(EXAMPLE_PACKAGE, "Formula")).build();

    /** ClassName of the source element used in compile-error reporting tests. */
    private static final TypeName STRING_TYPE = TypeName.get(String.class);

    /** ClassName of the long type used in tests. */
    private static final TypeName LONG_TYPE = TypeName.get(Long.class);

    /** ClassName of the instant type used in tests. */
    private static final TypeName INSTANT_TYPE = ClassName.get("java.time", "Instant");

    private static PropertyDescriptor scalarProp(final String name) {

        return new PropertyDescriptor(name, STRING_TYPE, List.of(), false, false, false, null);
    }

    private static PropertyDescriptor idProp() {

        return new PropertyDescriptor(ID_FIELD, ClassName.get("java.util", "UUID"), List.of(), false, false, false,
            null);
    }

    private static PropertyDescriptor versionProp() {

        return new PropertyDescriptor(VERSION_FIELD, LONG_TYPE, List.of(VERSION_ANNOTATION), false, false, false, null);
    }

    private static PropertyDescriptor createdAtProp() {

        return new PropertyDescriptor(CREATED_AT_FIELD, INSTANT_TYPE, List.of(CREATED_DATE_ANNOTATION), false, false,
            false, null);
    }

    private static PropertyDescriptor formulaProp(final String name) {

        return new PropertyDescriptor(name, STRING_TYPE, List.of(FORMULA_ANNOTATION), false, false, false, null);
    }

    private static PropertyDescriptor relationshipProp(final String name, final RelationshipDescriptor.Type type) {

        final ClassName targetEntity = ClassName.get(EXAMPLE_PACKAGE, "TagEntity");
        final ClassName targetSource = ClassName.get(EXAMPLE_PACKAGE, "Tag");
        final RelationshipDescriptor relationship
            = RelationshipDescriptor.simple(type, targetEntity, targetSource, "owner");
        return new PropertyDescriptor(name, targetSource, List.of(), false, false, false, relationship);
    }

    private static DtoMembership resolveWithoutReporting(
        final List<PropertyDescriptor> props, final Map<String, DtoFieldOverride> overrides) {

        return DtoMembershipResolver.resolve(props, ID_FIELD, Set.of(), overrides, DEFAULT_CONFIG,
            DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED, DtoMembershipResolver.Reporting.none());
    }

    @Nested
    class AutoDefaults {

        @Test
        void shouldIncludeIdFieldInResponseAndPatchAndSingle() {

            final DtoMembership membership
                = resolveWithoutReporting(List.of(idProp(), scalarProp(NAME_FIELD)), Map.of());

            assertThat(membership.byField().get(ID_FIELD)).containsExactlyInAnyOrder(DtoTarget.RESPONSE,
                DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE);
        }

        @Test
        void shouldExcludeIdFieldFromRequest() {

            final DtoMembership membership = resolveWithoutReporting(List.of(idProp()), Map.of());

            assertThat(membership.includesIn(ID_FIELD, DtoTarget.REQUEST)).isFalse();
        }

        @Test
        void shouldIncludeVersionFieldInResponseAndPatchAndSingle() {

            final DtoMembership membership = resolveWithoutReporting(List.of(versionProp()), Map.of());

            assertThat(membership.byField().get(VERSION_FIELD)).containsExactlyInAnyOrder(DtoTarget.RESPONSE,
                DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE);
        }

        @Test
        void shouldIncludeAuditingFieldInResponseAndSingleOnly() {

            final DtoMembership membership = resolveWithoutReporting(List.of(createdAtProp()), Map.of());

            assertThat(membership.byField().get(CREATED_AT_FIELD)).containsExactlyInAnyOrder(DtoTarget.RESPONSE,
                DtoTarget.SINGLE);
        }

        @Test
        void shouldIncludeFormulaFieldInResponseAndSingleOnly() {

            final DtoMembership membership = resolveWithoutReporting(List.of(formulaProp(COMPUTED_FIELD)), Map.of());

            assertThat(membership.byField().get(COMPUTED_FIELD)).containsExactlyInAnyOrder(DtoTarget.RESPONSE,
                DtoTarget.SINGLE);
        }

        @Test
        void shouldExcludeEntityOnlyFieldFromEveryTarget() {

            final DtoMembership membership
                = DtoMembershipResolver.resolve(List.of(scalarProp(INTERNAL_KEY_FIELD), scalarProp(NAME_FIELD)),
                    ID_FIELD, Set.of(INTERNAL_KEY_FIELD), Map.of(), DEFAULT_CONFIG,
                    DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED, DtoMembershipResolver.Reporting.none());

            assertThat(membership.byField().get(INTERNAL_KEY_FIELD)).isEmpty();
            assertThat(membership.byField().get(NAME_FIELD)).containsExactlyInAnyOrderElementsOf(
                EnumSet.of(DtoTarget.REQUEST, DtoTarget.RESPONSE, DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE));
        }

        @Test
        void shouldIncludePlainFieldInEveryConcreteTarget() {

            final DtoMembership membership = resolveWithoutReporting(List.of(scalarProp(NAME_FIELD)), Map.of());

            assertThat(membership.byField().get(NAME_FIELD)).containsExactlyInAnyOrderElementsOf(
                EnumSet.of(DtoTarget.REQUEST, DtoTarget.RESPONSE, DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE));
        }

        @Test
        void shouldExcludeManyToManyRelationshipFromEveryTarget() {

            final DtoMembership membership = resolveWithoutReporting(
                List.of(relationshipProp(TAGS_FIELD, RelationshipDescriptor.Type.MANY_TO_MANY)), Map.of());

            assertThat(membership.byField().get(TAGS_FIELD)).isEmpty();
        }

        @Test
        void shouldExcludeOneToManyRelationshipFromEveryTarget() {

            final DtoMembership membership = resolveWithoutReporting(
                List.of(relationshipProp(TAGS_FIELD, RelationshipDescriptor.Type.ONE_TO_MANY)), Map.of());

            assertThat(membership.byField().get(TAGS_FIELD)).isEmpty();
        }

        @Test
        void shouldKeepManyToOneReferenceInEveryConcreteTarget() {

            final DtoMembership membership = resolveWithoutReporting(
                List.of(relationshipProp(PARENT_FIELD, RelationshipDescriptor.Type.MANY_TO_ONE)), Map.of());

            assertThat(membership.byField().get(PARENT_FIELD)).containsExactlyInAnyOrderElementsOf(
                EnumSet.of(DtoTarget.REQUEST, DtoTarget.RESPONSE, DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE));
        }
    }

    @Nested
    class OverrideApplication {

        @Test
        void shouldApplyReadOnlyShorthand() {

            final DtoFieldOverride override = new DtoFieldOverride(Set.of(), Set.of(), true, false);

            final DtoMembership membership
                = resolveWithoutReporting(List.of(scalarProp(NAME_FIELD)), Map.of(NAME_FIELD, override));

            assertThat(membership.byField().get(NAME_FIELD)).containsExactlyInAnyOrder(DtoTarget.RESPONSE,
                DtoTarget.SINGLE);
        }

        @Test
        void shouldApplyWriteOnlyShorthand() {

            final DtoFieldOverride override = new DtoFieldOverride(Set.of(), Set.of(), false, true);

            final DtoMembership membership
                = resolveWithoutReporting(List.of(scalarProp(PASSWORD_FIELD)), Map.of(PASSWORD_FIELD, override));

            assertThat(membership.byField().get(PASSWORD_FIELD)).containsExactlyInAnyOrder(DtoTarget.REQUEST,
                DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE);
        }

        @Test
        void shouldApplyExplicitOnlyAllowList() {

            final DtoFieldOverride override
                = new DtoFieldOverride(EnumSet.of(DtoTarget.REQUEST), Set.of(), false, false);

            final DtoMembership membership
                = resolveWithoutReporting(List.of(scalarProp(NAME_FIELD)), Map.of(NAME_FIELD, override));

            assertThat(membership.byField().get(NAME_FIELD)).containsExactly(DtoTarget.REQUEST);
        }

        @Test
        void shouldApplyExplicitExcludeRemovingFromAutoDefault() {

            final DtoFieldOverride override
                = new DtoFieldOverride(Set.of(), EnumSet.of(DtoTarget.REQUEST), false, false);

            final DtoMembership membership
                = resolveWithoutReporting(List.of(scalarProp(NAME_FIELD)), Map.of(NAME_FIELD, override));

            assertThat(membership.byField().get(NAME_FIELD)).containsExactlyInAnyOrder(DtoTarget.RESPONSE,
                DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE);
        }

        @Test
        void shouldTreatOnlyNoneAsEmptySet() {

            final DtoFieldOverride override = new DtoFieldOverride(EnumSet.of(DtoTarget.NONE), Set.of(), false, false);

            final DtoMembership membership = resolveWithoutReporting(List.of(scalarProp(INTERNAL_SCORE_FIELD)),
                Map.of(INTERNAL_SCORE_FIELD, override));

            assertThat(membership.byField().get(INTERNAL_SCORE_FIELD)).isEmpty();
        }

        @Test
        void shouldExpandOnlyAllToEveryConcreteTarget() {

            final DtoFieldOverride override = new DtoFieldOverride(EnumSet.of(DtoTarget.ALL), Set.of(), false, false);

            final DtoMembership membership
                = resolveWithoutReporting(List.of(scalarProp(NAME_FIELD)), Map.of(NAME_FIELD, override));

            assertThat(membership.byField().get(NAME_FIELD)).containsExactlyInAnyOrderElementsOf(
                EnumSet.of(DtoTarget.REQUEST, DtoTarget.RESPONSE, DtoTarget.PATCH_REQUEST, DtoTarget.SINGLE));
        }
    }

    @Nested
    class ValidationRules {

        @Test
        void shouldErrorWhenOnlyAndExcludeBothNonDefault() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final DtoFieldOverride override
                = new DtoFieldOverride(EnumSet.of(DtoTarget.RESPONSE), EnumSet.of(DtoTarget.REQUEST), false, false);

            DtoMembershipResolver.resolve(List.of(scalarProp(NAME_FIELD)), ID_FIELD, Set.of(),
                Map.of(NAME_FIELD, override), DEFAULT_CONFIG, DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
                new DtoMembershipResolver.Reporting(SOURCE, environment));

            assertThat(environment.recorded().errors()).singleElement()
                .asString()
                .contains("cannot set both 'only' and 'exclude'");
        }

        @Test
        void shouldErrorWhenReadOnlyAndWriteOnlyBothTrue() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final DtoFieldOverride override = new DtoFieldOverride(Set.of(), Set.of(), true, true);

            DtoMembershipResolver.resolve(List.of(scalarProp(NAME_FIELD)), ID_FIELD, Set.of(),
                Map.of(NAME_FIELD, override), DEFAULT_CONFIG, DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
                new DtoMembershipResolver.Reporting(SOURCE, environment));

            assertThat(environment.recorded().errors()).hasSize(1);
        }

        @Test
        void shouldErrorWhenOnlyNoneOnIdField() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final DtoFieldOverride override = new DtoFieldOverride(EnumSet.of(DtoTarget.NONE), Set.of(), false, false);

            DtoMembershipResolver.resolve(List.of(idProp()), ID_FIELD, Set.of(), Map.of(ID_FIELD, override),
                DEFAULT_CONFIG, DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
                new DtoMembershipResolver.Reporting(SOURCE, environment));

            assertThat(environment.recorded().errors()).singleElement().asString().contains("id field");
        }

        @Test
        void shouldErrorWhenOnlyRequestOnVersionField() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final DtoFieldOverride override
                = new DtoFieldOverride(EnumSet.of(DtoTarget.REQUEST), Set.of(), false, false);

            DtoMembershipResolver.resolve(List.of(versionProp()), ID_FIELD, Set.of(), Map.of(VERSION_FIELD, override),
                DEFAULT_CONFIG, DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
                new DtoMembershipResolver.Reporting(SOURCE, environment));

            assertThat(environment.recorded().errors()).singleElement().asString().contains("@Version field");
        }

        @Test
        void shouldErrorWhenDtoFieldPresentInNoneModeType() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();
            final DtoConfig noneMode
                = new DtoConfig(DtoConfig.Mode.NONE, DtoConfig.UserSuppliedClasses.NONE, ValidationGroupsConfig.NONE);
            final DtoFieldOverride override = new DtoFieldOverride(Set.of(), Set.of(), true, false);

            DtoMembershipResolver.resolve(List.of(scalarProp(NAME_FIELD)), ID_FIELD, Set.of(),
                Map.of(NAME_FIELD, override), noneMode, DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
                new DtoMembershipResolver.Reporting(SOURCE, environment));

            assertThat(environment.recorded().errors()).singleElement().asString().contains("mode = NONE");
        }

        @Test
        void shouldNotErrorWhenOverrideIsAbsent() {

            final FakeSourceEnvironment environment = new FakeSourceEnvironment();

            DtoMembershipResolver.resolve(List.of(scalarProp(NAME_FIELD)), ID_FIELD, Set.of(), Map.of(), DEFAULT_CONFIG,
                DtoMembershipResolver.IdAllocation.SERVER_ALLOCATED,
                new DtoMembershipResolver.Reporting(SOURCE, environment));

            assertThat(environment.recorded().errors()).isEmpty();
        }
    }

    @Nested
    class StructuralInvariants {

        @Test
        void shouldPreserveFieldOrderInOutputMap() {

            final String thirdName = "third";
            final List<PropertyDescriptor> props
                = List.of(idProp(), scalarProp(FIRST_FIELD), scalarProp(SECOND_FIELD), scalarProp(thirdName));

            final DtoMembership membership = resolveWithoutReporting(props, Map.of());

            assertThat(membership.byField().keySet()).containsExactly(ID_FIELD, FIRST_FIELD, SECOND_FIELD, thirdName);
        }
    }
}
