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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link MapperInterfaceGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class MapperInterfaceGeneratorTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example.dto";

    /** Test source-type package name. */
    private static final String SOURCE_PACKAGE = "com.example";

    /** Test source-type simple name. */
    private static final String SOURCE_NAME = "Company";

    /** Test target-type simple name. */
    private static final String TARGET_NAME = "CompanyDto";

    /** Test mapper simple name. */
    private static final String MAPPER_NAME = "CompanyDtoMapper";

    /** {@code toDto} method name. */
    private static final String TO_TARGET = "toDto";

    /** {@code toDomain} method name. */
    private static final String TO_SOURCE = "toDomain";

    /** {@code toRequest} method name (input-only counterpart skips the forward direction). */
    private static final String TO_REQUEST = "toRequest";

    /** Processor name embedded in {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** Source {@link ClassName} (Domain). */
    private static final ClassName SOURCE = ClassName.get(SOURCE_PACKAGE, SOURCE_NAME);

    /** Target {@link ClassName} (counterpart). */
    private static final ClassName TARGET = ClassName.get(PACKAGE_NAME, TARGET_NAME);

    /** Second counterpart used for SPLIT-mode tests. */
    private static final ClassName REQUEST = ClassName.get(PACKAGE_NAME, "CompanyRequest");

    /** The double quote JavaPoet wraps an annotation member value in. */
    private static final String QUOTE = "\"";

    /** Trailing argument-list literal shared across mapping-method assertions. */
    private static final String SOURCE_ARG = " source)";

    private static MapperInterfaceGenerator generator() {

        return new MapperInterfaceGenerator(PACKAGE_NAME, MAPPER_NAME, SOURCE,
            List.of(MapperMethodSpec.of(TARGET, TO_TARGET, TO_SOURCE)), PROCESSOR_NAME);
    }

    @Nested
    class HappyPath {

        @Test
        void shouldEmitPublicInterfaceWithGeneratedMarker() {

            final String code = generator().generate().toString();

            assertThat(code).contains("public interface " + MAPPER_NAME)
                .contains("@Generated")
                .contains(PROCESSOR_NAME);
        }

        @Test
        void shouldEmitInterfaceInTargetPackage() {

            assertThat(generator().generate().packageName).isEqualTo(PACKAGE_NAME);
        }

        @Test
        void shouldExposeGeneratedClassName() {

            final ClassName generated = generator().generatedClassName();

            assertThat(generated.packageName()).isEqualTo(PACKAGE_NAME);
            assertThat(generated.simpleName()).isEqualTo(MAPPER_NAME);
        }
    }

    @Nested
    class MapStructAnnotations {

        @Test
        void shouldEmitMapperAnnotationReferencingUltimaNexusMapperConfig() {

            final String code = generator().generate().toString();

            assertThat(code).contains("@Mapper").contains("config = UltimaNexusMapperConfig.class");
        }

        @Test
        void shouldNotReferenceSpringComponentModel() {

            final String code = generator().generate().toString();

            assertThat(code).doesNotContain("componentModel").doesNotContain("@Component").doesNotContain("spring");
        }
    }

    @Nested
    class MethodShape {

        @Test
        void shouldEmitForwardAndReverseMappingMethods() {

            final String code = generator().generate().toString();

            assertThat(code).contains(TARGET_NAME + " " + TO_TARGET + "(" + SOURCE_NAME + SOURCE_ARG)
                .contains(SOURCE_NAME + " " + TO_SOURCE + "(" + TARGET_NAME + SOURCE_ARG);
        }

        @Test
        void shouldNotEmitInPlaceUpdateMethod() {

            final String code = generator().generate().toString();

            assertThat(code).doesNotContain("@MappingTarget").doesNotContain("void update");
        }

        @Test
        void shouldDeclareAllMethodsAsAbstractPublic() {

            final String code = generator().generate().toString();

            assertThat(code).doesNotContain("default ");
        }
    }

    @Nested
    class MultiSpecSplitMode {

        @Test
        void shouldEmitForwardAndReverseForEachSpec() {

            final String code = new MapperInterfaceGenerator(PACKAGE_NAME, MAPPER_NAME, SOURCE,
                List.of(MapperMethodSpec.of(TARGET, TO_TARGET, TO_SOURCE),
                    MapperMethodSpec.of(REQUEST, "toRequestForward", "toDomainFromRequest")),
                PROCESSOR_NAME).generate().toString();

            assertThat(code).contains(TARGET_NAME + " " + TO_TARGET + "(" + SOURCE_NAME + SOURCE_ARG)
                .contains(SOURCE_NAME + " " + TO_SOURCE + "(" + TARGET_NAME + SOURCE_ARG)
                .contains("CompanyRequest toRequestForward(" + SOURCE_NAME + SOURCE_ARG)
                .contains(SOURCE_NAME + " toDomainFromRequest(CompanyRequest" + SOURCE_ARG);
        }

        @Test
        void shouldSkipForwardWhenSpecForwardNameIsEmpty() {

            final String code = new MapperInterfaceGenerator(PACKAGE_NAME, MAPPER_NAME, SOURCE,
                List.of(MapperMethodSpec.of(REQUEST, "", TO_SOURCE)), PROCESSOR_NAME).generate().toString();

            assertThat(code).contains(SOURCE_NAME + " " + TO_SOURCE + "(CompanyRequest" + SOURCE_ARG)
                .doesNotContain(TO_REQUEST + "(" + SOURCE_NAME);
        }
    }

    @Nested
    class InPlaceUpdateMethod {

        @Test
        void shouldEmitMappingTargetUpdateThatDisablesBuilderAndIgnoresManagedColumns() {

            final String code = new MapperInterfaceGenerator(PACKAGE_NAME, MAPPER_NAME, SOURCE,
                List.of(
                    MapperMethodSpec.withUpdate(TARGET, TO_TARGET, TO_SOURCE, "patch", Set.of("version", "createdAt"))),
                PROCESSOR_NAME).generate().toString();

            assertThat(code)
                .contains("void patch(" + SOURCE_NAME + " source, @MappingTarget " + TARGET_NAME + " target)")
                .contains("@BeanMapping(")
                .contains("builder = @Builder(disableBuilder = true)")
                .contains("@Mapping(\n      target = \"id\",\n      ignore = true\n  )")
                .contains("target = \"version\"")
                .contains("target = \"createdAt\"");
        }
    }

    /**
     * Tests for value-object groupings that only one end of the mapper carries.
     *
     * <p>
     * Grouping three record components into one embeddable previously produced a mapper that did not
     * compile, in both directions at once: the generated type gained a member the mapper never filled,
     * and the flat domain kept three the mapper no longer knew how to reach. The grouping was applied
     * to the types and not to the mappings between them.
     * </p>
     */
    @Nested
    class FlattenedGroups {

        /** The member the group is reached through on the generated side. */
        private static final String HOLDER = "signInState";

        /** One of the flat members the group was built from. */
        private static final String MEMBER = "failedAttempts";

        /** Opening of a {@code @Mapping} source member, as JavaPoet renders it. */
        private static final String SOURCE_MEMBER = "source = " + QUOTE;

        /** Opening of a {@code @Mapping} target member, as JavaPoet renders it. */
        private static final String TARGET_MEMBER = "target = " + QUOTE;

        @Test
        void shouldMapEachFlatMemberIntoTheGroupWhenWritingTheGroupedType() {

            // Arrange
            final MapperInterfaceGenerator generator = generator().withFlattenedGroups(List.of(group()));

            // Act
            final String generated = generator.generate().toString();

            // Assert — towards the grouped type: read flat, write nested
            assertThat(generated).contains(SOURCE_MEMBER + MEMBER + '"', TARGET_MEMBER + HOLDER + '.' + MEMBER + '"');
        }

        @Test
        void shouldMapEachGroupMemberBackOutWhenWritingTheFlatType() {

            // Arrange
            final MapperInterfaceGenerator generator = generator().withFlattenedGroups(List.of(group()));

            // Act
            final String generated = generator.generate().toString();

            // Assert — the reverse direction must exist too, or the flat members are unmapped targets
            assertThat(generated).contains("source = \"" + HOLDER + '.' + MEMBER + '"', "target = \"" + MEMBER + "\"");
        }

        @Test
        void shouldMapEveryMemberOfTheGroup() {

            // Arrange — a group whose members are only partly mapped still fails to compile
            final MapperInterfaceGenerator generator = generator().withFlattenedGroups(List.of(group()));

            // Act
            final String generated = generator.generate().toString();

            // Assert
            for (final String member: group().members()) {

                assertThat(generated).as("%s was not mapped across the grouping", member)
                    .contains(HOLDER + '.' + member);
            }
        }

        @Test
        void shouldEmitNoGroupMappingWhenBothEndsAgree() {

            // Arrange — a generated domain model is built from the same grouped list, so a mapping
            // would be redundant rather than merely harmless.
            final MapperInterfaceGenerator generator = generator();

            // Act
            final String generated = generator.generate().toString();

            // Assert
            assertThat(generated).doesNotContain(HOLDER);
        }

        private static FlattenedGroup group() {

            return new FlattenedGroup(HOLDER, ClassName.get(PACKAGE_NAME, "SignInState"),
                List.of(MEMBER, "lockedUntil", "tokenVersion"));
        }
    }

    @Nested
    class References {

        /** The entity the mapper reads from. */
        private static final ClassName ENTITY = ClassName.get(PACKAGE_NAME, "CompanyEntity");

        /** The method the entity mapper reads the source with. */
        private static final String TO_ENTITY = "toEntity";

        /** How the mapper names the related entity's mapper. */
        private static final String USES_DEPARTMENT = "uses = DepartmentEntityMapper.class";

        /** The reference field. */
        private static final String DEPARTMENT_FIELD = "department";

        /** The related entity's mapper the reference is read through. */
        private static final ClassName DEPARTMENT_MAPPER = ClassName.get(PACKAGE_NAME, "DepartmentEntityMapper");

        private String generated() {

            return new MapperInterfaceGenerator(PACKAGE_NAME, MAPPER_NAME, SOURCE,
                List.of(MapperMethodSpec.of(ENTITY, TO_ENTITY, TO_SOURCE)), PROCESSOR_NAME)
                .withReferences(new ReferenceMapping(ENTITY, List.of(DEPARTMENT_MAPPER), Set.of(DEPARTMENT_FIELD),
                    Set.of(DEPARTMENT_FIELD, "employees")))
                .generate()
                .toString();
        }

        // MapStruct refuses a mapper naming itself in uses, and the build treats that warning as an error.
        @Test
        void shouldNotNameItselfInUsesWhenTheEntityReferencesItsOwnType() {

            final String source = new MapperInterfaceGenerator(PACKAGE_NAME, MAPPER_NAME, SOURCE,
                List.of(MapperMethodSpec.of(ENTITY, TO_ENTITY, TO_SOURCE)), PROCESSOR_NAME)
                .withReferences(
                    new ReferenceMapping(ENTITY, List.of(ClassName.get(PACKAGE_NAME, MAPPER_NAME), DEPARTMENT_MAPPER),
                        Set.of(DEPARTMENT_FIELD), Set.of(DEPARTMENT_FIELD)))
                .generate()
                .toString();

            assertThat(source).contains(USES_DEPARTMENT)
                .doesNotContain("uses = {")
                .doesNotContain(MAPPER_NAME + ".class");
        }

        @Test
        void shouldReadTheReferenceThroughTheRelatedMappersReferenceMethod() {

            assertThat(generated()).contains(USES_DEPARTMENT).contains("qualifiedByName = \"reference\"");
        }

        @Test
        void shouldOfferItsOwnReferenceMethodWithoutItsRelationships() {

            // A reference names one row: reading it must not walk on to the rows that row names.
            final String code = generated();
            final String reference = code.substring(code.indexOf("toDomain(CompanyEntity source);"));

            assertThat(reference).contains("@Named(\"reference\")")
                .contains("Company toReference(CompanyEntity source)")
                .contains("target = \"department\"")
                .contains("target = \"employees\"");
        }
    }

    @Nested
    class AggregateReferences {

        /** The related model the domain holds. */
        private static final ClassName DOCK_MODEL = ClassName.get(SOURCE_PACKAGE, "DockModel");

        /** The related entity the reference points at. */
        private static final ClassName DOCK_ENTITY = ClassName.get(PACKAGE_NAME, "DockEntity");

        /** The typed id reference the store holds. */
        private static final ClassName AGGREGATE_REFERENCE
            = ClassName.get("org.springframework.data.jdbc.core.mapping", "AggregateReference");

        private String generated(final AggregateReferenceBridge... bridges) {

            return new MapperInterfaceGenerator(PACKAGE_NAME, MAPPER_NAME, SOURCE,
                List.of(MapperMethodSpec.of(References.ENTITY, References.TO_ENTITY, TO_SOURCE)), PROCESSOR_NAME)
                .withAggregateReferences(List.of(bridges))
                .generate()
                .toString();
        }

        private AggregateReferenceBridge dock() {

            return new AggregateReferenceBridge(DOCK_MODEL, AGGREGATE_REFERENCE, DOCK_ENTITY,
                ClassName.get("java.util", "UUID"));
        }

        @Test
        void shouldConvertTheRelatedModelToTheTypedIdReferenceByItsId() {

            assertThat(generated(dock())).contains("default AggregateReference<DockEntity, UUID> map(DockModel source)")
                .contains("AggregateReference.to(source.getId())");
        }

        @Test
        void shouldConvertTheTypedIdReferenceToTheRelatedModelCarryingItsId() {

            assertThat(generated(dock())).contains("default DockModel map(AggregateReference<DockEntity, UUID> source)")
                .contains("DockModel.builder().id(source.getId()).build()");
        }

        @Test
        void shouldEmitTheConversionsOnceForTwoReferencesToTheSameType() {

            final String code = generated(dock(), dock());

            assertThat(code.split("DockModel map\\(", -1)).hasSize(2);
        }

        @Test
        void shouldEmitNoConversionWhenTheStoreHoldsNoTypedIdReference() {

            assertThat(generated()).doesNotContain(AGGREGATE_REFERENCE.simpleName());
        }
    }
}
