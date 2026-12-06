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

import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldListing;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldSurface;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the constraints and keyboard a generated form carries.
 *
 * <p>
 * A constraint the server enforces and the form does not costs the user a round
 * trip to discover, and a numeric field given a text keyboard invites characters
 * the field can never accept. Both are properties of the emitted source, so both
 * are pinned here rather than left to a screen nobody looks at.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeFormConstraintsTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Album";

    /** The REST and frontend route. */
    private static final String PATH = "albums";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The opening of a bound check on the parsed release year. */
    private static final String YEAR_GUARD = "if ((releaseYearValue ?: ";

    /** The bounded numeric field. */
    private static final String YEAR_FIELD = "releaseYear";

    /** The length-bounded text field. */
    private static final String TITLE_FIELD = "title";

    /** The longest title the entity accepts. */
    private static final int TITLE_MAX = 300;

    /** The earliest release year the entity accepts. */
    private static final long YEAR_MIN = 1877L;

    /** The latest release year the entity accepts. */
    private static final long YEAR_MAX = 2100L;

    /** The keyboard-options import, asserted both present and absent. */
    private static final String KEYBOARD_IMPORT = "import androidx.compose.foundation.text.KeyboardOptions";

    /** The error a value below the declared minimum reports. */
    private static final String TOO_SMALL = "FieldError.TOO_SMALL";

    @Test
    void shouldGiveTheNumericFieldItsOwnKeyboard() {

        final String source = screens();

        // A full text keyboard on a numeric field makes the user hunt for the digits and lets them
        // type characters the field parses to nothing.
        assertThat(source).contains("keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),")
            .contains(KEYBOARD_IMPORT)
            .contains("import androidx.compose.ui.text.input.KeyboardType");
    }

    @Test
    void shouldNotImportTheKeyboardTypesWhenNoFieldNeedsThem() {

        final String source
            = new ComposeScreenGenerator(metadata(), textOnlyView(), StoreFileConfigs.none()).generate();

        // An unused import fails a -Werror Kotlin build, and most entities have no numeric field.
        assertThat(source).doesNotContain(KEYBOARD_IMPORT).doesNotContain("KeyboardType");
    }

    @Test
    void shouldApplyTheDeclaredNumericBoundsInTheForm() {

        final String state = new ComposeFormStateGenerator(metadata(), view()).generate();

        // The bound is declared once, on the entity, and both ends must hold the value to it.
        assertThat(state).contains(YEAR_GUARD + YEAR_MIN + ") < " + YEAR_MIN + ')')
            .contains(TOO_SMALL)
            .contains(YEAR_GUARD + YEAR_MAX + ") > " + YEAR_MAX + ')')
            .contains("FieldError.TOO_LARGE");
    }

    @Test
    void shouldApplyTheDeclaredTextLengthInTheForm() {

        final String state = new ComposeFormStateGenerator(metadata(), view()).generate();

        assertThat(state).contains("if (title.length > " + TITLE_MAX + ')').contains("FieldError.TOO_LONG");
    }

    @Test
    void shouldReportTheParseFailureRatherThanTheBoundWhenUnreadable() {

        final String state = new ComposeFormStateGenerator(metadata(), view()).generate();
        final int parseCheck = state.indexOf("FieldError.NOT_A_NUMBER");
        final int boundCheck = state.indexOf(TOO_SMALL);

        // The map is built with put, so the later entry wins: a bound check emitted first would
        // replace "that is not a number" with a less specific message about a value never read.
        assertThat(parseCheck).isNotNegative();
        assertThat(boundCheck).isGreaterThan(parseCheck);
    }

    @Test
    void shouldWordEveryScreenThroughTheCatalogue() {

        final String source = screens();

        // A word that exists only as a literal inside a template cannot be translated without
        // editing the framework, which is the whole reason the catalogue exists.
        assertThat(source).contains("uiText(UiText.EMPTY)")
            .doesNotContain("\"Nothing here yet.\"")
            .doesNotContain("\"This field is required.\"")
            .doesNotContain("\"Enter a number.\"")
            .doesNotContain("\"Choose one of the available options.\"");
    }

    private static String screens() {

        return new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH, List.of(boundedTitle(), boundedYear()), false,
            Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static FrontendViewModel textOnlyView() {

        return FrontendViewModel.of(PATH, List.of(boundedTitle()), false, Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static FrontendFieldModel boundedTitle() {

        return new FrontendFieldModel(TITLE_FIELD, "Title", ClassName.get(String.class), false, true, true,
            FieldSurface.of(FieldListing.NONE, new FieldConstraints(null, null, null, TITLE_MAX, null)));
    }

    private static FrontendFieldModel boundedYear() {

        return new FrontendFieldModel(YEAR_FIELD, "Release Year", TypeName.INT.box(), false, true, false,
            FieldSurface.of(FieldListing.NONE, new FieldConstraints(YEAR_MIN, YEAR_MAX, null, null, null)));
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "AlbumEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("album", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
