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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.exception.TenantRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit test proving the {@link TenantContext#getCurrentTenantId()}
 * default renders the bound value via {@code toString} and returns
 * {@code null} when no tenant is bound, and that
 * {@link TenantContext#requireTenantId()} fails closed without one.
 *
 * @author Malcolm Rozé
 */
class TenantContextTest {

    /** A tenant identifier bound in the tests. */
    private static final String ACME = "acme";

    @Test
    void shouldRenderBoundTenantAsString() {

        final UUID tenant = UUID.fromString("00000000-0000-0000-0000-0000000000aa");
        final TenantContext context = new StackTenantContext();

        context.set(tenant);

        assertThat(context.getCurrentTenantId()).isEqualTo(tenant.toString());
    }

    @Test
    void shouldReturnNullIdWhenNoTenantBound() {

        final TenantContext context = new StackTenantContext();

        assertThat(context.getCurrentTenantId()).isNull();
        assertThat(context.getCurrentTenant()).isEmpty();
    }

    @Test
    void shouldRequireTheBoundTenantAsString() {

        final TenantContext context = new StackTenantContext();

        context.set(ACME);

        assertThat(context.requireTenantId()).isEqualTo(ACME);
    }

    @Test
    void shouldFailClosedWhenTenantIsRequiredAndNoneIsBound() {

        final TenantContext context = new StackTenantContext();

        assertThatThrownBy(context::requireTenantId).isInstanceOf(TenantRequiredException.class)
            .hasMessageContaining("tenant");
    }

    @Test
    void shouldFailClosedWhenTheBoundTenantIsBlank() {

        final TenantContext context = new StackTenantContext();

        context.set("  ");

        assertThatThrownBy(context::requireTenantId).isInstanceOf(TenantRequiredException.class);
    }

    @Test
    void shouldClearBoundTenant() {

        final TenantContext context = new StackTenantContext();

        context.set(ACME);
        context.clear();

        assertThat(context.getCurrentTenant()).isEmpty();
    }

    private static final class StackTenantContext implements TenantContext {

        /** Stacked tenant bindings for the current thread. */
        private final Deque<Object> stack = new ArrayDeque<>();

        @Override
        public void set(final Object tenant) {

            stack.push(tenant);
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(stack.peek());
        }

        @Override
        public void clear() {

            stack.clear();
        }
    }
}
