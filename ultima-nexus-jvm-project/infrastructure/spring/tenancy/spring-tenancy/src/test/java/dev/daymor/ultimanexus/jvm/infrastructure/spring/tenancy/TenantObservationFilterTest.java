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

import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TenantObservationFilter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantObservationFilterTest {

    /** A bound-tenant fixture. */
    private static final String TENANT = "acme";

    @Test
    void shouldStampBoundTenantAsLowCardinalityDimension() {

        // Arrange
        final TenantObservationFilter filter = new TenantObservationFilter(new FixedTenantContext(TENANT));
        final Observation.Context context = new Observation.Context();

        // Act
        final Observation.Context mapped = filter.map(context);

        // Assert
        assertThat(mapped.getLowCardinalityKeyValues())
            .contains(KeyValue.of(TenantObservationFilter.TENANT_TAG, TENANT));
    }

    @Test
    void shouldStampNoneWhenNoTenantBound() {

        // Arrange
        final TenantObservationFilter filter = new TenantObservationFilter(new FixedTenantContext(null));
        final Observation.Context context = new Observation.Context();

        // Act
        final Observation.Context mapped = filter.map(context);

        // Assert
        assertThat(mapped.getLowCardinalityKeyValues())
            .contains(KeyValue.of(TenantObservationFilter.TENANT_TAG, TenantObservationFilter.NO_TENANT));
    }

    private static final class FixedTenantContext implements TenantContext {

        /** The fixed tenant returned by this context, or {@code null}. */
        private final Object tenant;

        FixedTenantContext(final Object tenant) {

            this.tenant = tenant;
        }

        @Override
        public void set(final Object value) {

            // no-op — fixed context
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(tenant);
        }

        @Override
        public void clear() {

            // no-op — fixed context
        }
    }
}
