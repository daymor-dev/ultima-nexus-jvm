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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ModelImplGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ModelImplGeneratorTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test source-type simple name. */
    private static final String SOURCE_NAME = "Company";

    /** Test generated-type simple name. */
    private static final String GENERATED_NAME = "CompanyModel";

    /** Test processor name embedded in {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** {@code id} field name reused across assertions. */
    private static final String ID_FIELD = "id";

    /** {@code name} field name reused across assertions. */
    private static final String NAME_FIELD = "name";

    /** Source-type {@link ClassName} reused across assertions. */
    private static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, SOURCE_NAME);

    /** {@code class } literal reused across assertions. */
    private static final String CLASS_LITERAL = "class ";

    /** {@code public UUID getId()} literal reused across assertions. */
    private static final String PUBLIC_GET_ID = "public UUID getId()";

    /** {@code public String getName()} getter signature reused across assertions. */
    private static final String PUBLIC_GET_NAME = "public String getName()";

    private static List<PropertyDescriptor> idAndNameProperties() {

        return List.of(new PropertyDescriptor(ID_FIELD, TypeName.get(UUID.class), List.of(), false, false, false, null),
            new PropertyDescriptor(NAME_FIELD, TypeName.get(String.class), List.of(), false, false, false, null));
    }

    private static ModelImplGenerator interfaceGenerator() {

        return new ModelImplGenerator(PACKAGE_NAME, GENERATED_NAME, SOURCE_TYPE, SourceKind.INTERFACE,
            idAndNameProperties(), PROCESSOR_NAME);
    }

    private static ModelImplGenerator abstractClassGenerator() {

        return new ModelImplGenerator(PACKAGE_NAME, GENERATED_NAME, SOURCE_TYPE, SourceKind.ABSTRACT_CLASS,
            idAndNameProperties(), PROCESSOR_NAME);
    }

    private static ModelImplGenerator recordGenerator() {

        return new ModelImplGenerator(PACKAGE_NAME, GENERATED_NAME, SOURCE_TYPE, SourceKind.RECORD,
            idAndNameProperties(), PROCESSOR_NAME);
    }

    @Nested
    class ConstructorValidation {

        @Test
        void shouldRejectConcreteClassSourceKind() {

            assertThatThrownBy(() -> new ModelImplGenerator(PACKAGE_NAME, GENERATED_NAME, SOURCE_TYPE,
                SourceKind.CONCRETE_CLASS, idAndNameProperties(), PROCESSOR_NAME))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("CONCRETE_CLASS");
        }
    }

    @Nested
    class RecordSourceKind {

        @Test
        void shouldImplementIdentifiableNotTheRecord() {

            final String code = recordGenerator().generate().toString();

            assertThat(code).contains(CLASS_LITERAL + GENERATED_NAME + " implements Identifiable<UUID>")
                .doesNotContain("implements " + SOURCE_NAME);
        }

        @Test
        void shouldEmitJavaBeanGettersAndIdGetter() {

            final String code = recordGenerator().generate().toString();

            assertThat(code).contains(PUBLIC_GET_ID).contains(PUBLIC_GET_NAME);
        }

        @Test
        void shouldEmitBuilderAndIdentityMethods() {

            final String code = recordGenerator().generate().toString();

            assertThat(code).contains("static Builder builder()")
                .contains("Builder toBuilder()")
                .contains("public final boolean equals(")
                .contains("public final int hashCode()")
                .contains("public final int compareTo(");
        }

        @Test
        void shouldDelegateValidationToSpecRecordCanonicalConstructor() {

            final String code = recordGenerator().generate().toString();
            final int specCallIndex = code.indexOf("new " + SOURCE_NAME + '(' + ID_FIELD + ", " + NAME_FIELD + ')');
            final int firstAssignmentIndex = code.indexOf("this." + ID_FIELD + " = " + ID_FIELD);

            assertThat(specCallIndex).as("spec record constructor invocation must be emitted").isNotNegative();
            assertThat(specCallIndex).as("validation call must precede field assignment to fail-fast on invariant")
                .isLessThan(firstAssignmentIndex);
        }
    }

    @Nested
    class InterfaceSourceKind {

        @Test
        void shouldImplementUserInterface() {

            final String code = interfaceGenerator().generate().toString();

            assertThat(code).contains(CLASS_LITERAL + GENERATED_NAME + " implements " + SOURCE_NAME);
        }

        @Test
        void shouldEmitClassInTargetPackage() {

            final JavaFile file = interfaceGenerator().generate();

            assertThat(file.packageName).isEqualTo(PACKAGE_NAME);
        }

        @Test
        void shouldDeclareFinalClass() {

            final String code = interfaceGenerator().generate().toString();

            assertThat(code).contains("public final class " + GENERATED_NAME);
        }

        @Test
        void shouldAddGeneratedAnnotation() {

            final String code = interfaceGenerator().generate().toString();

            assertThat(code).contains("@Generated").contains(PROCESSOR_NAME);
        }

        @Test
        void shouldOrderByIdWhenContractCarriesAnId() {

            final String code = interfaceGenerator().generate().toString();

            assertThat(code).contains("public int compareTo(Identifiable<UUID> other)")
                .contains("Objects.compare(id, other.getId(), Comparator.nullsFirst(Comparator.naturalOrder()))");
        }

        @Test
        void shouldOmitOrderingWhenContractCarriesNoId() {

            final List<PropertyDescriptor> nameOnly = List.of(
                new PropertyDescriptor(NAME_FIELD, TypeName.get(String.class), List.of(), false, false, false, null));

            final String code = new ModelImplGenerator(PACKAGE_NAME, GENERATED_NAME, SOURCE_TYPE, SourceKind.INTERFACE,
                nameOnly, PROCESSOR_NAME).generate().toString();

            assertThat(code).doesNotContain("compareTo");
        }
    }

    @Nested
    class NonConcreteClassSource {

        @Test
        void shouldExtendUserAbstractClass() {

            final String code = abstractClassGenerator().generate().toString();

            assertThat(code).contains(CLASS_LITERAL + GENERATED_NAME + " extends " + SOURCE_NAME);
        }
    }

    @Nested
    class FieldGeneration {

        @Test
        void shouldEmitOnePrivateFinalFieldPerProperty() {

            final String code = interfaceGenerator().generate().toString();

            assertThat(code).contains("private final UUID id").contains("private final String name");
        }
    }

    @Nested
    class ConstructorGeneration {

        @Test
        void shouldEmitAllArgsConstructorBindingEveryField() {

            final String code = interfaceGenerator().generate().toString();

            assertThat(code).contains("public " + GENERATED_NAME + "(UUID id, String name)")
                .contains("this.id = id")
                .contains("this.name = name");
        }
    }

    @Nested
    class GetterGeneration {

        @Test
        void shouldEmitGetterPerProperty() {

            final String code = interfaceGenerator().generate().toString();

            assertThat(code).contains(PUBLIC_GET_ID)
                .contains(PUBLIC_GET_NAME)
                .contains("return id")
                .contains("return name");
        }

        @Test
        void shouldAnnotateGettersWithOverride() {

            final String code = interfaceGenerator().generate().toString();

            assertThat(code).contains("@Override").contains(PUBLIC_GET_ID);
        }
    }

    @Nested
    class GeneratedClassName {

        @Test
        void shouldExposeFullyQualifiedClassName() {

            final ClassName className = interfaceGenerator().generatedClassName();

            assertThat(className.packageName()).isEqualTo(PACKAGE_NAME);
            assertThat(className.simpleName()).isEqualTo(GENERATED_NAME);
        }
    }

    @Nested
    class RelatedModelReference {

        /** The related plain record. */
        private static final ClassName SHELF = ClassName.get(PACKAGE_NAME, "Shelf");

        /** The reference field. */
        private static final String SHELF_FIELD = "shelf";

        /** The model generated for it. */
        private static final ClassName SHELF_MODEL = ClassName.get(PACKAGE_NAME, "ShelfModel");

        private String generated() {

            final RelationshipDescriptor toShelf = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE,
                    ClassName.get(PACKAGE_NAME, "ShelfEntity"), SHELF, ClassName.get(PACKAGE_NAME, "ShelfEntityMapper"),
                    SHELF_MODEL, InverseReads.NONE),
                new RelationshipMapping(false, "", SHELF_FIELD, false),
                new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
            final List<PropertyDescriptor> properties = List.of(
                new PropertyDescriptor(ID_FIELD, TypeName.get(UUID.class), List.of(), false, false, false, null),
                new PropertyDescriptor(SHELF_FIELD, SHELF, List.of(), false, false, false, toShelf));

            return new ModelImplGenerator(PACKAGE_NAME, GENERATED_NAME, SOURCE_TYPE, SourceKind.RECORD, properties,
                PROCESSOR_NAME).generate().toString();
        }

        @Test
        void shouldHoldTheReferenceAsTheRelatedModel() {

            // The related record cannot be built from an id, and its model is what its own mapper reads.
            assertThat(generated()).contains("private final ShelfModel shelf")
                .contains("public ShelfModel getShelf()")
                .doesNotContain("private final Shelf shelf");
        }

        @Test
        void shouldConvertTheReferenceBackWhenBuildingTheSpecRecord() {

            assertThat(generated()).contains("public Company toRecord()")
                .contains("return new Company(id, shelf == null ? null : shelf.toRecord())")
                .as("the spec record's own checks still run on construction")
                .contains("new Company(id, shelf == null ? null : shelf.toRecord());");
        }
    }

    @Nested
    class RelatedModelCollection {

        /** The related plain record. */
        private static final ClassName BOOK = ClassName.get(PACKAGE_NAME, "Book");

        /** The collection field. */
        private static final String BOOKS_FIELD = "books";

        private String generated(final Class<?> collection) {

            final RelationshipDescriptor toBooks = new RelationshipDescriptor(
                new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_MANY, ClassName.get(PACKAGE_NAME, "BookEntity"),
                    BOOK, ClassName.get(PACKAGE_NAME, "BookEntityMapper"), ClassName.get(PACKAGE_NAME, "BookModel"),
                    InverseReads.NONE),
                new RelationshipMapping(false, "company", BOOKS_FIELD, false),
                new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
            final List<PropertyDescriptor> properties = List.of(
                new PropertyDescriptor(ID_FIELD, TypeName.get(UUID.class), List.of(), false, false, false, null),
                new PropertyDescriptor(BOOKS_FIELD, ParameterizedTypeName.get(ClassName.get(collection), BOOK),
                    List.of(), false, false, false, toBooks));

            return new ModelImplGenerator(PACKAGE_NAME, GENERATED_NAME, SOURCE_TYPE, SourceKind.RECORD, properties,
                PROCESSOR_NAME).generate().toString();
        }

        @Test
        void shouldHoldEachElementAsTheRelatedModel() {

            // The model is serializable through its identity interface; the plain record is not.
            assertThat(generated(Set.class)).contains("private final Set<BookModel> books")
                .doesNotContain("Set<Book> books");
        }

        @Test
        void shouldConvertEachElementBackWhenBuildingTheSpecRecord() {

            assertThat(generated(Set.class)).contains(
                "books.stream().map(BookModel::toRecord).collect(Collectors.toCollection(LinkedHashSet::new))");
            assertThat(generated(List.class)).contains("books.stream().map(BookModel::toRecord).toList()");
        }
    }
}
