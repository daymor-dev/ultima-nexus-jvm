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

import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ErasureReport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccess;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectExport;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link AuthorizingSubjectDataPort}.
 *
 * <p>
 * The port is the one place every in-process caller shares, so each test fixes one refusal or admission there, and the
 * refusals are asserted to stop the delegate from being reached at all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AuthorizingSubjectDataPortTest {

    /** The subject the requests name. */
    private static final SubjectRef SUBJECT = SubjectRef.of("Customer", "cust-1");

    /** A fixed instant the stub results carry. */
    private static final Instant NOW = Instant.parse("2026-08-01T12:00:00Z");

    /** The roles the subject entity admits. */
    private static final Set<String> ADMIN_ONLY = Set.of("ADMIN");

    /** The subjects the delegate was reached for. */
    private final List<SubjectRef> reached = new java.util.ArrayList<>();

    /** The roles the policy was asked with. */
    private final AtomicReference<Set<String>> askedRoles = new AtomicReference<>();

    @Test
    void shouldAnswerTheExportWhenTheCallerIsAdmitted() {

        final SubjectExport export = portFor(SubjectAccess.ALLOWED).export(SUBJECT);

        assertThat(export.subject()).isEqualTo(SUBJECT);
        assertThat(reached).containsExactly(SUBJECT);
    }

    @Test
    void shouldAnswerTheErasureWhenTheCallerIsAdmitted() {

        final ErasureReport report = portFor(SubjectAccess.ALLOWED).erase(SUBJECT, ErasureStrategy.ANONYMIZE);

        assertThat(report.subject()).isEqualTo(SUBJECT);
        assertThat(reached).containsExactly(SUBJECT);
    }

    @Test
    void shouldRefuseTheExportWithoutReadingWhenTheCallerIsNotAdmitted() {

        final AuthorizingSubjectDataPort port = portFor(SubjectAccess.FORBIDDEN);

        assertThatThrownBy(() -> port.export(SUBJECT)).isInstanceOf(SubjectAccessDeniedException.class);
        assertThat(reached).isEmpty();
    }

    @Test
    void shouldRefuseTheErasureWithoutErasingWhenTheCallerIsNotAdmitted() {

        final AuthorizingSubjectDataPort port = portFor(SubjectAccess.FORBIDDEN);

        assertThatThrownBy(() -> port.erase(SUBJECT, ErasureStrategy.ANONYMIZE))
            .isInstanceOf(SubjectAccessDeniedException.class);
        assertThat(reached).isEmpty();
    }

    @Test
    void shouldAskForSignInWhenNobodyIsSignedIn() {

        final AuthorizingSubjectDataPort port = portFor(SubjectAccess.UNAUTHENTICATED);

        assertThatThrownBy(() -> port.export(SUBJECT)).isInstanceOf(SubjectAuthenticationRequiredException.class);
        assertThatThrownBy(() -> port.erase(SUBJECT, ErasureStrategy.ANONYMIZE))
            .isInstanceOf(SubjectAuthenticationRequiredException.class);
        assertThat(reached).isEmpty();
    }

    @Test
    void shouldJudgeTheCallerAgainstTheRolesTheSubjectTypeDeclares() {

        portFor(SubjectAccess.ALLOWED).export(SUBJECT);

        assertThat(askedRoles.get()).isEqualTo(ADMIN_ONLY);
    }

    private AuthorizingSubjectDataPort portFor(final SubjectAccess decision) {

        final SubjectDataPort delegate = new SubjectDataPort() {

            @Override
            public SubjectExport export(final SubjectRef subject) {

                reached.add(subject);
                return SubjectExport.empty(subject, NOW);
            }

            @Override
            public ErasureReport erase(final SubjectRef subject, final ErasureStrategy strategy) {

                reached.add(subject);
                return ErasureReport.complete(subject, NOW, null, List.of());
            }
        };
        return new AuthorizingSubjectDataPort(delegate, (subject, roles) -> {

            askedRoles.set(roles);
            return decision;
        }, type -> ADMIN_ONLY);
    }
}
