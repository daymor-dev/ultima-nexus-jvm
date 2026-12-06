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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test proving the cache-SPI adapter mirrors the underlying tenant
 * context.
 *
 * @author Malcolm Rozé
 */
class TenantContextAccessorAdapterTest {

    /** Sample tenant identifier. */
    private static final String TENANT = "acme";

    /** The tenant holder the adapter mirrors. */
    private final ThreadLocalTenantContext tenantContext = new ThreadLocalTenantContext();

    /** Adapter under test. */
    private final TenantContextAccessorAdapter adapter = new TenantContextAccessorAdapter(tenantContext);

    @Test
    void shouldExposeBoundTenant() {

        tenantContext.set(TENANT);

        assertThat(adapter.currentTenant()).contains(TENANT);
    }

    @Test
    void shouldExposeEmptyWhenNoTenantBound() {

        assertThat(adapter.currentTenant()).isEmpty();
    }
}
