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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag;

import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.tenancy.TenantContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link TenantFlagContextFactory}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class TenantFlagContextFactoryTest {

    /** The tenant under test. */
    private static final String ACME = "acme";

    /** The subject identity under test. */
    private static final String USER = "user-42";

    @Test
    void shouldBuildTenantScopedSubjectWhenTenantIsBound() {

        final TenantContext tenantContext = mock(TenantContext.class);
        given(tenantContext.getCurrentTenant()).willReturn(Optional.of(ACME));

        final FlagContext context = new TenantFlagContextFactory(tenantContext).current();

        assertThat(context.tenant()).isEqualTo(ACME);
        assertThat(context.effectiveTargetingKey()).contains(ACME);
    }

    @Test
    void shouldBuildEmptySubjectWhenNoTenantIsBound() {

        final TenantContext tenantContext = mock(TenantContext.class);
        given(tenantContext.getCurrentTenant()).willReturn(Optional.empty());

        final FlagContext context = new TenantFlagContextFactory(tenantContext).current();

        assertThat(context.tenant()).isNull();
        assertThat(context.effectiveTargetingKey()).isEmpty();
    }

    @Test
    void shouldBuildEmptySubjectWhenTenancyIsNotInstalled() {

        final FlagContext context = new TenantFlagContextFactory(null).current();

        assertThat(context).isEqualTo(FlagContext.EMPTY);
    }

    @Test
    void shouldKeepTenantAsScopeWhenSubjectIdentityIsExplicit() {

        final TenantContext tenantContext = mock(TenantContext.class);
        given(tenantContext.getCurrentTenant()).willReturn(Optional.of(ACME));

        final FlagContext context = new TenantFlagContextFactory(tenantContext).forKey(USER);

        assertThat(context.tenant()).isEqualTo(ACME);
        assertThat(context.effectiveTargetingKey()).contains(USER);
    }

    @Test
    void shouldBuildTenantLessSubjectForExplicitIdentityWhenTenancyIsAbsent() {

        final FlagContext context = new TenantFlagContextFactory(null).forKey(USER);

        assertThat(context.tenant()).isNull();
        assertThat(context.effectiveTargetingKey()).contains(USER);
    }
}
