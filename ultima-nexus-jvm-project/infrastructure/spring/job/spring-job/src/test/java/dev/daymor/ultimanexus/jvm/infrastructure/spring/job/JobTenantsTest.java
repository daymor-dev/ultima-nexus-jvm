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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.job.JobRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link JobTenants}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class JobTenantsTest {

    /** The tenant a job was enqueued under. */
    private static final String ACME = "acme";

    /** Another tenant. */
    private static final String GLOBEX = "globex";

    /** A producer's request, naming no tenant. */
    private static final JobRequest REQUEST = JobRequest.of("report.render", "report-1", "{}");

    /** The tenant seam the tenants read and bind. */
    private final ThreadTenantContext context = new ThreadTenantContext();

    /** The tenants under test. */
    private final JobTenants tenants = JobTenants.of(context);

    @AfterEach
    void tearDown() {

        context.clear();
    }

    @Test
    void shouldReadTheBoundTenantWhenOneIsBound() {

        context.set(ACME);

        assertThat(tenants.current()).isEqualTo(ACME);
    }

    @Test
    void shouldReadNoTenantWhenTheBoundOneIsBlank() {

        context.set(" ");

        assertThat(tenants.current()).isNull();
    }

    @Test
    void shouldBindTheJobsTenantAndPutBackThePreviousWhenClosed() {

        context.set(GLOBEX);

        try (JobTenants.Scope _ = tenants.bind(ACME)) {

            assertThat(context.getCurrentTenantId()).isEqualTo(ACME);
        }

        assertThat(context.getCurrentTenantId()).isEqualTo(GLOBEX);
    }

    @Test
    void shouldRunJobWithNoTenantWithNoneEvenWhenTheThreadHeldOne() {

        context.set(GLOBEX);

        try (JobTenants.Scope _ = tenants.bind(null)) {

            assertThat(context.getCurrentTenant()).isEmpty();
        }

        assertThat(context.getCurrentTenantId()).isEqualTo(GLOBEX);
    }

    @Test
    void shouldLeaveTheThreadWithoutTenantWhenItHeldNoneBefore() {

        try (JobTenants.Scope _ = tenants.bind(ACME)) {

            assertThat(context.getCurrentTenantId()).isEqualTo(ACME);
        }

        assertThat(context.getCurrentTenant()).isEmpty();
    }

    @Test
    void shouldRefuseJobOfTenantWhenTheTenancyRuntimeIsOff() {

        final JobTenants without = JobTenants.none();

        assertThatThrownBy(() -> without.bind(ACME)).isInstanceOf(IllegalStateException.class)
            .hasMessageContaining("tenancy runtime");
    }

    @Test
    void shouldRunJobWithNoTenantWhenTheTenancyRuntimeIsOff() {

        final JobTenants without = JobTenants.none();

        try (JobTenants.Scope scope = without.bind(null)) {

            assertThat(scope).isSameAs(JobTenants.Scope.NONE);
        }
        assertThat(without.current()).isNull();
    }

    @Test
    void shouldRecordTheRequestUnderTheProducersTenant() {

        context.set(ACME);

        assertThat(tenants.owned(REQUEST).tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldKeepRequestNamingTheProducersOwnTenant() {

        assertThat(JobTenants.owned(REQUEST.underTenant(ACME), ACME).tenant()).isEqualTo(ACME);
    }

    @Test
    void shouldRefuseRequestNamingAnotherTenantThanTheProducers() {

        final JobRequest foreign = REQUEST.underTenant(GLOBEX);

        assertThatThrownBy(() -> JobTenants.owned(foreign, ACME)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldRefuseRequestNamingTenantWhenTheProducerHasNone() {

        final JobRequest foreign = REQUEST.underTenant(GLOBEX);

        assertThatThrownBy(() -> JobTenants.owned(foreign, null)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void shouldStoreNoTenantAsTheEmptyStringNoTenantCanBe() {

        assertThat(JobTenants.stored(null)).isEmpty();
        assertThat(JobTenants.stored(ACME)).isEqualTo(ACME);
        assertThat(JobTenants.normalized("")).isNull();
    }
}
