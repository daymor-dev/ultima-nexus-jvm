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

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the generated projection-leaf registry and its holder bean: both name the registry types of the
 * contract module every stack depends on, so a Spring Data JDBC or jOOQ application, which carries no JPA projection
 * module, still compiles them.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityProjectionLeafRegistryGeneratorsTest {

    /** Source package of the entity. */
    private static final String PACKAGE_NAME = "com.example";

    /** The entity's simple name. */
    private static final String ENTITY = "Pallet";

    /** The package of the registry types every stack depends on. */
    private static final String CONTRACT_PACKAGE = "dev.daymor.ultimanexus.jvm.application.contract.projection";

    /** The start of an import statement. */
    private static final String IMPORT = "import ";

    /** The package of the JPA-only projection module the registry types no longer live in. */
    private static final String JPA_ONLY_PACKAGE = "infrastructure.spring.data.projection";

    /** The id type of the probe entity. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The processor name stamped on the generated sources. */
    private static final String PROCESSOR = "test.Processor";

    @Test
    void shouldBindTheRegistryToTheContractModuleType() {

        final String code = new EntityProjectionLeafRegistryGenerator(metadata(),
            QueryConfig.countOnly(PACKAGE_NAME, ENTITY), PROCESSOR).generate().toString();

        assertThat(code).contains(IMPORT + CONTRACT_PACKAGE + ".ProjectionLeafRegistry;")
            .doesNotContain(JPA_ONLY_PACKAGE);
    }

    @Test
    void shouldBindTheHolderBeanToTheContractModuleType() {

        final String code = new EntityProjectionLeafRegistryHolderBeanGenerator(metadata(),
            QueryConfig.countOnly(PACKAGE_NAME, ENTITY), PROCESSOR).generate().toString();

        assertThat(code).contains(IMPORT + CONTRACT_PACKAGE + ".ProjectionLeafRegistryHolder;")
            .doesNotContain(JPA_ONLY_PACKAGE);
    }

    private static EntityMetadata metadata() {

        final ClassName type = ClassName.get(PACKAGE_NAME, ENTITY + "Entity");
        final PersistenceFlags flags
            = new PersistenceFlags(false, false, false, TenantScope.NONE, OwnershipConfig.none());
        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY, ClassName.get(PACKAGE_NAME, ENTITY), type, DtoTypology.SAME)
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/pallets")
            .persistence("pallet", SourceKind.RECORD, flags, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(new AdapterPlan(EnumSet.of(InputAdapterKind.REST), EnumSet.of(OutputAdapterKind.JDBC)))
            .build();
    }
}
