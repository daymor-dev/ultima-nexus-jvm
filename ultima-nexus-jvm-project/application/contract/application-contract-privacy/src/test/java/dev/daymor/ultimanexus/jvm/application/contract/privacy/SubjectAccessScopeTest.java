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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SubjectAccessScope}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SubjectAccessScopeTest {

    /** The subject entity type under test. */
    private static final String CUSTOMER = "Customer";

    /** The role the customer scope admits. */
    private static final String ADMIN = "ADMIN";

    /** The second role admitted on the same type. */
    private static final String AUDITOR = "AUDITOR";

    /** Another subject entity type, whose roles must not leak. */
    private static final String EMPLOYEE = "Employee";

    @Test
    void shouldAdmitOnlyTheSubjectWhenNoRoleIsDeclared() {

        assertThat(scope(CUSTOMER).getAccessRoles()).isEmpty();
    }

    @Test
    void shouldUniteTheRolesOfEveryScopeOfTheType() {

        final Set<String> roles = SubjectAccessScope
            .rolesFor(Stream.of(scope(CUSTOMER, ADMIN), scope(CUSTOMER, AUDITOR), scope(EMPLOYEE, "HR")), CUSTOMER);

        assertThat(roles).containsExactlyInAnyOrder(ADMIN, AUDITOR);
    }

    @Test
    void shouldAdmitNoRoleWhenNoScopeNamesTheType() {

        assertThat(SubjectAccessScope.rolesFor(Stream.of(scope(EMPLOYEE, "HR")), CUSTOMER)).isEmpty();
    }

    private static SubjectAccessScope scope(final String type, final String... roles) {

        return new SubjectAccessScope() {

            @Override
            public String getSubjectType() {

                return type;
            }

            @Override
            public Set<String> getAccessRoles() {

                return Set.of(roles);
            }
        };
    }
}
