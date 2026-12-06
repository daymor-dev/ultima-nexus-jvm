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

import java.util.EnumSet;
import java.util.List;

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.CliDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link CliCommandConfigGenerator}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CliCommandConfigGeneratorTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Dispatch";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The inheritance discriminator the builder requires but the entity does not use. */
    private static final String INHERITANCE_NONE = "NONE";

    /** The generated entity simple name. */
    private static final String ENTITY_SIMPLE = "DispatchEntity";

    /** The entity REST path. */
    private static final String REST_PATH = "/dispatches";

    /** The persistence table-base name. */
    private static final String TABLE_BASE = "dispatch";

    /** The inheritance discriminator column the builder requires. */
    private static final String DISCRIMINATOR = "dtype";

    /** The generated save subcommand class declaration. */
    private static final String SAVE_SUBCOMMAND = "class Save";

    /** The generated update subcommand class declaration. */
    private static final String UPDATE_SUBCOMMAND = "class Update";

    /** The generated delete subcommand class declaration. */
    private static final String DELETE_SUBCOMMAND = "class Delete";

    @Test
    void shouldEmitOneSubcommandPerWriteOperationWhenAllEnabled() {

        final String code = generate(cliPlan(""));

        assertThat(code).as("class").contains("class DispatchCli");
        assertThat(code).as("component annotated").contains("@Component");
        assertThat(code).as("command named after entity").contains("name = \"dispatch\"");
        assertThat(code).as("save subcommand").contains(SAVE_SUBCOMMAND);
        assertThat(code).as("update subcommand").contains(UPDATE_SUBCOMMAND);
        assertThat(code).as("delete subcommand").contains(DELETE_SUBCOMMAND);
        assertThat(code).as("dispatcher type").contains("CliCommandDispatcher<UUID, DispatchEntity>");
        assertThat(code).as("uuid parser").contains("UUID::fromString");
        assertThat(code).as("save delegates").contains("dispatcher.onSave(body, tenant)");
        assertThat(code).as("update delegates").contains("dispatcher.onUpdate(id, body, tenant)");
        assertThat(code).as("delete delegates").contains("dispatcher.onDelete(id, tenant)");
    }

    @Test
    void shouldUseTheConfiguredCommandNameWhenPresent() {

        final String code = generate(cliPlan("send"));

        assertThat(code).as("configured command name").contains("name = \"send\"");
    }

    @Test
    void shouldBindOnlyTheCarriedPortWhenScopedToSaveOnly() {

        final CliDirective saveOnly = new CliDirective("", EnumSet.of(CrudOperation.SAVE));
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.CLI), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, saveOnly);

        final String code = generate(plan);

        assertThat(code).as("save subcommand present").contains(SAVE_SUBCOMMAND);
        assertThat(code).as("update subcommand scoped out").doesNotContain(UPDATE_SUBCOMMAND);
        assertThat(code).as("delete subcommand scoped out").doesNotContain(DELETE_SUBCOMMAND);
        assertThat(code).as("only the save port bound")
            .contains("new CliWritePorts<>(service, null, null, null, null)");
    }

    @Test
    void shouldEmitThePatchSubcommandWithApplierWhenPatchEnabledWithJpaOutput() {

        final String code = generate(cliPlan(""));

        assertThat(code).as("patch subcommand present").contains("class Patch");
        assertThat(code).as("patch delegates").contains("dispatcher.onPatch(id, body, tenant)");
        assertThat(code).as("patch applier injected").contains("DispatchPatchApplier patchApplier");
    }

    @Test
    void shouldEmitTheRestoreSubcommandWhenEntityIsRestorable() {

        final PersistenceFlags softDelete = PersistenceFlags.of(false, false, true);
        final PersistenceConfig restorable = new PersistenceConfig(false, false, false, List.of(), List.of(), true);
        final String code
            = new CliCommandConfigGenerator(metadata(CrudOperationSet.all(), cliPlan(""), softDelete, restorable),
                PROCESSOR_NAME).generate().toString();

        assertThat(code).as("restore subcommand present").contains("class Restore");
        assertThat(code).as("restore delegates").contains("dispatcher.onRestore(id, tenant)");
    }

    private static String generate(final AdapterPlan plan) {

        return new CliCommandConfigGenerator(metadata(CrudOperationSet.all(), plan), PROCESSOR_NAME).generate()
            .toString();
    }

    private static AdapterPlan cliPlan(final String command) {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.CLI), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null,
            new CliDirective(command, EnumSet.noneOf(CrudOperation.class)));
    }

    private static EntityMetadata metadata(final CrudOperationSet ops, final AdapterPlan adapterPlan) {

        return metadata(ops, adapterPlan, PersistenceFlags.NONE, PersistenceConfig.EMPTY);
    }

    private static EntityMetadata metadata(
        final CrudOperationSet ops, final AdapterPlan adapterPlan, final PersistenceFlags flags,
        final PersistenceConfig config) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_SIMPLE))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.<PropertyDescriptor>of(), List.of())
            .api(ops, REST_PATH)
            .persistence(TABLE_BASE, SourceKind.RECORD, flags, new InheritanceInfo(INHERITANCE_NONE, DISCRIMINATOR, ""),
                config)
            .adapterPlan(adapterPlan)
            .build();
    }
}
