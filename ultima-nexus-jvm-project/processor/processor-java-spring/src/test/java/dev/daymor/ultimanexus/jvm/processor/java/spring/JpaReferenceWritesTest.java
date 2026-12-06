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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.InverseReads;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.TargetAccess;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that a JPA adapter writes a model's to-one reference onto the stored
 * row by the related row's id.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JpaReferenceWritesTest {

    /** The refusal every resolver answers for a row the caller may not read. */
    private static final String REFUSAL
        = "throw new dev.daymor.ultimanexus.jvm.application.exception.NotFoundException(name, id);";

    /** The referenced entity's simple name. */
    private static final String SHELF = "Shelf";

    /** The package every fixture type lives in. */
    private static final String PACKAGE = "com.example";

    /** The owning record's simple name. */
    private static final String BOOK_NAME = "Book";

    /** The reference field. */
    private static final String SHELF_FIELD = "shelf";

    /** The stored entity. */
    private static final ClassName BOOK_ENTITY = ClassName.get(PACKAGE, "BookEntity");

    /** The model parameter the helpers read the references from. */
    private static final String MODEL = "model";

    /** The generated model. */
    private static final ClassName BOOK_MODEL = ClassName.get(PACKAGE, "BookModel");

    @Test
    void shouldSetTheReferenceToTheManagedRowTheModelNames() {

        final String helper = new JpaReferenceWrites(book(List.of())).helper(BOOK_ENTITY, BOOK_MODEL).toString();

        assertThat(helper).contains("entity.setShelf(model.getShelf() == null ? null : reference("
            + "com.example.ShelfEntity.class, model.getShelf().getId(), \"Shelf\"))");
    }

    @Test
    void shouldAnswerNotFoundWhenTheReferencedRowDoesNotExist() {

        final String resolver = new JpaReferenceWrites(book(List.of())).resolver("entityManager").toString();

        assertThat(resolver).contains("final T found = entityManager.find(type, id);").contains(REFUSAL);
    }

    @Test
    void shouldRebuildAnEntityThatIsItsOwnModelWithTheResolvedReference() {

        final String helper = JpaReferenceWrites.forEntityModel(book(List.of())).entityHelper(BOOK_ENTITY).toString();

        assertThat(helper).contains("return entity.toBuilder()")
            .contains(".shelf(entity.getShelf() == null ? null : reference(com.example.ShelfEntity.class, "
                + "entity.getShelf().getId(), \"Shelf\"))")
            .contains(".build();");
    }

    @Test
    void shouldLeaveCascadingReferenceAsSentWhenEntityIsItsOwnModel() {

        assertThat(JpaReferenceWrites.forEntityModel(book(List.of("MERGE"))).applies()).isFalse();
    }

    @Test
    void shouldWrapTheMappedEntityOnlyWhenReferenceIsWritten() {

        final CodeBlock mapped = CodeBlock.of("mapper.toEntity(model)");

        assertThat(new JpaReferenceWrites(book(List.of())).wrap(mapped, CodeBlock.of(MODEL)))
            .hasToString("withReferences(mapper.toEntity(model), model)");
    }

    @Test
    void shouldWrapAnEntityModelWithItsReferencesResolved() {

        assertThat(JpaReferenceWrites.forEntityModel(book(List.of())).wrap(CodeBlock.of(MODEL)))
            .hasToString("withReferences(model)");
    }

    @Test
    void shouldAskTheReferencedEntitysOwnershipWhenTheCallerMustReadTheRowItNames() {

        final JpaReferenceWrites references = new JpaReferenceWrites(book(List.of(), ownedShelf()));

        assertThat(references.helper(BOOK_ENTITY, BOOK_MODEL).toString())
            .contains("entity.setShelf(model.getShelf() == null ? null : readableReference("
                + "com.example.ShelfEntity.class, model.getShelf().getId(), \"Shelf\", "
                + "shelfOwnership.readableReference(entityManager, com.example.ShelfEntity.class, "
                + "model.getShelf().getId(), \"com.example.BookEntity\", \"shelf\")))");
        assertThat(references.checksReadScope()).isTrue();
    }

    @Test
    void shouldAnswerNotFoundForRowTheCallerMayNotReadExactlyAsForMissingOne() {

        final String resolver = new JpaReferenceWrites(book(List.of(), ownedShelf())).ownedResolver().toString();

        assertThat(resolver).contains("if (!readable) {")
            .contains(REFUSAL)
            .contains("return reference(type, id, name);");
    }

    @Test
    void shouldCheckNothingWhenTheReferencedEntityIsNotOwned() {

        final JpaReferenceWrites references = new JpaReferenceWrites(book(List.of()));

        assertThat(references.checksReadScope()).isFalse();
        assertThat(references.helper(BOOK_ENTITY, BOOK_MODEL).toString()).doesNotContain("readableReference");
    }

    @Test
    void shouldInjectTheReferencedEntitysOwnershipBeanIntoTheAdapter() {

        final JpaReferenceWrites references = new JpaReferenceWrites(book(List.of(), ownedShelf()));
        final TypeSpec.Builder adapter = TypeSpec.classBuilder("BookPersistenceAdapter");
        final MethodSpec.Builder constructor = MethodSpec.constructorBuilder();

        references.injectTargets(adapter, constructor, "this.$N = $N");

        assertThat(adapter.build().toString()).contains("private final com.example.ShelfOwnershipSpec shelfOwnership;");
        assertThat(constructor.build().toString()).contains("final com.example.ShelfOwnershipSpec shelfOwnership")
            .contains("this.shelfOwnership = shelfOwnership;");
    }

    @Test
    void shouldLeaveTheReferenceAnEntityIsOwnedThroughToTheWritableParentCheck() {

        final EntityMetadata ownedThroughShelf = book(List.of(), ownedShelf(),
            PersistenceFlags.withOwnership(false, false, false, OwnershipConfig.throughParent(SHELF_FIELD)));

        assertThat(ownedThroughShelf.ownedTargetReferences()).isEmpty();
        assertThat(book(List.of(), ownedShelf()).ownedTargetReferences()).hasSize(1);
    }

    private static TargetAccess ownedShelf() {

        return new TargetAccess(SHELF, "\"owner\"", "", List.of(), false);
    }

    private static EntityMetadata book(final List<String> cascade) {

        return book(cascade, TargetAccess.NONE);
    }

    private static EntityMetadata book(final List<String> cascade, final TargetAccess access) {

        return book(cascade, access, PersistenceFlags.NONE);
    }

    private static
        EntityMetadata book(final List<String> cascade, final TargetAccess access, final PersistenceFlags flags) {

        final ClassName shelf = ClassName.get(PACKAGE, SHELF);
        final RelationshipDescriptor toShelf = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE, "ShelfEntity"), shelf,
                ClassName.get(PACKAGE, "ShelfEntityMapper"), ClassName.get(PACKAGE, "ShelfModel"), InverseReads.NONE),
            new RelationshipMapping(false, "", SHELF_FIELD, false),
            new RelationshipPersistence(false, cascade, "", false), RelationshipCodegen.NONE, access);
        final DtoTypology typology = DtoTypology.single(ClassName.get(PACKAGE, "BookDto"), BOOK_MODEL,
            ClassName.get(PACKAGE, "BookDtoMapper"), ClassName.get(PACKAGE, "BookEntityMapper"));
        final ClassName uuid = ClassName.get("java.util", "UUID");

        return EntityMetadata.builder()
            .naming(PACKAGE, BOOK_NAME, ClassName.get(PACKAGE, BOOK_NAME), BOOK_ENTITY, typology)
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(
                List.of(new PropertyDescriptor(SHELF_FIELD, shelf, List.of(), false, false, false, toShelf)), List.of())
            .api(CrudOperationSet.all(), "/books")
            .persistence("book", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .build();
    }
}
