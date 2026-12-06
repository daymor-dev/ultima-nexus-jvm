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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenancyTestClassNames;

/**
 * Selects the two-tenant isolation suites a {@code @TenantScoped} entity's
 * functional test mixes in.
 *
 * <p>
 * The suite runs as its own tenant; each isolation suite repeats one request
 * as another tenant and expects it to miss: the list
 * ({@code FTTenantIsolationTest}, which needs a {@code save} to create and a
 * {@code findAll} to observe), and the by-id read, update and delete, which each
 * need a {@code findById} to prove the resource survived for its own tenant.
 * They apply to both strategies. Under schema-per-tenant routing the second tenant is another schema, which the
 * generated suite has the application's {@code TenantSchemaProvisioner} create before it names the tenant.
 * </p>
 *
 * {@snippet :
 *
 * interfaces.addAll(TenantIsolationSuites.interfaces(metadata, flags));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class TenantIsolationSuites {

    private TenantIsolationSuites() {

        // Not instantiable
    }

    /**
     * Returns the isolation suites that apply to the entity's surface, in a
     * stable order.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          the suites, empty when the entity is not tenant-scoped
     */
    static List<ClassName> interfaces(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        final List<ClassName> suites = new ArrayList<>();

        if (!metadata.tenantScoped()) {

            return suites;
        }
        final boolean findById = flags.reads().hasFindById();
        addIf(suites, flags.writes().hasSave() && flags.reads().hasFindAll(),
            TenancyTestClassNames.TENANT_LIST_ISOLATION);
        addIf(suites, findById, TenancyTestClassNames.TENANT_READ_ISOLATION);
        addIf(suites, findById && flags.writes().hasUpdateById(), TenancyTestClassNames.TENANT_UPDATE_ISOLATION);
        addIf(suites, findById && flags.writes().hasDeleteById(), TenancyTestClassNames.TENANT_DELETE_ISOLATION);
        return List.copyOf(suites);
    }

    private static void addIf(final List<ClassName> sink, final boolean condition, final ClassName suite) {

        if (condition) {

            sink.add(suite);
        }
    }
}
