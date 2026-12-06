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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendStep;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewShape;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Checks that the attachment templates render structurally valid Kotlin for
 * every entity shape, not only the shape they were written against.
 *
 * <p>
 * Kept apart from the assertions about <em>what</em> the attachment surface
 * emits, because this asks a different question of every combination at once:
 * a template that renders only for one shape leaves an unbalanced brace or an
 * unsubstituted placeholder, and which combination produced it does not change
 * the symptom. The multiplatform frontend runtime compiles and runs one
 * checked-in sample, which cannot cover the matrix; this is the guard for the
 * rest.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    ComposeAttachmentGeneratorTest
 * @since  0.9.0
 */
class ComposeAttachmentShapeTest {

    /** The import a generated signature needs for the stored-file type. */
    private static final String STORED_FILE_IMPORT = "import dev.daymor.ultimanexus.kmp.client.KmpStoredFile";

    /** The import a generated signature needs for the picker type. */
    private static final String FILE_PICKER_IMPORT = "import dev.daymor.ultimanexus.kmp.frontend.FilePicker";

    /** The picker type's simple name, as an absent-ness assertion names it. */
    private static final String FILE_PICKER = "FilePicker";

    /** One Kotlin parameter declaration, capturing its name. */
    private static final Pattern PARAMETER = Pattern.compile("^([a-zA-Z][a-zA-Z0-9]*): .*,$");

    /**
     * The detail screen's parameters the graph is not expected to pass by name.
     *
     * <p>
     * {@code state} and {@code id} it supplies from the route rather than from a parameter of its
     * own, and {@code modifier} is Compose's convention with a default the graph leaves alone.
     * </p>
     */
    private static final Set<String> STRUCTURAL_PARAMETERS = Set.of("state", "id", "modifier");

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.music";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Track";

    /** The REST and frontend route. */
    private static final String PATH = "tracks";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The single named field. */
    private static final String TITLE_FIELD = "title";

    /** The picker parameter name, declared by the default screen and forwarded by the owner. */
    private static final String PICKER = "picker";

    /** The open-attachment callback name, declared by the default screen and forwarded by the owner. */
    private static final String ON_OPEN_FILE = "onOpenFile";

    /** Any leftover template placeholder, which would reach the Kotlin compiler as a syntax error. */
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{[a-zA-Z][a-zA-Z0-9]*\\}");

    @ParameterizedTest
    @MethodSource("shapes")
    void shouldRenderStructurallyValidKotlinForEveryEntityShape(
        final String label, final EntityMetadata entity, final FrontendViewModel surface) {

        final String state = new ComposeStateGenerator(entity, surface, storing()).generate();
        final String screens = new ComposeScreenGenerator(entity, surface, storing()).generate();

        for (final String source: List.of(state, screens)) {

            assertThat(balanced(source, '{', '}')).as(label + ": braces balance").isTrue();
            assertThat(balanced(source, '(', ')')).as(label + ": parentheses balance").isTrue();
            assertThat(PLACEHOLDER.matcher(source).find()).as(label + ": every placeholder substituted").isFalse();
        }
    }

    // The defect this guards against was invisible to a compile check: the owner screen delegates to
    // the default one, and every attachment parameter has a default value, so omitting them compiles
    // and silently yields a screen whose upload action can never appear. The owner file is
    // write-once, so regeneration would not repair an application that already had it.
    @Test
    void shouldForwardEveryAttachmentParameterTheDefaultScreenDeclares() {

        final String owner = new ComposeScreenOwnerGenerator(metadata(), storing()).generate();
        final String defaults = new ComposeScreenGenerator(metadata(), view(false), storing()).generate();

        for (final String parameter: List.of(PICKER, ON_OPEN_FILE)) {

            assertThat(defaults).as("the default screen declares " + parameter).contains(parameter + ": ");
            assertThat(owner).as("the owner screen declares " + parameter).contains(parameter + ": ");
            assertThat(owner).as("the owner screen forwards " + parameter + " rather than defaulting it away")
                .contains(parameter + " = " + parameter);
        }
        assertThat(owner).as("the owner screen's signature names the runtime types it takes")
            .contains(STORED_FILE_IMPORT)
            .contains(FILE_PICKER_IMPORT);
    }

    // The same defect one layer out, and the layer an application actually mounts. The graph builds
    // the detail screen; a parameter it does not pass is unreachable through the documented way to
    // use the generated frontend, and every one of them has a default, so the omission compiles.
    @Test
    void shouldForwardEveryAttachmentParameterFromTheGraphThatMountsTheScreen() {

        final String graph = new ComposeNavigationGenerator(metadata(), storing()).generate();

        for (final String parameter: List.of(PICKER, ON_OPEN_FILE)) {

            assertThat(graph).as("the graph accepts " + parameter).contains(parameter + ": ");
            assertThat(graph).as("the graph forwards " + parameter + " to the detail screen")
                .contains(parameter + " = " + parameter);
        }
        assertThat(graph).as("the graph's signature names the runtime types it takes")
            .contains(STORED_FILE_IMPORT)
            .contains(FILE_PICKER_IMPORT);
    }

