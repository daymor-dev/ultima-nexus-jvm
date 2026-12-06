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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccess;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link SelfOrRoleSubjectAccessPolicy}.
 *
 * <p>
 * Each test fixes one cell of the rule's table, and the refusals are asserted as hard as the admissions: a policy
 * that admitted too much is the failure this class exists to prevent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SelfOrRoleSubjectAccessPolicyTest {

    /** The identifier of the subject the requests name. */
    private static final String SUBJECT_ID = "cust-1";

    /** The subject the requests name. */
    private static final SubjectRef SUBJECT = SubjectRef.of("Customer", SUBJECT_ID);

    /** The identifier of another signed-in caller. */
    private static final String OTHER_ID = "cust-2";

    /** The role an ordinary signed-in user holds. */
    private static final String USER_ROLE = "USER";

    /** The role the subject entity admits. */
    private static final String ADMIN = "ADMIN";

    /** The roles admitted besides the subject. */
    private static final Set<String> ADMIN_ONLY = Set.of(ADMIN);

    @Test
    void shouldAllowTheSubjectThemselfWhenNoRoleIsAdmitted() {

        final SelfOrRoleSubjectAccessPolicy policy = policyFor(principal(SUBJECT_ID, Set.of()));

        assertThat(policy.decide(SUBJECT, Set.of())).isEqualTo(SubjectAccess.ALLOWED);
    }

    @Test
    void shouldForbidAnotherSignedInCallerWhoHoldsNoAdmittedRole() {

        final SelfOrRoleSubjectAccessPolicy policy = policyFor(principal(OTHER_ID, Set.of(USER_ROLE)));

        assertThat(policy.decide(SUBJECT, ADMIN_ONLY)).isEqualTo(SubjectAccess.FORBIDDEN);
    }

    @Test
    void shouldForbidAnotherSignedInCallerWhenNoRoleIsAdmittedAtAll() {

        final SelfOrRoleSubjectAccessPolicy policy = policyFor(principal(OTHER_ID, Set.of(ADMIN)));

        assertThat(policy.decide(SUBJECT, Set.of())).isEqualTo(SubjectAccess.FORBIDDEN);
    }

    @Test
    void shouldAllowAnotherCallerHoldingAnAdmittedRole() {

        final SelfOrRoleSubjectAccessPolicy policy = policyFor(principal("admin-1", Set.of(USER_ROLE, ADMIN)));

        assertThat(policy.decide(SUBJECT, ADMIN_ONLY)).isEqualTo(SubjectAccess.ALLOWED);
    }

    @Test
    void shouldAnswerUnauthenticatedWhenNobodyIsSignedIn() {

        final SelfOrRoleSubjectAccessPolicy policy = policyFor(null);

        assertThat(policy.decide(SUBJECT, ADMIN_ONLY)).isEqualTo(SubjectAccess.UNAUTHENTICATED);
    }

    @Test
    void shouldAnswerUnauthenticatedWhenTheApplicationHasNoSecurityContextAtAll() {

        final SelfOrRoleSubjectAccessPolicy policy = new SelfOrRoleSubjectAccessPolicy(provider(null));

        assertThat(policy.decide(SUBJECT, ADMIN_ONLY)).isEqualTo(SubjectAccess.UNAUTHENTICATED);
    }

    @Test
    void shouldNotTreatSimilarIdentifierAsTheSubject() {

        final SelfOrRoleSubjectAccessPolicy policy = policyFor(principal("CUST-1", Set.of()));

        assertThat(policy.decide(SUBJECT, Set.of())).isEqualTo(SubjectAccess.FORBIDDEN);
    }

    private static SelfOrRoleSubjectAccessPolicy policyFor(final @Nullable Principal principal) {

        final SecurityContextAccessor accessor = mock(SecurityContextAccessor.class);
        given(accessor.currentPrincipal()).willReturn(Optional.ofNullable(principal));
        return new SelfOrRoleSubjectAccessPolicy(provider(accessor));
    }

    private static Principal principal(final String id, final Set<String> roles) {

        return new Principal(id, id, roles, Map.of());
    }

    @SuppressWarnings("unchecked")
    private static ObjectProvider<SecurityContextAccessor> provider(final @Nullable SecurityContextAccessor accessor) {

        final ObjectProvider<SecurityContextAccessor> objectProvider = mock(ObjectProvider.class);
        given(objectProvider.getIfAvailable()).willReturn(accessor);
        return objectProvider;
    }
}
