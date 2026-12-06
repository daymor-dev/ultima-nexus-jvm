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

package dev.daymor.ultimanexus.jvm.application.contract.tenancy;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link DirectoryTenantRuns}: each listed tenant is bound for its run and the earlier binding is put
 * back.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class DirectoryTenantRunsTest {

    /** The first tenant. */
    private static final String ACME = "acme";

    /** The second tenant. */
    private static final String GLOBEX = "globex";

    /** The tenant bound before a run. */
    private static final String EARLIER = "earlier";

    /** The tenant holder under test. */
    private final Holder holder = new Holder();

    /** The runs under test. */
    private final DirectoryTenantRuns runs = new DirectoryTenantRuns(() -> List.of(ACME, GLOBEX), holder);

    @Test
    void shouldListTheTenantsOfTheDirectory() {

        assertThat(runs.tenants()).containsExactly(ACME, GLOBEX);
    }

    @Test
    void shouldBindTheTenantOnlyWhileTheWorkRuns() {

        final AtomicReference<String> during = new AtomicReference<>();

        runs.within(ACME, () -> during.set(holder.getCurrentTenantId()));

        assertThat(during).hasValue(ACME);
        assertThat(holder.getCurrentTenant()).isEmpty();
    }

    @Test
    void shouldPutTheEarlierTenantBackWhenTheWorkFails() {

        holder.set(EARLIER);

        assertThatThrownBy(() -> runs.within(ACME, () -> {

            throw new IllegalStateException("boom");
        })).isInstanceOf(IllegalStateException.class);

        assertThat(holder.getCurrentTenantId()).isEqualTo(EARLIER);
    }

    /** A tenant holder that is not thread-bound. */
    private static final class Holder implements TenantContext {

        /** The bound tenant. */
        private final AtomicReference<Object> tenant = new AtomicReference<>();

        @Override
        public void set(final Object value) {

            tenant.set(value);
        }

        @Override
        public Optional<Object> getCurrentTenant() {

            return Optional.ofNullable(tenant.get());
        }

        @Override
        public void clear() {

            tenant.set(null);
        }
    }
}