    // The assertion whose absence let the same gap appear twice: rather than naming the two
    // parameters that exist today, it compares what the screen declares against what the graph
    // supplies. A parameter added to the screen later and not threaded through fails here.
    @Test
    void shouldSupplyEveryParameterTheDetailScreenDeclaresWithoutDefault() {

        final String owner = new ComposeScreenOwnerGenerator(metadata(), storing()).generate();
        final String graph = new ComposeNavigationGenerator(metadata(), storing()).generate();

        for (final String parameter: detailParametersOf(owner)) {

            assertThat(graph).as(parameter + " is declared by the detail screen and must reach it")
                .contains(parameter + " = ");
        }
    }

    @Test
    void shouldMountNoAttachmentParametersWhenTheEntityStoresNoFiles() {

        final String graph = new ComposeNavigationGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(graph).doesNotContain(PICKER).doesNotContain(ON_OPEN_FILE).doesNotContain(FILE_PICKER);
    }

    @Test
    void shouldScaffoldNoAttachmentParametersWhenTheEntityStoresNoFiles() {

        final String owner = new ComposeScreenOwnerGenerator(metadata(), StoreFileConfigs.none()).generate();

        assertThat(owner).doesNotContain(PICKER).doesNotContain(ON_OPEN_FILE).doesNotContain(FILE_PICKER);
    }

    // Reads the detail function's own parameter list rather than a hardcoded set, so the assertion
    // keeps meaning as the screen grows. `state`, `id` and `modifier` are excluded: the graph
    // supplies the first two from the route and leaves the third to Compose's default.
    private static List<String> detailParametersOf(final String owner) {

        final int start = owner.indexOf("public fun " + ENTITY_NAME + "DetailScreen(");
        assertThat(start).as("the scaffolded owner declares a detail screen").isNotNegative();
        final int end = owner.indexOf(") {", start);
        final List<String> parameters = new ArrayList<>();

        for (final String line: owner.substring(start, end).split("\n")) {

            final Matcher matcher = PARAMETER.matcher(line.strip());

            if (matcher.matches() && !STRUCTURAL_PARAMETERS.contains(matcher.group(1))) {

                parameters.add(matcher.group(1));
            }
        }
        assertThat(parameters).as("the detail screen declares parameters the graph must supply").isNotEmpty();

        return parameters;
    }

    private static Stream<Arguments> shapes() {

        return Stream.of(Arguments.of("online", metadata(), view(false)),
            Arguments.of("offline", metadata(), view(true)),
            Arguments.of("stepped form", metadata(), steppedView(false)),
            Arguments.of("offline stepped form", metadata(), steppedView(true)),
            Arguments.of("no update or delete", readOnlyMetadata(), view(false)),
            Arguments.of("no editable fields", metadata(), displayOnlyView()));
    }

    private static boolean balanced(final String source, final char open, final char close) {

        int depth = 0;

        for (int index = 0; index < source.length(); index++) {

            final char current = source.charAt(index);

            if (current == open) {

                depth++;
            } else if (current == close) {

                depth--;
            }
        }
        return depth == 0;
    }

    private static StoreFileConfigs storing() {

        return StoreFileConfigs
            .of(StoreFileConfig.single("", "", List.of("audio/mpeg", "image/jpeg"), FileDisposition.AUTO));
    }

    private static FrontendViewModel view(final boolean offline) {

        return FrontendViewModel.of(PATH, List.of(titleField(true)), false, Set.of(FrontendViewModel.COMPOSE), offline);
    }

    private static FrontendViewModel steppedView(final boolean offline) {

        final FrontendViewShape stepped = new FrontendViewShape(List.of(), List.of(), List.of(), 0, List.of(),
            List.of(new FrontendStep("Basics", List.of(TITLE_FIELD))), FrontendViewShape.TABLE_LAYOUT);
        return new FrontendViewModel(PATH, List.of(titleField(true)), false, Set.of(FrontendViewModel.COMPOSE), offline,
            stepped);
    }

    // An entity whose every property is read-only has an empty form, which is the shape most likely
    // to render a dangling block.
    private static FrontendViewModel displayOnlyView() {

        return FrontendViewModel.of(PATH, List.of(titleField(false)), false, Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static FrontendFieldModel titleField(final boolean editable) {

        return FrontendFieldModel.of(TITLE_FIELD, "Title", ClassName.get(String.class), false, true, editable);
    }

    private static EntityMetadata metadata() {

        return entityWith(CrudOperationSet.all());
    }

    private static EntityMetadata readOnlyMetadata() {

        return entityWith(CrudOperationSet.of("SAVE", "FIND_BY_ID", "FIND_ALL"));
    }

    private static EntityMetadata entityWith(final CrudOperationSet operations) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(operations, PATH)
            .persistence("track", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
