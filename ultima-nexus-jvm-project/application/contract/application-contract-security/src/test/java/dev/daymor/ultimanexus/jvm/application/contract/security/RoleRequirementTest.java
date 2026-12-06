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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Unit tests for {@link RoleRequirement} and {@link RoleGatedEndpointContribution}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RoleRequirementTest {

    /** A route pattern. */
    private static final String ACCEPT = "/suggestions/*/accept";

    /** A role. */
    private static final String ADMIN = "ADMIN";

    /** A method. */
    private static final String POST = "POST";

    /** A requirement without a method covers every method. */
    @Test
    void shouldCoverEveryMethodWhenNoneIsNamed() {

        assertThat(RoleRequirement.of(ACCEPT, ADMIN).methods()).isEmpty();
    }

    /** A named method is kept. */
    @Test
    void shouldKeepTheNamedMethod() {

        assertThat(RoleRequirement.ofMethod(POST, ACCEPT, ADMIN).methods()).containsExactly(POST);
    }

    /** A gate that names no role would read as protection and protect nothing. */
    @Test
    void shouldRefuseRequirementWithoutRoles() {

        assertThatIllegalArgumentException().isThrownBy(() -> RoleRequirement.of(ACCEPT))
            .withMessageContaining("names no role");
    }

    /** A role written with the prefix would silently never match. */
    @Test
    void shouldRefuseRolePrefixedWithRole() {

        assertThatIllegalArgumentException().isThrownBy(() -> RoleRequirement.of(ACCEPT, "ROLE_ADMIN"))
            .withMessageContaining("prefix");
    }

    /** A blank role is refused. */
    @Test
    void shouldRefuseBlankRole() {

        assertThatIllegalArgumentException().isThrownBy(() -> RoleRequirement.of(ACCEPT, " "));
    }

    /** A relative path would be matched against nothing. */
    @Test
    void shouldRefusePathWithoutLeadingSlash() {

        assertThatIllegalArgumentException().isThrownBy(() -> RoleRequirement.of("suggestions", ADMIN));
    }

    /** A lower-case method is refused rather than matching nothing. */
    @Test
    void shouldRefuseLowerCaseMethod() {

        assertThatIllegalArgumentException().isThrownBy(() -> RoleRequirement.ofMethod("get", ACCEPT, ADMIN));
    }

    /** A lambda contribution resolves against the API prefix. */
    @Test
    void shouldResolveAgainstTheApiPrefixByDefault() {

        final RoleGatedEndpointContribution contribution = () -> List.of(RoleRequirement.of(ACCEPT, ADMIN));

        assertThat(contribution.root()).isEqualTo(PublicEndpointRoot.API_PREFIX);
    }

    /** An application-root contribution resolves against the root. */
    @Test
    void shouldResolveAgainstTheApplicationRootWhenDeclaredAtRoot() {

        final RoleGatedEndpointContribution contribution
            = RoleGatedEndpointContribution.atApplicationRoot(List.of(RoleRequirement.of("/internal/**", ADMIN)));

        assertThat(contribution.root()).isEqualTo(PublicEndpointRoot.APPLICATION_ROOT);
        assertThat(contribution.roleRequirements()).hasSize(1);
    }
}
