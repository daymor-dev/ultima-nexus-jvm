/*
 * Copyright (C) 2026 daymor.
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
import java.util.UUID;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.TypeName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.bulk.BulkConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantScope;
import dev.daymor.ultimanexus.jvm.processor.common.tenancy.TenantStrategyKind;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests of the tenant a reactive message-driven suite publishes its commands under: a tenant-scoped entity's
 * consumer writes under the tenant the message carries, so the generated suite names its tenant on every message.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class EntityReactiveMessagingTenantHookTest {

    /** The package the probe entity lives in. */
    private static final String PACKAGE = "com.example";

    /** The probe entity's simple name. */
    private static final String DEPOT = "Depot";

    /** The tenant accessor the suite overrides. */
    private static final String MESSAGE_TENANT = "public String getMessageTenant()";

    @Test
    void shouldPublishEveryCommandUnderTheSuiteTenantWhenReactiveEntityIsTenantScoped() {

        final String emitted = String.valueOf(emit(TenantScope.of(true, TenantStrategyKind.ROW_LEVEL)));

        assertThat(emitted).as("message tenant hook").contains(MESSAGE_TENANT);
        assertThat(emitted).as("the suite's tenant").contains("return testTenant()");
    }

    @Test
    void shouldPublishNoTenantWhenReactiveEntityIsNotTenantScoped() {

        final String emitted = String.valueOf(emit(TenantScope.NONE));

        assertThat(emitted).as("no tenant hook").doesNotContain(MESSAGE_TENANT);
    }

    private static JavaFile emit(final TenantScope tenantScope) {

        return EntityReactiveMessagingFunctionalTestEmitter.emit(entity(tenantScope), BulkConfig.disabled(),
            "processor", GenerateTestsConfig.TestProfileConfig.defaults());
    }

    private static EntityMetadata entity(final TenantScope tenantScope) {

        final TypeName uuid = ClassName.get(UUID.class);
        return EntityMetadata.builder()
            .naming(PACKAGE, DEPOT, ClassName.get(PACKAGE, DEPOT), ClassName.get(PACKAGE, DEPOT + "Entity"))
            .idTypeInfo(uuid, uuid)
            .propertyCatalog(List.of(), List.of())
            .api(CrudOperationSet.all(), "/depots")
            .persistence("depot", SourceKind.RECORD,
                new PersistenceFlags(false, false, false, tenantScope, OwnershipConfig.none()), InheritanceInfo.NONE,
                PersistenceConfig.EMPTY)
            .adapterPlan(
                new AdapterPlan(EnumSet.of(InputAdapterKind.REACTIVE_MESSAGING), EnumSet.of(OutputAdapterKind.R2DBC)))
            .build();
    }
}
