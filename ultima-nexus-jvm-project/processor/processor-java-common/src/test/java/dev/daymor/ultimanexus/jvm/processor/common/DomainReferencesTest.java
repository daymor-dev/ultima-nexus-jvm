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
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the type a domain model holds a to-one reference as, and whether it
 * is carried between the model and the stored entity.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DomainReferencesTest {

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The related record's own type. */
    private static final ClassName SHELF = ClassName.get(PACKAGE, "Shelf");

    /** The model generated for the related record. */
    private static final ClassName SHELF_MODEL = ClassName.get(PACKAGE, "ShelfModel");

    /** The related record's generated entity. */
    private static final ClassName SHELF_ENTITY = ClassName.get(PACKAGE, "ShelfEntity");

    /** The owning record's simple name. */
    private static final String BOOK_NAME = "Book";

    /** The owning record. */
    private static final ClassName BOOK = ClassName.get(PACKAGE, BOOK_NAME);

    /** The owning record's generated model. */
    private static final ClassName BOOK_MODEL = ClassName.get(PACKAGE, "BookModel");

    /** The owning record's generated entity. */
    private static final ClassName BOOK_ENTITY = ClassName.get(PACKAGE, "BookEntity");

    /** The owning record's entity mapper. */
    private static final ClassName BOOK_ENTITY_MAPPER = ClassName.get(PACKAGE, "BookEntityMapper");

    /** The shelf's collection of books. */
    private static final String BOOKS_FIELD = "books";

    /** The identifier type every fixture uses. */
    private static final ClassName UUID = ClassName.get("java.util", "UUID");

    /** The reference field. */
    private static final String SHELF_FIELD = "shelf";

    @Test
    @DisplayName("Should hold a reference to a plain record as that record's generated model")
    void shouldHoldReferenceToPlainRecordAsItsModel() {

        assertThat(DomainReferences.modelFieldType(shelfReference(SHELF_MODEL))).isEqualTo(SHELF_MODEL);
    }

    @Test
    @DisplayName("Should keep the declared type when the related record is its own domain model")
    void shouldKeepTheDeclaredTypeWhenTheRelatedRecordIsItsOwnModel() {

        // A record that implements the identity interface is its own domain model: nothing to re-type.
        assertThat(DomainReferences.modelFieldType(shelfReference(SHELF))).isEqualTo(SHELF);
    }

    @Test
    @DisplayName("Should hold each element of a collection of plain records as the related model")
    void shouldHoldCollectionElementsAsTheirModel() {

        final PropertyDescriptor books = booksCollection();

        assertThat(DomainReferences.modelFieldType(books))
            .isEqualTo(ParameterizedTypeName.get(ClassName.get(Set.class), BOOK_MODEL));
        assertThat(DomainReferences.heldTargetType(books)).isEqualTo(BOOK_MODEL);
    }

    @Test
    @DisplayName("Should carry the reference between model and entity when the owner has a generated model")
    void shouldMapByReferenceForOwnerWithGeneratedModel() {

        final PropertyDescriptor shelf = shelfReference(SHELF_MODEL);

        assertThat(DomainReferences.mappedByReference(owner(OutputAdapterKind.JPA, shelf), shelf)).isTrue();
    }

    @Test
    @DisplayName("Should leave a reference to the store when the stack carries its entity end to end")
    void shouldNotMapByReferenceOnStackCarryingItsEntity() {

        final PropertyDescriptor shelf = shelfReference(SHELF_MODEL);
        final EntityMetadata reactive = owner(OutputAdapterKind.R2DBC, shelf);

        assertThat(DomainReferences.mappedByReference(reactive, shelf)).isFalse();
        assertThat(DomainReferences.domainFieldType(reactive, shelf)).as("the entity holds the related entity")
            .isEqualTo(SHELF_ENTITY);
    }

    private static PropertyDescriptor booksCollection() {

        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_MANY, BOOK_ENTITY, BOOK, BOOK_ENTITY_MAPPER,
                BOOK_MODEL, InverseReads.NONE),
            new RelationshipMapping(false, SHELF_FIELD, BOOKS_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);

        return new PropertyDescriptor(BOOKS_FIELD, ParameterizedTypeName.get(ClassName.get(Set.class), BOOK), List.of(),
            false, false, false, relationship);
    }

    private static PropertyDescriptor shelfReference(final ClassName targetDomain) {

        final RelationshipDescriptor relationship = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, SHELF_ENTITY, SHELF,
                ClassName.get(PACKAGE, "ShelfEntityMapper"), targetDomain, InverseReads.NONE),
            new RelationshipMapping(false, "", SHELF_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);

        return new PropertyDescriptor(SHELF_FIELD, SHELF, List.of(), false, false, false, relationship);
    }

    private static EntityMetadata owner(final OutputAdapterKind store, final PropertyDescriptor reference) {

        final DtoTypology typology = DtoTypology.single(ClassName.get(PACKAGE, "BookDto"), BOOK_MODEL,
            ClassName.get(PACKAGE, "BookDtoMapper"), BOOK_ENTITY_MAPPER);

        return EntityMetadata.builder()
            .naming(PACKAGE, BOOK_NAME, BOOK, BOOK_ENTITY, typology)
            .idTypeInfo(UUID, UUID)
            .api(CrudOperationSet.all(), "/books")
            .persistence("book", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .propertyCatalog(List.of(reference), List.of())
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(store)))
            .build();
    }
}
