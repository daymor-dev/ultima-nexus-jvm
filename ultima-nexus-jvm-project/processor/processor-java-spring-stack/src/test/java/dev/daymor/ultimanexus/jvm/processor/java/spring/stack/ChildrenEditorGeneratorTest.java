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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the accessor the child's stack generates for a parent whose ordered children are edited in place, and when
 * the stack says it cannot.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ChildrenEditorGeneratorTest {

    /** The package the fixture types live in. */
    private static final String PACKAGE = "com.example";

    /** The processor name. */
    private static final String PROCESSOR = "test.Processor";

    /** The parent's collection. */
    private static final String BOOKS = "books";

    /** The child's field naming its parent. */
    private static final String SHELF_FIELD = "shelf";

    /** The child's ordering property. */
    private static final String POSITION = "position";

    /** The statement loading the parent through its own service. */
    private static final String LOAD_PARENT = "final ShelfModel parent = shelfService.findById(parentId);";

    /** Generated text the cases look for. */
    private static final String CREATED_LOCAL = "final BookModel created = BookModel.builder()";

    /** Generated text the cases look for. */
    private static final String SAVE_CREATED = "bookService.save(created)";

    /** Generated text the cases look for. */
    private static final String REQUIRE_PARENT_WRITE = "ParentWriteAccess.require(shelfService, parent);";

    /** Generated text the cases look for. */
    private static final String SYNC = "FrontendChildren.sync(";

    /** Generated text the cases look for. */
    private static final String ACCESSOR_NAME = "ShelfBooksFrontendChildrenAccessor";

    /** Generated text the cases look for. */
    private static final String CONTROLLER_NAME = "ShelfBooksChildrenEditorController";

    /** Generated text the cases look for. */
    private static final String AUTHORIZE_CREATED = "authorizer.authorizeRow(created);";

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The parent record. */
    private static final ClassName SHELF = ClassName.get(PACKAGE, "Shelf");

    /** The type the child's model holds its parent as. */
    private static final ClassName SHELF_MODEL = ClassName.get(PACKAGE, "ShelfModel");

    /** The child record. */
    private static final ClassName BOOK = ClassName.get(PACKAGE, "Book");

    /** The child's generated model. */
    private static final ClassName BOOK_MODEL = ClassName.get(PACKAGE, "BookModel");

    /** What the parent declared. */
    private static final ChildrenEditing EDITING = new ChildrenEditing(BOOKS, SHELF, SHELF_MODEL, UUID_TYPE);

    @Test
    void shouldGenerateAnAccessorNamedAfterTheParentAndItsCollection() {

        final String code = generate(true).toString();

        assertThat(code).contains("package com.example;")
            .contains("@Component")
            .contains("@Transactional")
            .contains("public class ShelfBooksFrontendChildrenAccessor implements FrontendChildrenAccessor<UUID>")
            .contains("public ShelfBooksFrontendChildrenAccessor(final BookService bookService,")
            .contains("final ShelfService shelfService)")
            .contains("return \"books\";")
            .contains("return \"Books\";");
    }

    @Test
    void shouldOfferTheChildsScalarPropertiesButNotItsIdentifierOrderOrParent() {

        final String code = generate(true).toString();

        assertThat(code).contains("new UiChildField(\"title\", \"Title\", true)")
            .contains("new UiChildField(\"pages\", \"Pages\", false)")
            .doesNotContain("new UiChildField(\"position\"")
            .doesNotContain("new UiChildField(\"shelf\"")
            .doesNotContain("new UiChildField(\"id\"");
    }

    @Test
    void shouldReadTheChildrenOfTheParentInTheParentsOrderPageByPage() {

        final String code = generate(true).toString();

        assertThat(code).contains("FilterCriterion.of(\"shelf.id\", Operator.EQ, parentId)")
            .contains("Sort.<BookModel>asc(\"position\")")
            .contains("while (more)")
            .contains("slice.hasNext()");
    }

    @Test
    void shouldStoreEachRowWithItsPlaceInTheListThroughTheChildsService() {

        final String code = generate(true).toString();

        assertThat(code).contains("FrontendChildren.sync(\"books\", stored(parent.getId())")
            .contains(CREATED_LOCAL)
            .contains(SAVE_CREATED)
            .contains(".position(index)")
            .contains(".shelf(parent)")
            .contains("bookService.updateById(stored.getId(), edited)")
            .contains("bookService.deleteById(stored.getId())")
            .doesNotContain("ShelfModel.builder()");
    }

    // The editor URL carries a raw identifier: the parent is read through its own service, which scopes it to what
    // the caller may read, before a single child is shown, and replacing also asks whether the caller may change it.
    @Test
    void shouldReadTheParentThroughItsOwnServiceBeforeShowingOrReplacingItsChildren() {

        final String code = generate(true).toString();

        assertThat(code).contains(LOAD_PARENT)
            .contains("return stored(parent.getId()).stream().map(this::row).toList();")
            .doesNotContain("stored(parentId)");
    }

    @Test
    void shouldAskTheParentsServiceWhetherTheCallerMayChangeItBeforeStoringAnything() {

        final String code = generate(true).toString();

        final int loaded = code.indexOf(LOAD_PARENT, code.indexOf("public void replace("));
        final int checked = code.indexOf(REQUIRE_PARENT_WRITE);
        final int stored = code.indexOf(SYNC);

        assertThat(loaded).isPositive();
        assertThat(checked).isGreaterThan(loaded);
        assertThat(stored).isGreaterThan(checked);
    }

    @Test
    void shouldCarryEveryOtherPropertyOfStoredChildOverAndWriteOnlyWhatChanged() {

        final String code = generate(true).toString();

        assertThat(code).contains("stored.toBuilder()")
            .contains("if (differs(stored, edited))")
            .contains("!Objects.equals(before.getTitle(), after.getTitle())")
            .contains("!Objects.equals(before.getPosition(), after.getPosition())");
    }

    @Test
    void shouldTurnTextIntoThePropertysTypeAndRefuseAnEmptyRequiredOne() {

        final String code = generate(true).toString();

        assertThat(code).contains(".title(FrontendChildren.requiredText(\"title\", row.text(\"title\")))")
            .contains(".pages(FrontendChildren.value(\"pages\", row.text(\"pages\"), text -> Integer.valueOf(text)))");
    }

    @Test
    void shouldGenerateNothingAndSayWhyWhenTheChildIsNotOrdered() {

        final List<String> notes = new ArrayList<>();
        final List<JavaFile> files = new ArrayList<>();

        new ChildrenEditorCoordinator(child(false), PROCESSOR, notes::add).appendTo(files);

        assertThat(files).isEmpty();
        assertThat(notes).singleElement()
            .asString()
            .contains("Shelf.books declares CHILDREN_EDITOR")
            .contains("must declare orderBy");
    }

    @Test
    void shouldGenerateTheAccessorForChildItCanServe() {

        final List<String> notes = new ArrayList<>();
        final List<JavaFile> files = new ArrayList<>();

        new ChildrenEditorCoordinator(child(true), PROCESSOR, notes::add).appendTo(files);

        assertThat(notes).isEmpty();
        assertThat(files).extracting(file -> file.typeSpec.name).containsExactly(ACCESSOR_NAME, CONTROLLER_NAME);
    }

    @Test
    void shouldGenerateAnAuthorizerBeforeTheAccessorWhenTheChildIsSecured() {

        final List<String> notes = new ArrayList<>();
        final List<JavaFile> files = new ArrayList<>();

        new ChildrenEditorCoordinator(child(true, security(SecurityPreAuthConfig.none())), PROCESSOR, notes::add)
            .appendTo(files);

        assertThat(files).extracting(file -> file.typeSpec.name)
            .containsExactly("ShelfBooksChildrenAuthorizer", ACCESSOR_NAME, CONTROLLER_NAME);
    }

    @Test
    void shouldAskTheChildsRoleRulesAfterTheParentsAndBeforeAnythingIsWritten() {

        final String code = generate(true, security(SecurityPreAuthConfig.none())).toString();

        assertThat(code).contains("private final ShelfBooksChildrenAuthorizer authorizer;")
            .contains("final ShelfService shelfService, final ShelfBooksChildrenAuthorizer authorizer)");
        final int read = code.indexOf("authorizer.authorizeRead();");
        final int loaded = code.indexOf(LOAD_PARENT);
        final int write = code.indexOf("authorizer.authorizeWrite();");
        final int parentGuard = code.indexOf(REQUIRE_PARENT_WRITE);

        assertThat(read).isGreaterThan(loaded);
        assertThat(write).isGreaterThan(parentGuard);
        assertThat(code.indexOf(SYNC)).isGreaterThan(write);
        assertThat(code).doesNotContain("authorizeRow");
    }

    @Test
    void shouldAskForEachRowCreatedChangedOrRemovedWhenTheSaveExpressionReadsTheChild() {

        final String code = generate(true,
            security(new SecurityPreAuthConfig("", "", "!#body.title.startsWith('Sealed')", "", "", ""))).toString();

        assertThat(code).contains(CREATED_LOCAL)
            .contains(AUTHORIZE_CREATED)
            .contains("authorizer.authorizeRow(stored);")
            .contains("authorizer.authorizeRow(edited);");
        assertThat(code.indexOf(AUTHORIZE_CREATED)).isLessThan(code.indexOf(SAVE_CREATED));
    }

    @Test
    void shouldNotInjectAnAuthorizerWhenTheChildIsNotSecured() {

        assertThat(generate(true).toString()).doesNotContain("authorizer").doesNotContain("Authorizer");
    }

    private static SecurityConfig security(final SecurityPreAuthConfig preAuth) {

        return new SecurityConfig(true, new SecurityRoleMatrix(List.of("USER"), List.of("EDITOR"), List.of()), preAuth,
            false, CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Map.of());
    }

    private static JavaFile generate(final boolean ordered) {

        return generate(ordered, SecurityConfig.disabled());
    }

    private static JavaFile generate(final boolean ordered, final SecurityConfig security) {

        final EntityMetadata child = child(ordered, security);
        final PropertyDescriptor shelf = child.properties()
            .stream()
            .filter(property -> SHELF_FIELD.equals(property.fieldName()))
            .findFirst()
            .orElseThrow();

        return new ChildrenEditorGenerator(child, shelf.relationship(), PROCESSOR, SHELF_MODEL).generate();
    }

    private static EntityMetadata child(final boolean ordered) {

        return child(ordered, SecurityConfig.disabled());
    }

    private static EntityMetadata child(final boolean ordered, final SecurityConfig security) {

        String orderBy = "";

        if (ordered) {

            orderBy = POSITION;
        }
        final RelationshipDescriptor toParent = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.MANY_TO_ONE, ClassName.get(PACKAGE, "ShelfEntity"), SHELF,
                null, SHELF_MODEL, new InverseReads(BOOKS, true, false, null, orderBy, EDITING)),
            new RelationshipMapping(false, "", SHELF_FIELD, false),
            new RelationshipPersistence(false, List.of(), "", false), RelationshipCodegen.NONE);
        final AnnotationSpec nullable = AnnotationSpec.builder(ProcessorClassNames.NULLABLE).build();
        final AnnotationSpec notBlank
            = AnnotationSpec.builder(ClassName.get("jakarta.validation.constraints", "NotBlank")).build();
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor("id", UUID_TYPE, List.of(nullable), false, false, false, null),
                new PropertyDescriptor("title", TypeName.get(String.class), List.of(notBlank), false, false, false,
                    null),
                new PropertyDescriptor("pages", TypeName.INT.box(), List.of(nullable), false, false, false, null),
                new PropertyDescriptor(POSITION, TypeName.INT.box(), List.of(nullable), false, false, false, null),
                new PropertyDescriptor(SHELF_FIELD, SHELF_MODEL, List.of(nullable), false, false, false, toParent));
        final DtoTypology typology
            = DtoTypology.split(ClassName.get(PACKAGE, "BookRequest"), ClassName.get(PACKAGE, "BookResponse"), null,
                BOOK_MODEL, ClassName.get(PACKAGE, "BookDtoMapper"), ClassName.get(PACKAGE, "BookEntityMapper"));

        return EntityMetadata.builder()
            .naming(PACKAGE, BOOK.simpleName(), BOOK, ClassName.get(PACKAGE, "BookEntity"), typology)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .api(CrudOperationSet.all(), "/books")
            .persistence("book", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .dtoContext(new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security, ObservedConfig.disabled(),
                LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled()))
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA)))
            .propertyCatalog(properties, List.of())
            .build();
    }
}
