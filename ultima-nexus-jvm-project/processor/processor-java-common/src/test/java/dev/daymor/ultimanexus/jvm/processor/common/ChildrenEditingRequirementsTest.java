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
 * Verifies when a child's stack serves the in-place editing of its ordered children that the parent asked for, and why
 * it does not.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenEditingRequirementsTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The child record. */
    private static final ClassName BOOK = ClassName.get(PACKAGE, "Book");

    /** The child's generated entity. */
    private static final ClassName BOOK_ENTITY = ClassName.get(PACKAGE, "BookEntity");

    /** The parent record. */
    private static final ClassName SHELF = ClassName.get(PACKAGE, "Shelf");

    /** The parent's generated model. */
    private static final ClassName SHELF_MODEL = ClassName.get(PACKAGE, "ShelfModel");

    /** The parent's generated entity. */
    private static final ClassName SHELF_ENTITY = ClassName.get(PACKAGE, "ShelfEntity");

    /** The child's generated model. */
    private static final ClassName BOOK_MODEL = ClassName.get(PACKAGE, "BookModel");

    /** The parent's entity mapper. */
    private static final ClassName SHELF_ENTITY_MAPPER = ClassName.get(PACKAGE, "ShelfEntityMapper");

    /** The child's field naming its parent. */
    private static final String SHELF_FIELD = "shelf";

    /** The child's property ordering it within the parent. */
    private static final String POSITION = "position";

    /** The collection the parent declared. */
    private static final String BOOKS = "books";

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** What the parent declared. */
    private static final ChildrenEditing EDITING = new ChildrenEditing(BOOKS, SHELF, SHELF_MODEL, UUID_TYPE);

    @Test
    void shouldServeWhenTheChildIsBlockingWritesFindsAndIsOrdered() {

        final PropertyDescriptor shelf = parentLink(true, true);

        assertThat(
            ChildrenEditingRequirements.unserved(childOf(shelf, order(), true, InputAdapterKind.REST), shelf, EDITING))
            .isEmpty();
    }

    @Test
    void shouldServeChildWithNoRestInputSinceTheEditorWritesThroughItsService() {

        final PropertyDescriptor shelf = parentLink(true, true);

        assertThat(ChildrenEditingRequirements.unserved(childOf(shelf, order(), true, InputAdapterKind.MESSAGING),
            shelf, EDITING)).isEmpty();
    }

    @Test
    void shouldNotServeTheReactiveStack() {

        final PropertyDescriptor shelf = parentLink(true, true);

        assertThat(ChildrenEditingRequirements.unserved(childOf(shelf, order(), true, InputAdapterKind.REACTIVE_REST),
            shelf, EDITING)).contains("reactive stack does not offer the editor");
    }

    @Test
    void shouldNotServeWhenTheChildCannotWriteAllThreeWays() {

        final PropertyDescriptor shelf = parentLink(true, true);

        assertThat(
            ChildrenEditingRequirements.unserved(childOf(shelf, order(), false, InputAdapterKind.REST), shelf, EDITING))
            .contains("save, an update by id and a delete by id");
    }

    @Test
    void shouldNotServeWhenTheCollectionDoesNotDeclareFind() {

        final PropertyDescriptor shelf = parentLink(true, false);

        assertThat(
            ChildrenEditingRequirements.unserved(childOf(shelf, order(), true, InputAdapterKind.REST), shelf, EDITING))
            .contains("must also declare FIND");
    }

    @Test
    void shouldNotServeWhenTheCollectionIsNotOrdered() {

        final PropertyDescriptor shelf = parentLink(false, true);

        assertThat(
            ChildrenEditingRequirements.unserved(childOf(shelf, order(), true, InputAdapterKind.REST), shelf, EDITING))
            .contains("must declare orderBy");
    }

    @Test
    void shouldNotServeWhenTheOrderingPropertyIsNotOneOfTheChildsProperties() {

        final PropertyDescriptor shelf = parentLink(true, true);
        final EntityMetadata child = child(List.of(shelf), true, InputAdapterKind.REST);

        assertThat(ChildrenEditingRequirements.unserved(child, shelf, EDITING)).contains("orderBy names position");
    }

    @Test
    void shouldNotServeWhenTheChildHoldsItsParentAsSomethingElse() {

        final PropertyDescriptor shelf = parentLink(true, true);
        final ChildrenEditing elsewhere = new ChildrenEditing(BOOKS, SHELF, ClassName.get(PACKAGE, "Other"), UUID_TYPE);

        assertThat(ChildrenEditingRequirements.unserved(childOf(shelf, order(), true, InputAdapterKind.REST), shelf,
            elsewhere)).contains("rather than as com.example.Other");
    }

    @Test
    void shouldOfferTextNumbersBooleansUuidsAndBigNumbersButNotDates() {

        assertThat(ChildrenEditingRequirements.editable(TypeName.get(String.class))).isTrue();
        assertThat(ChildrenEditingRequirements.editable(TypeName.INT)).isTrue();
        assertThat(ChildrenEditingRequirements.editable(TypeName.LONG.box())).isTrue();
        assertThat(ChildrenEditingRequirements.editable(TypeName.BOOLEAN)).isTrue();
        assertThat(ChildrenEditingRequirements.editable(TypeName.get(java.math.BigDecimal.class))).isTrue();
        assertThat(ChildrenEditingRequirements.editable(UUID_TYPE)).isTrue();
        assertThat(ChildrenEditingRequirements.editable(ClassName.get("java.time", "LocalDate"))).isFalse();
    }

    private static PropertyDescriptor order() {

        return new PropertyDescriptor(POSITION, TypeName.INT.box(),
            List.of(AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build()), false, false, false, null);
    }

    private static PropertyDescriptor parentLink(final boolean ordered, final boolean find) {

        String orderBy = "";

        if (ordered) {

            orderBy = POSITION;
        }
        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, SHELF_ENTITY, SHELF, SHELF_ENTITY_MAPPER,
                SHELF_MODEL, new InverseReads(BOOKS, find, false, null, orderBy, EDITING)),
            new RelationshipMapping(false, "", SHELF_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);

        return new PropertyDescriptor(SHELF_FIELD, SHELF, List.of(), false, false, false, relationship);
    }

    private static EntityMetadata childOf(
        final PropertyDescriptor shelf, final PropertyDescriptor order, final boolean writes,
        final InputAdapterKind input) {

        return child(List.of(shelf, order), writes, input);
    }

    private static EntityMetadata child(
        final List<PropertyDescriptor> properties, final boolean writes, final InputAdapterKind input) {

        final DtoTypology typology
            = DtoTypology.split(ClassName.get(PACKAGE, "BookRequest"), ClassName.get(PACKAGE, "BookResponse"), null,
                BOOK_MODEL, ClassName.get(PACKAGE, "BookDtoMapper"), ClassName.get(PACKAGE, "BookEntityMapper"));
        final CrudOperationSet operations;

        if (writes) {

            operations = CrudOperationSet.all();
        } else {

            operations = CrudOperationSet.of("FIND_BY_ID", "SAVE");
        }
        return EntityMetadata.builder()
            .naming(PACKAGE, BOOK.simpleName(), BOOK, BOOK_ENTITY, typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(operations, "/books")
            .persistence("book", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(properties, List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(input), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
