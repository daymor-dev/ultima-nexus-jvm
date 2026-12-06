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
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendStep;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewShape;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the multi-step form the Compose generator emits.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeWizardGeneratorTest {

    /** The generated package. */
    private static final String PACKAGE_NAME = "com.example.company";

    /** The entity name. */
    private static final String ENTITY_NAME = "Company";

    /** The REST path. */
    private static final String PATH = "companies";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** A field name fixture. */
    private static final String NAME_FIELD = "name";

    /** A second field name fixture. */
    private static final String NOTE_FIELD = "note";

    /** A step title fixture. */
    private static final String BASICS = "Basics";

    /** The branch guarding the final step's content. */
    private static final String LAST_STEP_BRANCH = "if (step == 1) {";

    /** The step-state declaration only a multi-step form needs. */
    private static final String STEP_STATE = "var step by remember { mutableIntStateOf(0) }";

    @Test
    void shouldEmitNoStepMachineryWhenNoWizardWasDeclared() {

        final String source
            = new ComposeScreenGenerator(metadata(), view(FrontendViewShape.UNSTATED), StoreFileConfigs.none())
                .generate();

        assertThat(source).as("a single-page form must not pay for machinery it does not use")
            .doesNotContain(STEP_STATE)
            .doesNotContain("mutableIntStateOf");
    }

    @Test
    void shouldRememberTheCurrentStepInTheScreenWhenStepsAreDeclared() {

        final String source
            = new ComposeScreenGenerator(metadata(), view(wizard()), StoreFileConfigs.none()).generate();

        assertThat(source).as("which page is showing is presentation state, so it stays out of the holder")
            .contains(STEP_STATE)
            .contains("import androidx.compose.runtime.mutableIntStateOf");
    }

    @Test
    void shouldRenderEachStepBehindItsOwnBranch() {

        final String source
            = new ComposeScreenGenerator(metadata(), view(wizard()), StoreFileConfigs.none()).generate();

        assertThat(source).contains("if (step == 0) {").contains(LAST_STEP_BRANCH).contains("Text(text = \"Basics\")");
    }

    @Test
    void shouldOfferSaveOnlyOnTheLastStep() {

        final String source
            = new ComposeScreenGenerator(metadata(), view(wizard()), StoreFileConfigs.none()).generate();

        assertThat(source).as("a save beside step one invites a half-filled record the backend rejects")
            .contains(LAST_STEP_BRANCH)
            .contains("state.submit { onDone() }");
    }

    @Test
    void shouldOfferBackAndNextSoEveryStepIsReachable() {

        final String source
            = new ComposeScreenGenerator(metadata(), view(wizard()), StoreFileConfigs.none()).generate();

        assertThat(source).contains("if (step > 0) {")
            .contains("step--")
            .contains("if (step < 1) {")
            .contains("step++");
    }

    private static FrontendViewShape wizard() {

        return new FrontendViewShape(List.of(), List.of(), List.of(), 0, List.of(),
            List.of(new FrontendStep(BASICS, List.of(NAME_FIELD))), FrontendViewShape.TABLE_LAYOUT);
    }

    private static FrontendViewModel view(final FrontendViewShape shape) {

        return new FrontendViewModel(PATH,
            List.of(FrontendFieldModel.of(NAME_FIELD, "Name", ClassName.get(String.class), false, true, true),
                FrontendFieldModel.of(NOTE_FIELD, "Note", ClassName.get(String.class), false, true, false)),
            false, Set.of(FrontendViewModel.COMPOSE), false, shape);
    }

    private static EntityMetadata metadata() {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "CompanyEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence("company", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, "dtype", ""), PersistenceConfig.EMPTY)
            .build();
    }
}
