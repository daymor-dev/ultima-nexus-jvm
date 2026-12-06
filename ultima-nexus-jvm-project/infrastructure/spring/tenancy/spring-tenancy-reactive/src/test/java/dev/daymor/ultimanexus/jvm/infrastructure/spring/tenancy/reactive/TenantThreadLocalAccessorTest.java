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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.tenancy.reactive;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link TenantThreadLocalAccessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantThreadLocalAccessorTest {

    /** The tenant under test. */
    private static final String ACME = "acme";

    @Test
    void shouldExposeTheContextKeyAsItsKey() {

        final TenantThreadLocalAccessor accessor = new TenantThreadLocalAccessor(new RecordingTenantContext());

        assertThat(accessor.key()).isEqualTo(TenantThreadLocalAccessor.CONTEXT_KEY);
    }

    @Test
    void shouldReadTheBoundTenant() {

        final RecordingTenantContext context = new RecordingTenantContext();
        context.set(ACME);

        assertThat(new TenantThreadLocalAccessor(context).getValue()).isEqualTo(ACME);
    }

    @Test
    void shouldReadNullWhenNoTenantIsBound() {

        assertThat(new TenantThreadLocalAccessor(new RecordingTenantContext()).getValue()).isNull();
    }

    @Test
    void shouldBindTheTenantWhenRestoringIntoAnOperator() {

        final RecordingTenantContext context = new RecordingTenantContext();

        new TenantThreadLocalAccessor(context).setValue(ACME);

        assertThat(context.getCurrentTenant()).contains(ACME);
    }

    @Test
    void shouldClearTheTenantWhenLeavingAnOperator() {

        final RecordingTenantContext context = new RecordingTenantContext();
        context.set(ACME);

        new TenantThreadLocalAccessor(context).setValue();

        assertThat(context.getCurrentTenant()).isEmpty();
    }

    /**
     * A minimal in-memory tenant seam.
     *
     * <p>
     * Hand-written rather than mocked because the accessor calls
     * {@code set}, {@code getCurrentTenant} and {@code clear} as one
     * stateful protocol, and a stub that does not actually hold the value
     * would let a broken bind/clear sequence pass.
     * </p>
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class RecordingTenantContext implements TenantContext {

        /** The currently bound tenant. */
        private Optional<Object> tenant = Optional.empty();

        @Override
        public void set(final Object value) {

            tenant = Optional.of(value);
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return tenant;
        }

        @Override
        public void clear() {

            tenant = Optional.empty();
        }
    }
}
