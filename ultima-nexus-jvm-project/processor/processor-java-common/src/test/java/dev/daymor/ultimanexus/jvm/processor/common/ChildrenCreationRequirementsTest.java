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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies when a child's stack serves the creation of its parent together with
 * its children, and why it does not.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenCreationRequirementsTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The child record's simple name. */
    private static final String BOOK_NAME = "Book";

    /** The child record. */
    private static final ClassName BOOK = ClassName.get(PACKAGE, BOOK_NAME);

    /** The child's generated model. */
    private static final ClassName BOOK_MODEL = ClassName.get(PACKAGE, "BookModel");

    /** The child's generated entity. */
    private static final ClassName BOOK_ENTITY = ClassName.get(PACKAGE, "BookEntity");

    /** The parent record. */
    private static final ClassName SHELF = ClassName.get(PACKAGE, "Shelf");

    /** The parent's generated model. */
    private static final ClassName SHELF_MODEL = ClassName.get(PACKAGE, "ShelfModel");

    /** The parent's generated entity. */
    private static final ClassName SHELF_ENTITY = ClassName.get(PACKAGE, "ShelfEntity");

    /** The child's field naming its parent. */
    private static final String SHELF_FIELD = "shelf";

    /** The parent's entity mapper. */
    private static final ClassName SHELF_ENTITY_MAPPER = ClassName.get(PACKAGE, "ShelfEntityMapper");

    /** The child's property ordering it within the parent. */
    private static final String POSITION = "position";

    /** The collection the parent declared. */
    private static final String BOOKS = "books";

    /** The parent's boundary types. */
    private static final DtoTypology SHELF_TYPOLOGY
        = DtoTypology.split(ClassName.get(PACKAGE, "ShelfRequest"), ClassName.get(PACKAGE, "ShelfResponse"), null,
            SHELF_MODEL, ClassName.get(PACKAGE, "ShelfDtoMapper"), SHELF_ENTITY_MAPPER);

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** What the parent declared. */
    private static final ChildrenCreation CREATION = new ChildrenCreation(BOOKS, SHELF_TYPOLOGY, SHELF, SHELF_ENTITY);

    @Test
    void shouldServeWhenTheChildSavesOverBlockingRestAndKeepsItsParentAsTheParentModel() {

        final PropertyDescriptor shelf = parentLink(true);

        assertThat(ChildrenCreationRequirements.unserved(childOf(shelf, true, InputAdapterKind.REST), shelf, CREATION))
            .isEmpty();
    }

    @Test
    void shouldNotServeWhenTheChildNeedsItsParent() {

        final PropertyDescriptor shelf = parentLink(false);

        assertThat(ChildrenCreationRequirements.unserved(childOf(shelf, true, InputAdapterKind.REST), shelf, CREATION))
            .contains("shelf must be @Nullable");
    }

    @Test
    void shouldNotServeWhenTheChildHasNoSave() {

        final PropertyDescriptor shelf = parentLink(true);

        assertThat(ChildrenCreationRequirements.unserved(childOf(shelf, false, InputAdapterKind.REST), shelf, CREATION))
            .contains("no save");
    }

    @Test
    void shouldNotServeWhenTheChildHasNoRestInput() {

        final PropertyDescriptor shelf = parentLink(true);

        assertThat(
            ChildrenCreationRequirements.unserved(childOf(shelf, true, InputAdapterKind.MESSAGING), shelf, CREATION))
            .contains("blocking REST input");
    }

    @Test
    void shouldNameTheReactiveStackWhenTheChildHasReactiveRestInput() {

        final PropertyDescriptor shelf = parentLink(true);

        assertThat(ChildrenCreationRequirements.unserved(childOf(shelf, true, InputAdapterKind.REACTIVE_REST), shelf,
            CREATION)).contains("reactive stack does not offer");
    }

    @Test
    void shouldNotServeWhenTheParentGeneratesNoDto() {

        final PropertyDescriptor shelf = parentLink(true);
        final ChildrenCreation withoutDto = new ChildrenCreation(BOOKS, DtoTypology.SAME, SHELF, SHELF_ENTITY);

        assertThat(
            ChildrenCreationRequirements.unserved(childOf(shelf, true, InputAdapterKind.REST), shelf, withoutDto))
            .contains("@GenerateDto");
    }

    @Test
    void shouldServeCommandWhenTheParentRestrictsNoWrite() {

        assertThat(ChildrenCreationRequirements.unservedCommand(CREATION)).isEmpty();
    }

    @Test
    void shouldNotServeCommandWhenTheParentRestrictsFieldWrites() {

        final ChildrenCreation restricted = new ChildrenCreation(BOOKS, SHELF_TYPOLOGY, SHELF, SHELF_ENTITY, true);

        assertThat(ChildrenCreationRequirements.unservedCommand(restricted))
            .contains("restricts the writing of a field");
    }

    @Test
    void shouldServeWhenTheOrderingPropertyIsNullableInteger() {

        final PropertyDescriptor shelf = parentLink(true, POSITION);

        assertThat(
            ChildrenCreationRequirements.unserved(childOf(shelf, order(TypeName.INT.box(), true)), shelf, CREATION))
            .isEmpty();
    }

    @Test
    void shouldServeWhenTheOrderingPropertyIsPrimitive() {

        final PropertyDescriptor shelf = parentLink(true, POSITION);

        assertThat(ChildrenCreationRequirements.unserved(childOf(shelf, order(TypeName.LONG, false)), shelf, CREATION))
            .isEmpty();
    }

    @Test
    void shouldNotServeWhenTheOrderingPropertyIsNotOneOfTheChildsProperties() {

        final PropertyDescriptor shelf = parentLink(true, POSITION);

        assertThat(ChildrenCreationRequirements.unserved(childOf(shelf, true, InputAdapterKind.REST), shelf, CREATION))
            .contains("orderBy names position");
    }

    @Test
    void shouldNotServeWhenTheOrderingPropertyIsNotAnInteger() {

        final PropertyDescriptor shelf = parentLink(true, POSITION);

        assertThat(ChildrenCreationRequirements.unserved(childOf(shelf, order(ClassName.get(String.class), true)),
            shelf, CREATION)).contains("must be an int, Integer, long or Long");
    }

    @Test
    void shouldNotServeWhenTheOrderingPropertyIsBoxedIntegerNotNullable() {

        final PropertyDescriptor shelf = parentLink(true, POSITION);

        assertThat(
            ChildrenCreationRequirements.unserved(childOf(shelf, order(TypeName.INT.box(), false)), shelf, CREATION))
            .contains("must be @Nullable or primitive");
    }

    private static PropertyDescriptor order(final TypeName type, final boolean nullable) {

        return new PropertyDescriptor(POSITION, type, nullableAnnotations(nullable), false, false, false, null);
    }

    private static PropertyDescriptor parentLink(final boolean nullable) {

        return parentLink(nullable, "");
    }

    private static PropertyDescriptor parentLink(final boolean nullable, final String orderBy) {

        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, SHELF_ENTITY, SHELF, SHELF_ENTITY_MAPPER,
                SHELF_MODEL, new InverseReads(BOOKS, false, false, CREATION, orderBy)),
            new RelationshipMapping(false, "", SHELF_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);

        return new PropertyDescriptor(SHELF_FIELD, SHELF, nullableAnnotations(nullable), false, false, false,
            relationship);
    }

    private static List<AnnotationSpec> nullableAnnotations(final boolean nullable) {

        if (nullable) {

            return List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build());
        }
        return List.of();
    }

    private static EntityMetadata childOf(final PropertyDescriptor shelf, final PropertyDescriptor order) {

        return childOf(List.of(shelf, order), true, InputAdapterKind.REST);
    }

    private static
        EntityMetadata childOf(final PropertyDescriptor shelf, final boolean saves, final InputAdapterKind input) {

        return childOf(List.of(shelf), saves, input);
    }

    private static EntityMetadata childOf(
        final List<PropertyDescriptor> properties, final boolean saves, final InputAdapterKind input) {

        final DtoTypology typology
            = DtoTypology.split(ClassName.get(PACKAGE, "BookRequest"), ClassName.get(PACKAGE, "BookResponse"), null,
                BOOK_MODEL, ClassName.get(PACKAGE, "BookDtoMapper"), ClassName.get(PACKAGE, "BookEntityMapper"));
        final CrudOperationSet operations;

        if (saves) {

            operations = CrudOperationSet.all();
        } else {

            operations = CrudOperationSet.of("FIND_BY_ID");
        }
        return EntityMetadata.builder()
            .naming(PACKAGE, BOOK_NAME, BOOK, BOOK_ENTITY, typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(operations, "/books")
            .persistence("book", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(properties, List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(input), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
