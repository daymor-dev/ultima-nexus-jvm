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

import java.util.Set;
import java.util.function.Function;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * Asks the {@link SubjectAccessPolicy} before the wrapped port reads or erases anything.
 *
 * <p>
 * The generated controller is only one caller of the subject-data port. A frontend privacy page, a GraphQL resolver,
 * a gRPC service, a message listener or a job all call the same port in-process, so the check lives here, where they
 * all pass, and no transport can be the one that forgot it. The refusal is the exception the web layer already
 * renders as 401 or 403, so every transport answers a stranger the same way.
 * </p>
 *
 * <p>
 * A trusted system caller with no signed-in user (a retention job, a migration) injects the undisclosed port by its
 * {@link PrivacyPortBeans#RAW_SUBJECT_DATA_PORT} name; that choice is explicit and visible in the code that makes it.
 * </p>
 *
 * {@snippet :
 *
 * final SubjectDataPort port = new AuthorizingSubjectDataPort(raw, policy, type -> Set.of("ADMIN"));
 * port.export(SubjectRef.of("Customer", "42")); // throws unless the caller is customer 42 or an admin
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectAccessPolicy
 * @since  0.9.0
 */
public class AuthorizingSubjectDataPort implements SubjectDataPort {

    /** The port that does the work once access is granted. */
    private final SubjectDataPort delegate;

    /** The rule deciding who may act on a subject. */
    private final SubjectAccessPolicy policy;

    /** Resolves a subject entity type to the roles it admits besides the subject. */
    private final Function<String, Set<String>> rolesByType;

    /**
     * Creates an authorizing port over the wrapped one.
     *
     * @param delegate    the port that does the work once access is granted.
     * @param policy      the rule deciding who may act on a subject.
     * @param rolesByType resolves a subject entity type to the roles it admits, evaluated per request.
     */
    @SuppressFBWarnings(
        value = "EI_EXPOSE_REP2",
        justification = "The delegate port and policy are shared singleton collaborators supplied by the container; "
            + "wrapping one is the whole purpose of this decorator.")
    public AuthorizingSubjectDataPort(
        final SubjectDataPort delegate, final SubjectAccessPolicy policy,
        final Function<String, Set<String>> rolesByType) {

        this.delegate = delegate;
        this.policy = policy;
        this.rolesByType = rolesByType;
    }

    @Override
    public SubjectExport export(final SubjectRef subject) {

        authorize(subject);
        return delegate.export(subject);
    }

    @Override
    public ErasureReport erase(final SubjectRef subject, final ErasureStrategy strategy) {

        authorize(subject);
        return delegate.erase(subject, strategy);
    }

    private void authorize(final SubjectRef subject) {

        policy.decide(subject, rolesByType.apply(subject.subjectType())).requireAllowed();
    }
}
