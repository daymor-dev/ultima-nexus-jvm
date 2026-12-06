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
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.FieldConstraints;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.ClientDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldListing;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FieldSurface;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendViewModel.FrontendFieldModel;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.kmp.KmpOutput;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfig;
import dev.daymor.ultimanexus.jvm.processor.common.storefile.StoreFileConfigs;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the drift report on a scaffolded Compose screen written
 * before a parameter the generated screens now take.
 *
 * <p>
 * The scaffold is written once and never overwritten, so a consumer's edits
 * survive, and every parameter it forwards has a default, so an old scaffold
 * still compiles while the capability behind the missing parameter stays
 * unreachable. The report is the only thing that says so; these tests pin that
 * it names what is missing and stays silent when nothing is, and that the list
 * it compares against matches what the scaffold actually declares.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ComposeScaffoldDriftTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Ticket";

    /** The entity's lower-case name, used as its client directive and table. */
    private static final String LOWER_NAME = "ticket";

    /** The entity's REST path. */
    private static final String PATH = "/tickets";

    /** The UUID id type the entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    /** The entity's attachments: one, so the scaffold forwards the attachment parameters. */
    private static final StoreFileConfigs STORING
        = StoreFileConfigs.of(StoreFileConfig.single("", "", List.of(), FileDisposition.AUTO));

    @Test
    void shouldListEveryParameterTheScaffoldDeclares() {

        final String scaffold = new ComposeScreenOwnerGenerator(metadata(), STORING).generate();

        assertThat(ComposeScreenOwnerGenerator.scaffoldParameters())
            .as("a parameter the scaffold declares but the list omits is one the report can never flag")
            .allSatisfy(parameter -> assertThat(scaffold).contains(parameter + ": "));
    }

    @Test
    void shouldNameTheParametersAnOlderScaffoldLacks(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment = environment(root);
        writeScaffold(root, "@Composable\nfun TicketDetailScreen(id: String) = DefaultTicketDetailScreen(id = id)\n");

        ComposeFrontendEmitter.emit(metadata(), view(), STORING, environment, new ComposeThemeEmitter(),
            ClientCapabilities.none());

        assertThat(environment.recorded().notes()).singleElement().asString().contains("picker").contains("onOpenFile");
    }

    @Test
    void shouldStaySilentWhenTheScaffoldIsCurrent(@TempDir final Path root) throws IOException {

        final FakeSourceEnvironment environment = environment(root);
        writeScaffold(root, new ComposeScreenOwnerGenerator(metadata(), STORING).generate());

        ComposeFrontendEmitter.emit(metadata(), view(), STORING, environment, new ComposeThemeEmitter(),
            ClientCapabilities.none());

        assertThat(environment.recorded().notes()).isEmpty();
    }

    private static FakeSourceEnvironment environment(final Path root) {

        return FakeSourceEnvironment.builder()
            .withOption(KmpOutput.OPTION, root.toString())
            .withType(FakeSourceType.of(PACKAGE_NAME + '.' + ENTITY_NAME, SourceShape.RECORD, List.of(), List.of()))
            .build();
    }

    private static void writeScaffold(final Path root, final String content) throws IOException {

        final ComposeScreenOwnerGenerator owned = new ComposeScreenOwnerGenerator(metadata(), STORING);
        final Path directory = Files.createDirectories(root.resolve(owned.packageName().replace('.', '/')));
        Files.writeString(directory.resolve(owned.fileName()), content);
    }

    private static FrontendViewModel view() {

        final FrontendFieldModel title = new FrontendFieldModel("title", "Title", ClassName.get(String.class), false,
            true, true, FieldSurface.of(FieldListing.NONE, FieldConstraints.none()));
        return FrontendViewModel.of(PATH, List.of(title), false, Set.of(FrontendViewModel.COMPOSE), false);
    }

    private static EntityMetadata metadata() {

        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null,
            new ClientDirective(LOWER_NAME, "", false), null, null, null, null);
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, "TicketEntity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(CrudOperationSet.all(), PATH)
            .persistence(LOWER_NAME, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .build();
    }
}
