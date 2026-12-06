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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SecurityRolesResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TenantResolverOption;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that the conditional-read and secured suites an entity is given follow the facts
 * the generator holds: no validator suite for a validator the controller never stamps, no
 * role-gated read suite for an entity without read roles.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ConditionalAndSecuredSuiteGatesTest {

    /** The write role. */
    private static final String ADMIN = "ADMIN";

    @Test
    @DisplayName("Should select no Last-Modified suite for an entity that is not auditable")
    void shouldSelectNoLastModifiedSuiteWhenNotAuditable() {

        final ControllerSurfaceFlags versionedOnly = flags(true, false, false, false);

        assertThat(ConditionalRequestAccessMethods.lastModifiedApplies(versionedOnly)).isFalse();
        assertThat(ConditionalRequestAccessMethods.etagApplies(versionedOnly)).isTrue();
    }

    @Test
    @DisplayName("Should select no ETag suite for an entity that is not versioned")
    void shouldSelectNoEtagSuiteWhenNotVersioned() {

        final ControllerSurfaceFlags auditableOnly = flags(false, true, false, false);

        assertThat(ConditionalRequestAccessMethods.etagApplies(auditableOnly)).isFalse();
        assertThat(ConditionalRequestAccessMethods.etagMutationApplies(auditableOnly)).isFalse();
        assertThat(ConditionalRequestAccessMethods.lastModifiedApplies(auditableOnly)).isTrue();
    }

    @Test
    @DisplayName("Should select no ETag-after-mutation suite for a cached entity")
    void shouldSelectNoMutationSuiteWhenCached() {

        assertThat(ConditionalRequestAccessMethods.etagMutationApplies(flags(true, false, true, false))).isFalse();
        assertThat(ConditionalRequestAccessMethods.etagMutationApplies(flags(true, false, false, false))).isTrue();
    }

    @Test
    @DisplayName("Should select no validator suite when the entity has no by-id read")
    void shouldSelectNoValidatorSuiteWithoutByIdRead() {

        final ControllerSurfaceFlags noRead = flags(false, true, true, false, false);

        assertThat(ConditionalRequestAccessMethods.etagApplies(noRead)).isFalse();
        assertThat(ConditionalRequestAccessMethods.lastModifiedApplies(noRead)).isFalse();
    }

    @Test
    @DisplayName("Should select the role-gated read suite only for a secured entity with read roles")
    void shouldSelectReadRoleSuiteOnlyWithReadRoles() {

        final ControllerSurfaceFlags secured = flags(false, false, false, true);
        final SecurityRolesResolver.SecurityRoles withRead = new SecurityRolesResolver.SecurityRoles(List.of("USER"),
            List.of(ADMIN), List.of(), true, TenantResolverOption.HEADER);
        final SecurityRolesResolver.SecurityRoles writeOnly = new SecurityRolesResolver.SecurityRoles(List.of(),
            List.of(ADMIN), List.of(), true, TenantResolverOption.HEADER);

        assertThat(SecuredAccessMethods.readRoleApplies(secured, withRead)).isTrue();
        assertThat(SecuredAccessMethods.readRoleApplies(secured, writeOnly)).isFalse();
        assertThat(SecuredAccessMethods.readRoleApplies(flags(false, false, false, false), withRead)).isFalse();
    }

    private static ControllerSurfaceFlags flags(
        final boolean versioned, final boolean auditable, final boolean cached, final boolean secured) {

        return flags(true, versioned, auditable, cached, secured);
    }

    private static ControllerSurfaceFlags flags(
        final boolean hasFindById, final boolean versioned, final boolean auditable, final boolean cached,
        final boolean secured) {

        return new ControllerSurfaceFlags(new ControllerSurfaceFlags.Reads(hasFindById, false, false, false),
            ControllerSurfaceFlags.Queries.NONE, ControllerSurfaceFlags.Writes.NONE, ControllerSurfaceFlags.Bulk.NONE,
            new ControllerSurfaceFlags.Contract(secured, versioned, auditable, false, false),
            new ControllerSurfaceFlags.Behaviour(cached, false, false, false, false),
            ControllerSurfaceFlags.Classpath.NONE);
    }
}
