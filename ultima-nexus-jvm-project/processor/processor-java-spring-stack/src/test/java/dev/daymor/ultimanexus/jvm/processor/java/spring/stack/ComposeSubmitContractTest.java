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
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the save contract the generated Compose state holder and form share.
 *
 * <p>
 * The save discarded the row the server returned, so a caller could not create a record and go on to
 * use it; a second tap could send the same create twice; and every hand-written form had to repeat the
 * wording of a field error. These pin the shape that replaced each.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeSubmitContractTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Company";

    /** The REST and frontend route. */
    private static final String PATH = "companies";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The inheritance discriminator the builder requires but the fixture does not use. */
    private static final String DISCRIMINATOR = "dtype";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    @Test
    void shouldHandTheSavedRowToTheSuccessCallbackSoCallersCanUseTheRecordTheyMade() {

        // Act
        final String state = stateSource();

        // Assert
        assertThat(state).as("discarding the returned row leaves create-then-link impossible")
            .contains("public fun submit(onSuccess: (")
            .contains("?) -> Unit = {})")
            .contains("val saved = if (editing == null) {\n")
            .contains("onSuccess(saved)");
    }

    @Test
    void shouldRefuseSecondSubmitWhileSavingIsInFlight() {

        // Act
        final String state = stateSource();

        // Assert
        assertThat(state).as("a double tap would otherwise send the same create twice")
            .contains("val saving: Boolean = false,")
            .contains("if (!form.isValid || current.saving) {")
            .contains("mutableState.update { it.copy(saving = true) }")
            .contains("it.copy(load = failure.toLoadState(), saving = false)");
    }

    @Test
    void shouldDisableSaveWhileSavingIsInFlight() {

        // Act
        final String screens = screensSource();

        // Assert
        assertThat(screens).as("a save button left enabled mid-write invites a duplicate create")
            .contains("enabled = !current.saving,\n")
            .contains("modifier = Modifier.pointerCursor(!current.saving),");
    }

    @Test
    void shouldWordFieldErrorsThroughTheRuntimeRatherThanPrivateCopy() {

        // Act
        final String screens = screensSource();

        // Assert
        assertThat(screens).as("a private mapping has to be repeated by every hand-written form")
            .contains("text = uiText(error.message),")
            .doesNotContain("private fun message(")
            .doesNotContain("import dev.daymor.ultimanexus.kmp.frontend.FieldError\n");
    }

    private static String stateSource() {

        return new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();
    }

    private static String screensSource() {

        return new ComposeScreenGenerator(metadata(), view(), StoreFileConfigs.none()).generate();
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of("name", "Name", ClassName.get(String.class), false, true, true)), false,
            Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .build();
    }
}
