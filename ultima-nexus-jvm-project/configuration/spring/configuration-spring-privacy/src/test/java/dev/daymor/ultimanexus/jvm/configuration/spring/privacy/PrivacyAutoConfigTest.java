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

package dev.daymor.ultimanexus.jvm.configuration.spring.privacy;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccess;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessScope;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.AuthorizingSubjectDataPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.PrivacyPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SelfOrRoleSubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SubjectDataContribution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link PrivacyAutoConfig}.
 *
 * <p>
 * They hold the wiring decisions that make the privacy routes safe by default: a policy is always present, it is the
 * self-or-role rule unless the application supplies its own, and the application's erasure listeners reach the
 * erasure.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PrivacyAutoConfigTest {

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The subject identifier requests carry. */
    private static final String SUBJECT_ID = "cust-1";

    /** The identifier of a signed-in caller who is not the subject. */
    private static final String STRANGER_ID = "cust-2";

    /** The role a subject entity may admit. */
    private static final String ADMIN = "ADMIN";

    /** The event the guard notes. */
    private static final String BEFORE = "before";

    /** The subject the requests name. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, SUBJECT_ID);

    /** A runner with one contribution, which is what switches the privacy wiring on. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(PrivacyAutoConfig.class))
            .withBean(SubjectDataContribution.class, () -> new StubContribution());

    @Test
    void shouldPublishTheSelfOrRolePolicyByDefault() {

        runner.run(context -> assertThat(context).hasSingleBean(SubjectAccessPolicy.class)
            .getBean(SubjectAccessPolicy.class)
            .isInstanceOf(SelfOrRoleSubjectAccessPolicy.class));
    }

    @Test
    void shouldRefuseEveryRequestWhenTheApplicationHasNoSecurityContext() {

        runner.run(context -> assertThat(context.getBean(SubjectAccessPolicy.class).decide(SUBJECT, Set.of(ADMIN)))
            .isEqualTo(SubjectAccess.UNAUTHENTICATED));
    }

    @Test
    void shouldAdmitTheSubjectWhenTheApplicationHasSecurityContext() {

        runner.withBean(SecurityContextAccessor.class, () -> accessorFor(SUBJECT_ID, Set.of()))
            .run(context -> assertThat(context.getBean(SubjectAccessPolicy.class).decide(SUBJECT, Set.of()))
                .isEqualTo(SubjectAccess.ALLOWED));
    }

    @Test
    void shouldBackOffWhenTheApplicationDeclaresItsOwnPolicy() {

        final SubjectAccessPolicy own = (subject, roles) -> SubjectAccess.ALLOWED;

        runner.withBean(SubjectAccessPolicy.class, () -> own)
            .run(context -> assertThat(context).hasSingleBean(SubjectAccessPolicy.class)
                .getBean(SubjectAccessPolicy.class)
                .isSameAs(own));
    }

    @Test
    void shouldHandTheApplicationsErasureListenersToTheErasure() {

        final List<String> calls = new java.util.ArrayList<>();
        final SubjectErasureListener listener = new SubjectErasureListener() {

            @Override
            public void beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

                calls.add(BEFORE);
            }
        };

        runner.withBean(SubjectErasureListener.class, () -> listener).run(context -> {

            context.getBean(PrivacyPortBeans.RAW_SUBJECT_DATA_PORT, SubjectDataPort.class)
                .erase(SUBJECT, ErasureStrategy.ANONYMIZE);

            assertThat(calls).containsExactly(BEFORE);
        });
    }

    @Test
    void shouldInjectTheAuthorizingPortWheneverSubjectDataPortIsRequested() {

        runner.run(context -> assertThat(context.getBean(SubjectDataPort.class))
            .isInstanceOf(AuthorizingSubjectDataPort.class));
    }

    @Test
    void shouldRefuseStrangerOnTheInjectedPortWithoutErasing() {

        final List<String> calls = new java.util.ArrayList<>();

        runner.withBean(SecurityContextAccessor.class, () -> accessorFor(STRANGER_ID, Set.of()))
            .withBean(SubjectErasureListener.class, () -> guardNoting(calls))
            .run(context -> {

                final SubjectDataPort port = context.getBean(SubjectDataPort.class);

                assertThatThrownBy(() -> port.export(SUBJECT)).isInstanceOf(SubjectAccessDeniedException.class);
                assertThatThrownBy(() -> port.erase(SUBJECT, ErasureStrategy.ANONYMIZE))
                    .isInstanceOf(SubjectAccessDeniedException.class);
                assertThat(calls).isEmpty();
            });
    }

    @Test
    void shouldAskAnonymousCallerToSignInOnTheInjectedPort() {

        runner.run(context -> assertThatThrownBy(() -> context.getBean(SubjectDataPort.class).export(SUBJECT))
            .isInstanceOf(SubjectAuthenticationRequiredException.class));
    }

    @Test
    void shouldAdmitTheSubjectOnTheInjectedPort() {

        runner.withBean(SecurityContextAccessor.class, () -> accessorFor(SUBJECT_ID, Set.of()))
            .run(context -> assertThat(context.getBean(SubjectDataPort.class).export(SUBJECT).subject())
                .isEqualTo(SUBJECT));
    }

    @Test
    void shouldAdmitRoleTheSubjectEntitysScopeDeclares() {

        runner.withBean(SecurityContextAccessor.class, () -> accessorFor(STRANGER_ID, Set.of(ADMIN)))
            .withBean(SubjectAccessScope.class, () -> scopeAdmitting(ADMIN))
            .run(context -> assertThat(context.getBean(SubjectDataPort.class).export(SUBJECT).subject())
                .isEqualTo(SUBJECT));
    }

    @Test
    void shouldRefuseThatRoleWhenNoScopeDeclaresIt() {

        runner.withBean(SecurityContextAccessor.class, () -> accessorFor(STRANGER_ID, Set.of(ADMIN)))
            .run(context -> assertThatThrownBy(() -> context.getBean(SubjectDataPort.class).export(SUBJECT))
                .isInstanceOf(SubjectAccessDeniedException.class));
    }

    @Test
    void shouldLeaveTheRawPortOpenToTrustedSystemCaller() {

        runner.run(context -> assertThat(
            context.getBean(PrivacyPortBeans.RAW_SUBJECT_DATA_PORT, SubjectDataPort.class).export(SUBJECT).subject())
            .isEqualTo(SUBJECT));
    }

    private static SubjectErasureListener guardNoting(final List<String> calls) {

        return new SubjectErasureListener() {

            @Override
            public void beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

                calls.add(BEFORE);
            }
        };
    }

    private static SubjectAccessScope scopeAdmitting(final String role) {

        return new SubjectAccessScope() {

            @Override
            public String getSubjectType() {

                return CUSTOMER;
            }

            @Override
            public Set<String> getAccessRoles() {

                return Set.of(role);
            }
        };
    }

    private static SecurityContextAccessor accessorFor(final String id, final Set<String> roles) {

        return new SecurityContextAccessor() {

            @Override
            public Optional<Principal> currentPrincipal() {

                return Optional.of(new Principal(id, id, roles, Map.of()));
            }

            @Override
            public boolean hasRole(final String role) {

                return roles.contains(role);
            }

            @Override
            public Set<String> currentRoles() {

                return roles;
            }
        };
    }

    /** A contribution reading and erasing nothing, present only to switch the wiring on. */
    private static final class StubContribution implements SubjectDataContribution {

        @Override
        public String entityType() {

            return CUSTOMER;
        }

        @Override
        public int erasureOrder() {

            return 0;
        }

        @Override
        public List<SubjectRecord> read(final SubjectRef subject) {

            return List.of();
        }

        @Override
        public long erase(final SubjectRef subject, final ErasureStrategy strategy) {

            return 0;
        }
    }
}
