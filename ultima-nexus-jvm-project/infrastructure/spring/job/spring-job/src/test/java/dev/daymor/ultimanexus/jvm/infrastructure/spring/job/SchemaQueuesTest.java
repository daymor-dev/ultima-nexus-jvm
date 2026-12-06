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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.job;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import dev.daymor.ultimanexus.jvm.application.contract.tenancy.DirectoryTenantRuns;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantRuns;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link SchemaQueues}: a worker polls the tenants' queues exactly when each tenant keeps one.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SchemaQueuesTest {

    /** The property selecting the tenancy strategy. */
    private static final String STRATEGY = "ultima-nexus.tenancy.strategy";

    /** The strategy keeping one schema per tenant. */
    private static final String SCHEMA = "SCHEMA";

    /** The application's tenants. */
    private final TenantRuns tenants = new DirectoryTenantRuns(() -> List.of("acme"), new ThreadTenantContext());

    @Test
    void shouldPollTheTenantsQueuesUnderTheSchemaStrategy() {

        assertThat(SchemaQueues.of(new MockEnvironment().withProperty(STRATEGY, SCHEMA), tenants)).isSameAs(tenants);
        assertThat(SchemaQueues.of(new MockEnvironment().withProperty(STRATEGY, "schema"), tenants)).isSameAs(tenants);
    }

    @Test
    void shouldPollOneQueueUnderAnyOtherStrategy() {

        assertThat(SchemaQueues.of(new MockEnvironment(), tenants)).isNull();
        assertThat(SchemaQueues.of(new MockEnvironment().withProperty(STRATEGY, "ROW_LEVEL"), tenants)).isNull();
    }

    @Test
    void shouldRefuseTheSchemaStrategyWithoutTenantsInsteadOfLeavingTheirJobsUnrun() {

        final MockEnvironment schema = new MockEnvironment().withProperty(STRATEGY, SCHEMA);

        assertThatThrownBy(() -> SchemaQueues.of(schema, null)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("TenantDirectory");
    }
}
