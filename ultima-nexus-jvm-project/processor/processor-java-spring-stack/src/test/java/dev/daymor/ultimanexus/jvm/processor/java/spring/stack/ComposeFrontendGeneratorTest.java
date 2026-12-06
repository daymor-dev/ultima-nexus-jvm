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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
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
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KotlinTypeNames;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.java.spring.DomainTypes;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the multiplatform frontend generators.
 *
 * <p>
 * These assert the rendered text. That the rendered text also compiles and
 * behaves is proven separately, by the checked-in copy of real output the
 * multiplatform frontend runtime compiles and runs.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeFrontendGeneratorTest {

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.shop";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Company";

    /** The REST and frontend route. */
    private static final String PATH = "companies";

    /** The no-inheritance strategy name. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The identifier type. */
    private static final TypeName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The single editable field. */
    private static final String NAME_FIELD = "name";

    /** The fixture entity's package. */
    private static final String TICKET_PACKAGE = "com.example.support";

    /** The fixture entity's simple name. */
    private static final String TICKET_ENTITY = "Ticket";

    /** The fixture entity's REST and frontend route. */
    private static final String TICKETS_PATH = "tickets";

    /** The inheritance discriminator column. */
    private static final String DISCRIMINATOR = "dtype";

    /** The system property naming the test's working directory. */
    private static final String USER_DIR_PROPERTY = "user.dir";

    /** The generated multiplatform frontend subpackage. */
    private static final String COMPOSE_PACKAGE = ".frontend.compose";

    @Test
    void shouldEmitTheStateHolderIntoTheMultiplatformFrontendPackage() {

        final ComposeStateGenerator generator = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none());

        assertThat(generator.packageName()).isEqualTo(PACKAGE_NAME + COMPOSE_PACKAGE);
        assertThat(generator.fileName()).isEqualTo("CompanyScreenState.kt");
    }

    @Test
    void shouldExposeAnObservableStateRatherThanMutableFields() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("private val mutableState = MutableStateFlow(CompanyUiState())")
            .contains("public val state: StateFlow<CompanyUiState> = mutableState.asStateFlow()");
    }

    @Test
    void shouldGiveEachEditableFieldAnIntentAndFormSlot() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("val name: String = \"\"").contains("public fun editName(value: ");
    }

    @Test
    void shouldReportFailedLoadAsStateRatherThanLettingItEscape() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("catch (failure: KmpClientException)")
            .contains("load = failure.toLoadState()")
            .as("the exception's own words are the developer's, and must never reach a screen")
            .doesNotContain("failure.message");
    }

    @Test
    void shouldTakeTheScopeItRunsInRatherThanOwningLifecycle() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("lifecycle ownership differs per target, so the holder is given its scope")
            .contains("private val scope: CoroutineScope");
    }

    @Test
    void shouldHoldNumbersAsTypedTextAndParseThemLeniently() {

        final String source = new ComposeStateGenerator(metadata(), numericView(), StoreFileConfigs.none()).generate();

        assertThat(source).as("a half-typed number must survive a recomposition, so the form holds the text")
            .contains("val quantity: String = \"\"");
        assertThat(source).as("parsing must not throw mid-keystroke").contains("quantity.toIntOrNull()");
    }

    @Test
    void shouldReportAnUnparseableNumberAsFieldError() {

        final String source = new ComposeStateGenerator(metadata(), numericView(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("put(\"quantity\", FieldError.NOT_A_NUMBER)");
    }

    @Test
    void shouldWithholdRequiredErrorsUntilTheFormIsSubmitted() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("an untouched form must not accuse the user of leaving fields blank")
            .contains("if (submitted && name.isBlank()) put(\"name\", FieldError.REQUIRED)");
    }

    @Test
    void shouldValidateTheFormAsItWillBeAfterSubmitting() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("checking the pre-submit form would find an untouched form valid and send it")
            .contains("it.copy(form = it.form.copy(submitted = true))");
    }

    @Test
    void shouldMutateStateThroughUpdateSoConcurrentKeystrokesSurvive() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("a read-then-assign silently discards an edit that landed mid-flight")
            .contains("mutableState.update {")
            .doesNotContain("mutableState.value = ");
    }

    @Test
    void shouldCancelTheSupersededReadSoAnOlderResultCannotLandLast() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("private var reading: Job?").contains("reading?.cancel()");
    }

    @Test
    void shouldBranchSubmitOnTheRecordBeingEdited() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).as("submitting while editing must replace, not create a copy")
            .contains("client.updateById(editing, ")
            .contains("val editing: String? = null");
    }

    @Test
    void shouldRunTheSuccessCallbackOnlyAfterTheWriteLanded() {

        final String source = new ComposeStateGenerator(metadata(), view(), StoreFileConfigs.none()).generate();

        assertThat(source).contains("onSuccess(saved)").doesNotContain("onSuccess()");
    }

    @Test
    void shouldMatchTheCheckedInRuntimeFixtureSoDriftFailsTestsInsteadOfHiding() throws IOException {

        final EntityMetadata ticket = ticketMetadata();
        final ComposeStateGenerator generator
            = new ComposeStateGenerator(ticket, ticketView(), StoreFileConfigs.none());
        final String fixture = Files.readString(fixturePath(), StandardCharsets.UTF_8);

        // The fixture is verbatim generator output modulo three documented substitutions: its
        // package, and the client and DTO type names flattened into the fixture's own package.
        // Applying the substitutions in reverse must reproduce the generator's output exactly —
        // anything else means the fixture drifted from the template and no longer proves it.
        final String expected = fixture
            .replace("package dev.daymor.ultimanexus.kmp.frontend.generated", "package " + generator.packageName())
            .replace("TicketClient", "com.example.support.client.kmp.TicketClient")
            .replace("TicketResponse", KotlinTypeNames.render(DomainTypes.responseOf(ticket)))
            .replace("TicketRequest", KotlinTypeNames.render(DomainTypes.requestOf(ticket)));

        assertThat(generator.generate())
            .as("regenerate kmp-frontend's checked-in TicketScreenState.kt when the template changes")
            .isEqualTo(expected);
    }

    private static Path fixturePath() {

        Path directory = Path.of(System.getProperty(USER_DIR_PROPERTY)).toAbsolutePath();

        while (directory != null) {

            final Path candidate = directory.resolve("kmp/kmp-frontend/src/commonTest/kotlin/dev/daymor"
                + "/ultimanexus/kmp/frontend/generated/TicketScreenState.kt");

            if (Files.exists(candidate)) {

                return candidate;
            }
            directory = directory.getParent();
        }
        throw new IllegalStateException(
            "The checked-in fixture was not found above " + System.getProperty(USER_DIR_PROPERTY));
    }

    private static FrontendViewModel ticketView() {

        return FrontendViewModel.of(TICKETS_PATH,
            List.of(FrontendFieldModel.of("title", "Title", ClassName.get(String.class), false, true, true),
                FrontendFieldModel.of("priority", "Priority", TypeName.INT, false, true, false),
                FrontendFieldModel.of("urgent", "Urgent", TypeName.BOOLEAN, false, true, false)),
            false, Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static EntityMetadata ticketMetadata() {

        return EntityMetadata.builder()
            .naming(TICKET_PACKAGE, TICKET_ENTITY, ClassName.get(TICKET_PACKAGE, TICKET_ENTITY),
                ClassName.get(TICKET_PACKAGE, TICKET_ENTITY + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), TICKETS_PATH)
            .persistence("ticket", SourceKind.RECORD, PersistenceFlags.NONE,
                new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""), PersistenceConfig.EMPTY)
            .build();
    }

    private static FrontendViewModel numericView() {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of("quantity", "Quantity", TypeName.INT, false, true, false)), false,
            Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static FrontendViewModel view() {

        return FrontendViewModel.of(PATH,
            List.of(FrontendFieldModel.of(NAME_FIELD, "Name", ClassName.get(String.class), false, true, true)), false,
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
