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

import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantResolutionSource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit test proving the header tenant resolver reads its configured
 * header and treats a blank value as absent.
 *
 * @author Malcolm Rozé
 */
class TenantResolversTest {

    /** Tenant header name. */
    private static final String HEADER = "X-Tenant-Id";

    /** Sample tenant identifier. */
    private static final String TENANT = "acme";

    @Test
    void shouldResolveTenantFromHeader() {

        final HeaderTenantIdentifierResolver resolver = new HeaderTenantIdentifierResolver(HEADER);

        assertThat(resolver.resolve(source(TENANT))).contains(TENANT);
    }

    @Test
    void shouldTreatBlankHeaderAsAbsent() {

        final HeaderTenantIdentifierResolver resolver = new HeaderTenantIdentifierResolver(HEADER);

        assertThat(resolver.resolve(source("  "))).isEmpty();
    }

    private static TenantResolutionSource source(final @Nullable String header) {

        return name -> Optional.ofNullable(header).filter(ignored -> HEADER.equals(name)).orElse(null);
    }
}
