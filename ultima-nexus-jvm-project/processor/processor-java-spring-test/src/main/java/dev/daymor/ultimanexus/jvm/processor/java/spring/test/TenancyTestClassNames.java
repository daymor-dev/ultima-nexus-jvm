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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import com.squareup.javapoet.ClassName;

/**
 * The framework's tenancy test types a generated suite references: the
 * isolation suites a tenant-scoped entity's functional test mixes in, and the
 * guard checking the application resolves the tenant as the suites were
 * generated for.
 *
 * {@snippet :
 *
 * suites.add(TenancyTestClassNames.TENANT_READ_ISOLATION);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// A holder of generated-code type names is a data class by design, as SpringTestClassNames is.
@SuppressWarnings("PMD.DataClass")
public final class TenancyTestClassNames {

    /** Framework {@code FTTenantIsolationTest}. */
    public static final ClassName TENANT_LIST_ISOLATION
        = ClassName.get(SpringTestClassNames.FT_TENANCY_PKG, "FTTenantIsolationTest");

    /** Framework {@code FTTenantReadIsolationTest}. */
    public static final ClassName TENANT_READ_ISOLATION
        = ClassName.get(SpringTestClassNames.FT_TENANCY_PKG, "FTTenantReadIsolationTest");

    /** Framework {@code FTTenantUpdateIsolationTest}. */
    public static final ClassName TENANT_UPDATE_ISOLATION
        = ClassName.get(SpringTestClassNames.FT_TENANCY_PKG, "FTTenantUpdateIsolationTest");

    /** Framework {@code FTTenantDeleteIsolationTest}. */
    public static final ClassName TENANT_DELETE_ISOLATION
        = ClassName.get(SpringTestClassNames.FT_TENANCY_PKG, "FTTenantDeleteIsolationTest");

    /** Framework {@code TenantResolverGuard}. */
    public static final ClassName TENANT_RESOLVER_GUARD
        = ClassName.get(SpringTestClassNames.FT_TENANCY_PKG, "TenantResolverGuard");

    private TenancyTestClassNames() {

        // Not instantiable
    }
}
