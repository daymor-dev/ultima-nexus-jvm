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
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.BusinessKeyField;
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
 * Unit tests for {@link CliBusinessKeyCommand}: when the command group carries the lookup, what the subcommand reads
 * and prints, and that the generated class compiles.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CliBusinessKeyCommandTest {

    /** Source package of the showcase entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** Source simple name of the showcase entity. */
    private static final String ENTITY_NAME = "Dispatch";

    /** Canonical processor name written to {@code @Generated}. */
    private static final String PROCESSOR_NAME = "test.Processor";

    /** The UUID id type the showcase entity is keyed by. */
    private static final ClassName UUID_TYPE = ClassName.get(UUID.class);

    /** The text type of the keys. */
    private static final ClassName TEXT = ClassName.get(String.class);

    /** The integer type of a compound key's second property. */
    private static final ClassName INTEGER = ClassName.get(Integer.class);

    /** The first key property. */
    private static final String REGION = "region";

    /** The second key property. */
    private static final String SERIAL = "serial";

    /** The key type of a one-property key's service. */
    private static final String TEXT_KEY = "String";

    /** The key type of a compound key's service. */
    private static final String MAP_KEY = "java.util.Map<String, Object>";

    /** What opens the declaration of a generated class. */
    private static final String CLASS_PREFIX = "class ";

    /** The simple name of the generated subcommand. */
    private static final String SUBCOMMAND = "FindByBusinessKey";

    /** The subcommand's name. */
    private static final String COMMAND = "name = \"find-by-business-key\"";

    @Test
    void shouldTakeOnePositionalArgumentPerKeyPropertyInKeyOrder() {

        final String code = type(compound(allOperations()));

        assertThat(code).contains(COMMAND)
            .contains("index = \"0\"")
            .contains("paramLabel = \"<region>\"")
            .contains("private String region;")
            .contains("index = \"1\"")
            .contains("paramLabel = \"<serial>\"")
            .contains("private Integer serial;");
    }

    @Test
    void shouldPassTheOrderedMapWhenTheKeyIsCompound() {

        final String code = type(compound(allOperations()));

        assertThat(code).contains("final Map<String, Object> businessKey = new LinkedHashMap<>();")
            .contains("businessKey.put(\"region\", region);")
            .contains("businessKey.put(\"serial\", serial);")
            .contains("lookup.run(businessKey, tenant, spec.commandLine().getOut(), spec.commandLine().getErr())");
    }

    @Test
    void shouldPassThePropertyItselfWhenTheKeyHasOneProperty() {

        final String code = type(single(allOperations()));

        assertThat(code)
            .contains("lookup.run(region, tenant, spec.commandLine().getOut(), spec.commandLine().getErr())")
            .doesNotContain("LinkedHashMap");
    }

    @Test
    void shouldReadAsTheConfiguredPrincipalAndTheCommandsTenant() {

        final String code = type(single(allOperations()));

        // The principal is what confines an owned entity's read; the tenant confines a tenant-scoped one.
        assertThat(code).contains("principalBinder.getIfAvailable(InboundPrincipalBinder::noop)")
            .contains("principal.getIfAvailable(CliPrincipal::anonymous)")
            .contains("names = \"--tenant\"");
    }

    @Test
    void shouldCarryLookupInCommandGroupWhenEntityDeclaresKey() {

        final String group
            = new CliCommandConfigGenerator(single(allOperations()), PROCESSOR_NAME).generate().toString();

        assertThat(group).contains("DispatchCli." + SUBCOMMAND + ".class").contains(CLASS_PREFIX + SUBCOMMAND);
    }

    @Test
    void shouldNotCarryTheLookupWhenTheEntityDeclaresNoKey() {

        final String group
            = new CliCommandConfigGenerator(metadata(allOperations(), BusinessKeyField.NONE, List.of()), PROCESSOR_NAME)
                .generate()
                .toString();

        assertThat(group).doesNotContain(SUBCOMMAND);
    }

    @Test
    void shouldNotCarryTheLookupWhenTheGroupIsScopedToWritesOnly() {

        final String group
            = new CliCommandConfigGenerator(single(scoped(CrudOperation.SAVE)), PROCESSOR_NAME).generate().toString();

        assertThat(group).doesNotContain(SUBCOMMAND);
    }

    @Test
    void shouldCarryTheLookupWhenTheGroupIsScopedToTheReadOfOneRow() {

        final String group
            = new CliCommandConfigGenerator(single(scoped(CrudOperation.FIND_BY_ID)), PROCESSOR_NAME).generate()
                .toString();

        assertThat(group).contains(CLASS_PREFIX + SUBCOMMAND).doesNotContain(CLASS_PREFIX + "Save");
    }

    @Test
    void shouldCompileTheCompoundKeyCommand(@TempDir final Path directory) throws IOException {

        assertThat(CliCommandCompilation.errors(directory, compound(allOperations()), MAP_KEY)).isEmpty();
    }

    @Test
    void shouldCompileTheOnePropertyKeyCommand(@TempDir final Path directory) throws IOException {

        assertThat(CliCommandCompilation.errors(directory, single(allOperations()), TEXT_KEY)).isEmpty();
    }

    @Test
    void shouldReportTypeErrorWhenTheServiceTakesAnotherKeyType(@TempDir final Path directory) throws IOException {

        // Proves the harness bites: the compound command hands a map to a service keyed by a string.
        assertThat(CliCommandCompilation.errors(directory, compound(allOperations()), TEXT_KEY)).isNotEmpty();
    }

    private static String type(final EntityMetadata metadata) {

        return JavaFile.builder(PACKAGE_NAME,
            TypeSpec.classBuilder("Holder").addType(CliBusinessKeyCommand.of(metadata).orElseThrow().type()).build())
            .build()
            .toString();
    }

    private static AdapterPlan allOperations() {

        return scoped();
    }

    private static AdapterPlan scoped(final CrudOperation... operations) {

        final Set<CrudOperation> carried = EnumSet.noneOf(CrudOperation.class);
        carried.addAll(List.of(operations));
        return new AdapterPlan(EnumSet.of(InputAdapterKind.CLI), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null,
            new CliDirective("", carried));
    }

    private static EntityMetadata single(final AdapterPlan plan) {

        return keyed(plan, BusinessKeyField.of(List.of(new BusinessKeyField.Component(REGION, TEXT))),
            List.of(property(REGION, TEXT)));
    }

    private static EntityMetadata compound(final AdapterPlan plan) {

        return keyed(plan,
            BusinessKeyField.of(
                List.of(new BusinessKeyField.Component(REGION, TEXT), new BusinessKeyField.Component(SERIAL, INTEGER))),
            List.of(property(REGION, TEXT), property(SERIAL, INTEGER)));
    }

    private static EntityMetadata keyed(
        final AdapterPlan plan, final BusinessKeyField key, final List<PropertyDescriptor> properties) {

        return metadata(plan, key, properties);
    }

    private static PropertyDescriptor property(final String name, final TypeName type) {

        return new PropertyDescriptor(name, type, List.of(), false, false, false, null);
    }

    private static EntityMetadata metadata(
        final AdapterPlan plan, final BusinessKeyField key, final List<PropertyDescriptor> properties) {

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/dispatches")
            .persistence("dispatch", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .businessKey(key)
            .build();
    }
}
