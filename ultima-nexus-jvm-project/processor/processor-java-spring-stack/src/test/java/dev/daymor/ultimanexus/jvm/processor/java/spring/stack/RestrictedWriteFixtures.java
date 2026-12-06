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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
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
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

/**
 * Entity metadata mirroring a payroll record whose {@code salary} only the
 * {@code PAYROLL} role may write and whose {@code taxId} is only read-gated,
 * shared by the tests of every generator emitting a restricted-field check.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RestrictedWriteFixtures {

    /** The entity package. */
    static final String PACKAGE_NAME = "com.example.payroll";

    /** The source record's simple name. */
    static final String ENTITY_NAME = "Payroll";

    /** The generated entity class the stack writes. */
    static final ClassName ENTITY_TYPE = ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity");

    /** The annotated source record. */
    static final ClassName SOURCE_TYPE = ClassName.get(PACKAGE_NAME, ENTITY_NAME);

    /** The write-restricted field. */
    static final String SALARY = "salary";

    /** The read-gated field anyone may write. */
    static final String TAX_ID = "taxId";

    /** The role admitted to write the salary. */
    static final String PAYROLL_ROLE = "PAYROLL";

    /** The processor name stamped on generated files. */
    static final String PROCESSOR_NAME = "test.Processor";

    /** The payroll table, which the command line is also named after. */
    private static final String TABLE = "payroll";

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The text type. */
    private static final TypeName TEXT = ClassName.get(String.class);

    private RestrictedWriteFixtures() {

        // Not instantiable
    }

    /**
     * Returns the payroll metadata under the given adapters.
     *
     * @param  plan       the entity's adapters.
     * @param  restricted whether the entity declares its field restrictions.
     * @return            the metadata.
     */
    static EntityMetadata payroll(final AdapterPlan plan, final boolean restricted) {

        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor("employeeName", TEXT, List.of(), false, false, false, null),
                new PropertyDescriptor(TAX_ID, TEXT, List.of(), false, false, false, null), new PropertyDescriptor(
                    SALARY, ClassName.get("java.math", "BigDecimal"), List.of(), false, false, false, null));
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, SOURCE_TYPE, ENTITY_TYPE)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "/payrolls")
            .persistence(TABLE, SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(plan)
            .dtoContext(context(restricted))
            .build();
    }

    /**
     * Returns the adapters of a blocking entity driven by broker messages.
     *
     * @return the messaging plan.
     */
    static AdapterPlan messaging() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.MESSAGING), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
    }

    /**
     * Returns the adapters of a reactive entity driven by broker messages.
     *
     * @return the reactive messaging plan.
     */
    static AdapterPlan reactiveMessaging() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null);
    }

    /**
     * Returns the adapters of an entity driven from the command line.
     *
     * @return the command-line plan.
     */
    static AdapterPlan commandLine() {

        return new AdapterPlan(EnumSet.of(InputAdapterKind.CLI), EnumSet.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null,
            new CliDirective(TABLE, EnumSet.noneOf(CrudOperation.class)));
    }

    private static DtoContext context(final boolean restricted) {

        final Map<String, RestrictedFieldConfig> fields = new LinkedHashMap<>();

        if (restricted) {

            fields.put(TAX_ID, new RestrictedFieldConfig(List.of("ADMIN"), true, false, MaskStrategy.LAST_FOUR));
            fields.put(SALARY, new RestrictedFieldConfig(List.of(PAYROLL_ROLE), false, true, MaskStrategy.EXCLUDE));
        }
        final SecurityConfig bare = SecurityConfig.bare();
        final SecurityConfig security
            = new SecurityConfig(true, bare.roleMatrix(), bare.preAuth(), true, bare.csrfMode(), bare.cors(), fields);
        final DtoContext defaults = DtoContext.DEFAULT;
        return new DtoContext(defaults.dtoConfig(), defaults.naming(), security, defaults.observedConfig(),
            defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig());
    }
}
