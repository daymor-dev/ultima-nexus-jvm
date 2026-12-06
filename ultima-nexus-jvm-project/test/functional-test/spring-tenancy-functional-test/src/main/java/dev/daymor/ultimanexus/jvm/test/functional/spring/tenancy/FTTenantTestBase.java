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

package dev.daymor.ultimanexus.jvm.test.functional.spring.tenancy;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestClient;

/**
 * Shared template of the tenant-isolation suites: which header carries the
 * tenant, which tenant plays the outsider, and how a request is sent as a given
 * tenant.
 *
 * <p>
 * A suite for a {@code @TenantScoped} entity binds its own tenant on every
 * request it sends through {@link #requestClient()}, and seeds its rows under
 * that same tenant. The isolation suites then repeat a request as
 * {@link #otherTenant()}, which must never reach those rows. The other tenant's
 * request keeps everything else the suite's own request carries (its
 * credentials, for one) and replaces only the tenant header, so a refusal can
 * only come from the tenant.
 * </p>
 *
 * <p>
 * An application reading the tenant from the caller's token
 * ({@code ultima-nexus.tenancy.resolver = CLAIM}) never lets a header stand in
 * for it; a suite generated for it overrides {@link #requestClientAsTenant} to
 * send a token signed for the other tenant instead.
 * </p>
 *
 * {@snippet :
 *
 * final HttpTestClient outsider = requestClientAsTenant(otherTenant());
 *
 * outsider.get().uri(getBasePath() + "/" + idPath).exchange().expectStatus().isNotFound();
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTenantIsolationTest
 * @see    FTTenantReadIsolationTest
 * @since  0.9.0
 */
public interface FTTenantTestBase extends FTTestBase {

    /** The header the runtime resolves the active tenant from unless the application names another. */
    String TENANT_HEADER = "X-Tenant-Id";

    /** A tenant that must never see another tenant's resource. */
    String OTHER_TENANT = "globex";

    /**
     * Returns the header the application resolves the tenant from. Defaults to
     * {@link #TENANT_HEADER}; a generated suite returns the configured
     * {@code ultima-nexus.tenancy.header-name}.
     *
     * @return the tenant header name
     */
    default String tenantHeaderName() {

        return TENANT_HEADER;
    }

    /**
     * Returns a tenant that must never see the suite's own resources. Defaults to
     * {@link #OTHER_TENANT}. Override when the application's tenant identifiers
     * differ, or when the suite's own tenant is {@link #OTHER_TENANT}.
     *
     * @return the other tenant identifier
     */
    default String otherTenant() {

        return OTHER_TENANT;
    }

    /**
     * Returns the suite's request client acting as {@code tenant}: the same
     * client, with the tenant header replaced. A suite whose application reads
     * the tenant from the token overrides it to carry a token signed for
     * {@code tenant}.
     *
     * @param  tenant the tenant to act as
     * @return        a client sending every request as {@code tenant}
     */
    default HttpTestClient requestClientAsTenant(final String tenant) {

        return requestClient().mutateWithDefaultHeader(tenantHeaderName(), tenant);
    }
}
