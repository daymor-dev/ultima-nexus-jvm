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

import java.util.Optional;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;

import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccess;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;

/**
 * The framework's default rule for who may export or erase a data subject: the subject themself, or a caller holding
 * a role the subject entity admits, and nobody else.
 *
 * <p>
 * The subject is recognised by their principal identifier equalling the identifier in the request, which is the
 * natural reading of "this is my own data" when the data-subject entity is the account. The roles come from
 * {@code @PersonalData(accessRoles = ...)}; an empty set admits only the subject. An application where no security
 * context exists at all gets {@link SubjectAccess#UNAUTHENTICATED} for every request: refusing is the default, so
 * leaving security unconfigured can never expose the privacy routes.
 * </p>
 *
 * {@snippet :
 *
 * SubjectAccessPolicy policy = new SelfOrRoleSubjectAccessPolicy(securityContext);
 *
 * SubjectAccess access = policy.decide(SubjectRef.of("Customer", "cust-1"), Set.of("ADMIN"));
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectAccessPolicy
 * @since  0.9.0
 */
public class SelfOrRoleSubjectAccessPolicy implements SubjectAccessPolicy {

    /** Supplies the acting principal; absent when the application has no security context. */
    private final ObjectProvider<SecurityContextAccessor> securityContext;

    /**
     * Creates the policy over the application's security context.
     *
     * @param securityContext the security-context provider; resolved per decision so a reactive context is read in the
     *                        request that asks.
     */
    public SelfOrRoleSubjectAccessPolicy(final ObjectProvider<SecurityContextAccessor> securityContext) {

        this.securityContext = securityContext;
    }

    @Override
    public SubjectAccess decide(final SubjectRef subject, final Set<String> accessRoles) {

        final Optional<Principal> principal
            = Optional.ofNullable(securityContext.getIfAvailable()).flatMap(SecurityContextAccessor::currentPrincipal);

        if (principal.isEmpty()) {

            return SubjectAccess.UNAUTHENTICATED;
        }

        if (isSubject(principal.get(), subject) || holdsAdmittedRole(principal.get(), accessRoles)) {

            return SubjectAccess.ALLOWED;
        }
        return SubjectAccess.FORBIDDEN;
    }

    private static boolean isSubject(final Principal principal, final SubjectRef subject) {

        return principal.id().equals(subject.subjectId());
    }

    private static boolean holdsAdmittedRole(final Principal principal, final Set<String> accessRoles) {

        return accessRoles.stream().anyMatch(principal::hasRole);
    }
}
