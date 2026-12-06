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
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.ParameterizedTypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipCodegen;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipKind;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipMapping;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipPersistence;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that an entity whose collection declares {@code CHILDREN_EDITOR} gets the ordered-children editor on its
 * generated Vaadin form and htmx edit page, bound to the accessor the child's stack generates, and that a client-bound
 * form, which has no such accessor, does not.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendChildrenGeneratorTest {

    /** The child's package, where its stack generates the accessor. */
    private static final String CHILD_PACKAGE = "com.example.book";

    /** The path the editor is served and posted at, as the generated source writes it. */
    private static final String PATH = "\"/ui/parcels/\" + id + \"/children/books\"";

    /** The generated htmx controller of the editors. */
    private static final String CONTROLLER = "ParcelHtmxChildrenController";

    /** The entity's lower-case name. */
    private static final String PARCEL_NAME = "parcel";

    /** The collection declaring the editor. */
    private static final String BOOKS = "books";

    @Test
    void shouldNameTheAccessorTheChildsStackGeneratesAfterTheParentAndTheCollection() {

        final List<FrontendChildrenEditors.Editor> editors
            = FrontendChildrenEditors.of(parcel(FrontendGeneratorFixtures.SERVICE, true), binding(true));

        assertThat(editors).singleElement().satisfies(editor -> {

            assertThat(editor.collection()).isEqualTo(BOOKS);
            assertThat(editor.accessor())
                .isEqualTo(ClassName.get(CHILD_PACKAGE, "ParcelBooksFrontendChildrenAccessor"));
            assertThat(editor.param()).isEqualTo("booksChildren");
        });
    }

    @Test
    void shouldOfferNoEditorForCollectionThatDeclaresNone() {

        assertThat(FrontendChildrenEditors.of(parcel(FrontendGeneratorFixtures.SERVICE, false), binding(true)))
            .isEmpty();
    }

    @Test
    void shouldOfferNoEditorOnTheClientBinding() {

        assertThat(FrontendChildrenEditors.of(parcel(FrontendGeneratorFixtures.CLIENT, true), binding(false)))
            .isEmpty();
    }

    @Test
    void shouldShowTheEditorBelowTheVaadinFormOfAnEditedRecord() {

        final String form = generated(FrontendGeneratorFixtures.SERVICE, "ParcelFormView");

        assertThat(form).contains("final ParcelBooksFrontendChildrenAccessor booksChildren",
            "add(new ChildrenEditor<>(\"Parcel\", booksChildren, id -> UUID.fromString(id)));");
    }

    @Test
    void shouldLoadTheEditorOnTheHtmxEditPage() {

        final String controller = generated(FrontendGeneratorFixtures.SERVICE, "ParcelHtmxController");

        assertThat(controller)
            .contains("model.addAttribute(\"unChildrenPaths\", List.of(\"/ui/parcels/\" + id + \"/children/books\"));");
    }

    @Test
    void shouldServeTheEditorFromItsOwnHtmxController() {

        final String controller = generated(FrontendGeneratorFixtures.SERVICE, CONTROLLER);

        assertThat(controller).contains("@GetMapping(\"/{id}/children/books\")",
            "@PostMapping(\"/{id}/children/books\")",
            "private final ParcelBooksFrontendChildrenAccessor booksChildren;",
            "HtmxChildrenSubmission submission = HtmxChildren.read(params, booksChildren.fields());",
            "if (submission.save()) {", "booksChildren.replace(id, submission.rows());",
            "HtmxChildren.savedView(textResolver, \"Parcel\", booksChildren, " + PATH + ", booksChildren.rows(id))",
            "HtmxChildren.view(textResolver, \"Parcel\", booksChildren, " + PATH + ", submission.rows())");
    }

    @Test
    void shouldGenerateNoChildrenControllerOnTheClientBinding() {

        final List<String> names
            = files(FrontendGeneratorFixtures.CLIENT).stream().map(file -> file.typeSpec.name).toList();

        assertThat(names).doesNotContain(CONTROLLER);
    }

    private static FrontendBinding binding(final boolean service) {

        String dataAccess = FrontendGeneratorFixtures.CLIENT;

        if (service) {

            dataAccess = FrontendGeneratorFixtures.SERVICE;
        }
        final EntityMetadata metadata = parcel(dataAccess, true);

        return new FrontendBinding(metadata, metadata.adapterPlan().frontendDirective());
    }

    private static EntityMetadata parcel(final String dataAccess, final boolean editor) {

        final ClassName book = ClassName.get(CHILD_PACKAGE, "Book");
        final RelationshipDescriptor books = new RelationshipDescriptor(
            new RelationshipKind(RelationshipDescriptor.Type.ONE_TO_MANY, ClassName.get(CHILD_PACKAGE, "BookEntity"),
                book),
            new RelationshipMapping(false, PARCEL_NAME, PARCEL_NAME, false),
            new RelationshipPersistence(false, List.of(), "", false),
            new RelationshipCodegen(false, false, false, false, false, false, true, editor));
        final PropertyDescriptor property = new PropertyDescriptor(BOOKS,
            ParameterizedTypeName.get(ClassName.get(Set.class), book), List.of(), false, false, false, books);

        return FrontendGeneratorFixtures.metadata(dataAccess, List.of(property));
    }

    private static String generated(final String dataAccess, final String simpleName) {

        return files(dataAccess).stream()
            .filter(file -> file.typeSpec.name.equals(simpleName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no generated " + simpleName))
            .toString();
    }

    private static List<JavaFile> files(final String dataAccess) {

        final EntityMetadata metadata = parcel(dataAccess, true);
        final List<JavaFile> sink = new ArrayList<>();
        new FrontendViewGenerator(metadata, FrontendGeneratorFixtures.PROCESSOR,
            metadata.adapterPlan().frontendDirective(), Set.of(), ExportConfig.disabled(),
            FrontendViewGenerator.LiveConfig.disabled(), StoreFileConfigs.none()).appendTo(sink);

        return sink;
    }
}
