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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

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
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the lookup suite {@link EntityCliFunctionalTestEmitter} mixes into the command-line functional test of
 * an entity that declares a business key.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityCliFunctionalTestEmitterTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String COURIER = "Courier";

    /** The key property. */
    private static final String REFERENCE = "reference";

    /** The lookup suite's interface name. */
    private static final String LOOKUP_SUITE = "FTCliBusinessKeyTest";

    /** The key getter the suite reads the saved key from. */
    private static final String SAVED_KEY = "getBusinessKeyArguments()";

    @Test
    void shouldMixLookupSuiteInWhenEntityDeclaresReproducibleKey() {

        final String emitted = String.valueOf(emit(entity(ClassName.get(String.class), allOperations())));

        assertThat(emitted).contains(LOOKUP_SUITE).contains(SAVED_KEY).contains("getAbsentBusinessKeyArguments()");
    }

    @Test
    void shouldHandSuiteSavedKeyAndAbsentKey() {

        final String emitted = String.valueOf(emit(entity(ClassName.get(String.class), allOperations())));

        assertThat(emitted).contains("return new String[] {\"Sample Reference\"}")
            .contains("return new String[] {\"absent-business-key\"}");
    }

    @Test
    void shouldHandSuiteIntegralKeysAsText() {

        final String emitted = String.valueOf(emit(entity(ClassName.get(Integer.class), allOperations())));

        assertThat(emitted).contains("return new String[] {\"100\"}").contains("return new String[] {\"-1\"}");
    }

    @Test
    void shouldNotMixLookupSuiteInWhenEntityDeclaresNoKey() {

        final String emitted = String.valueOf(emit(unkeyed()));

        assertThat(emitted).doesNotContain(LOOKUP_SUITE);
    }

    @Test
    void shouldNotMixLookupSuiteInWhenGroupIsScopedToWrites() {

        final String emitted
            = String.valueOf(emit(entity(ClassName.get(String.class), EnumSet.of(CrudOperation.SAVE))));

        // The subcommand is not generated for a group scoped away from reads, so there is nothing to read.
        assertThat(emitted).doesNotContain(LOOKUP_SUITE);
    }

    @Test
    void shouldNotMixLookupSuiteInWhenKeyCannotBeReproduced() {

        final String emitted = String.valueOf(emit(entity(ClassName.get(UUID.class), allOperations())));

        assertThat(emitted).doesNotContain(LOOKUP_SUITE);
    }

    private static Set<CrudOperation> allOperations() {

        return EnumSet.noneOf(CrudOperation.class);
    }

    private static JavaFile emit(final EntityMetadata metadata) {

        return EntityCliFunctionalTestEmitter.emit(metadata, "processor",
            GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static EntityMetadata unkeyed() {

        return build(BusinessKeyField.NONE, List.of(), allOperations());
    }

    private static EntityMetadata entity(final TypeName keyType, final Set<CrudOperation> scope) {

        return build(BusinessKeyField.of(List.of(new BusinessKeyField.Component(REFERENCE, keyType))),
            List.of(new PropertyDescriptor(REFERENCE, keyType, List.of(), false, false, false, null)), scope);
    }

    private static EntityMetadata build(
        final BusinessKeyField key, final List<PropertyDescriptor> properties, final Set<CrudOperation> scope) {

        final TypeName uuid = ClassName.get(UUID.class);
        final AdapterPlan plan = new AdapterPlan(EnumSet.of(InputAdapterKind.CLI), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null,
            new CliDirective("", scope));

        return EntityMetadata.builder()
            .naming(PACKAGE, COURIER, ClassName.get(PACKAGE, COURIER), ClassName.get(PACKAGE, COURIER + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/couriers")
            .persistence("courier", SourceKind.RECORD, PersistenceFlags.NONE, InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .businessKey(key)
            .build();
    }
}
