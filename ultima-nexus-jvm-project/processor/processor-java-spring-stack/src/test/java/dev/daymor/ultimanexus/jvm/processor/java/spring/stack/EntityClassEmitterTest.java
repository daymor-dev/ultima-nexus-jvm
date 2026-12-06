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
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.identity.DefaultIdentityMethodBuilder;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the entity shape {@link EntityClassEmitter} chooses: a
 * table-mapped JPA entity only for an entity persisted through JPA, and a
 * plain object for an entity whose only output is a side effect.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityClassEmitterTest {

    /** Test package name. */
    private static final String PACKAGE_NAME = "com.example";

    /** Test entity name. */
    private static final String ENTITY_NAME = "Invoice";

    /** The JPA annotation that maps a class to a table. */
    private static final String JPA_ENTITY = "@Entity";

    @ParameterizedTest
    @EnumSource(value = OutputAdapterKind.class, names = {
        "HTTP", "AI", "MESSAGING", "NOTIFICATION"
    })
    void shouldEmitPlainObjectWithoutTableMappingWhenEntityHasNoRelationalStore(final OutputAdapterKind output) {

        // Arrange
        final AdapterPlan storeFree = new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(output));

        // Act
        final String code = generate(storeFree);

        // Assert
        assertThat(code).contains("public class InvoiceEntity implements Identifiable<UUID>")
            .doesNotContain(JPA_ENTITY)
            .doesNotContain("jakarta.persistence");
    }

    @Test
    void shouldEmitTableMappedEntityWhenEntityIsPersistedThroughJpa() {

        // Arrange, Act
        final String code = generate(AdapterPlan.DEFAULT);

        // Assert
        assertThat(code).contains(JPA_ENTITY);
    }

    private static String generate(final AdapterPlan plan) {

        final ClassName uuid = ClassName.get("java.util", "UUID");
        final EntityMetadata metadata
            = EntityMetadata.builder()
                .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                    ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
                .idTypeInfo(uuid, uuid)
                .propertyCatalog(List.of(
                    new PropertyDescriptor("amount", TypeName.get(String.class), List.of(), false, false, false, null)),
                    List.of())
                .api(CrudOperationSet.all(), "/invoices")
                .persistence("invoice", SourceKind.RECORD, PersistenceFlags.NONE,
                    new InheritanceInfo("NONE", "dtype", ""), PersistenceConfig.EMPTY)
                .adapterPlan(plan)
                .build();
        return new StackGenerationOrchestrator(new DefaultIdentityMethodBuilder(), "test.Processor")
            .generateEntityOnly(metadata)
            .toString();
    }
}
