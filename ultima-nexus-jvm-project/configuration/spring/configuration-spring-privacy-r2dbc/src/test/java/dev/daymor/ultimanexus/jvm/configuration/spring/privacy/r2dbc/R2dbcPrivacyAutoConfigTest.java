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

package dev.daymor.ultimanexus.jvm.configuration.spring.privacy.r2dbc;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.Flow;

import io.r2dbc.spi.ConnectionFactory;
import io.r2dbc.spi.ConnectionFactoryMetadata;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.ReactiveSubjectErasureListener;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccess;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessPolicy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectAccessScope;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;
import dev.daymor.ultimanexus.jvm.application.contract.security.Principal;
import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAccessDeniedException;
import dev.daymor.ultimanexus.jvm.application.exception.SubjectAuthenticationRequiredException;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.AuthorizingReactiveSubjectDataPort;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.R2dbcSubjectTrailErasure;
import dev.daymor.ultimanexus.jvm.infrastructure.r2dbc.privacy.ReactiveSubjectDataContribution;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.PrivacyPortBeans;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy.SelfOrRoleSubjectAccessPolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link R2dbcPrivacyAutoConfig}.
 *
 * <p>
 * They hold the wiring decisions that make the reactive privacy routes safe by default: a policy is always present and
 * refuses without a security context, the application's erasure listeners reach the erasure, and the erasure runs in
 * the application's reactive transaction.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class R2dbcPrivacyAutoConfigTest {

    /** The event the operator notes. */
    private static final String TRANSACTION = "transaction";

    /** The event the guard notes. */
    private static final String BEFORE = "before";

    /** The subject entity type. */
    private static final String CUSTOMER = "Customer";

    /** The subject identifier requests carry. */
    private static final String SUBJECT_ID = "cust-1";

    /** The identifier of a signed-in caller who is not the subject. */
    private static final String STRANGER_ID = "cust-2";

    /** The role a subject entity may admit. */
    private static final String ADMIN = "ADMIN";

    /** The subject the requests name. */
    private static final SubjectRef SUBJECT = SubjectRef.of(CUSTOMER, SUBJECT_ID);

    /** A runner with one reactive contribution and a connection factory. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(R2dbcPrivacyAutoConfig.class, R2dbcPrivacyAccessAutoConfig.class))
        .withBean(ConnectionFactory.class, R2dbcPrivacyAutoConfigTest::connectionFactory)
        .withBean(ReactiveSubjectDataContribution.class, () -> new StubContribution());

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
    void shouldBackOffWhenTheApplicationDeclaresItsOwnPolicy() {

        final SubjectAccessPolicy own = (subject, roles) -> SubjectAccess.ALLOWED;

        runner.withBean(SubjectAccessPolicy.class, () -> own)
            .run(context -> assertThat(context).hasSingleBean(SubjectAccessPolicy.class)
                .getBean(SubjectAccessPolicy.class)
                .isSameAs(own));
    }

    @Test
    void shouldHandTheApplicationsErasureListenersAndTransactionToTheErasure() {

        final List<String> events = new ArrayList<>();
        final TransactionalOperator operator = mock(TransactionalOperator.class);
        given(operator.transactional(ArgumentMatchers.<Mono<Object>>any())).willAnswer(invocation -> {

            events.add(TRANSACTION);
            return invocation.getArgument(0);
        });
        final ReactiveSubjectErasureListener listener = new ReactiveSubjectErasureListener() {

            @Override
            public Flow.Publisher<Void> beforeErase(final SubjectRef subject, final ErasureStrategy strategy) {

                return ReactorFlow.toFlow(Mono.fromRunnable(() -> events.add(BEFORE)));
            }
        };

        final R2dbcSubjectTrailErasure trail = mock(R2dbcSubjectTrailErasure.class);
        given(trail.eraseTrail(any())).willReturn(Mono.just(0L));

        runner.withBean(TransactionalOperator.class, () -> operator)
            .withBean(R2dbcSubjectTrailErasure.class, () -> trail)
            .withBean(ReactiveSubjectErasureListener.class, () -> listener)
            .run(context -> {

                ReactorFlow
                    .toFlux(
                        context.getBean(PrivacyPortBeans.RAW_REACTIVE_SUBJECT_DATA_PORT, ReactiveSubjectDataPort.class)
                            .erase(SUBJECT, ErasureStrategy.ANONYMIZE))
                    .blockLast();

                assertThat(events).containsExactly(TRANSACTION, BEFORE);
            });
    }

    @Test
    void shouldInjectTheAuthorizingPortWheneverReactiveSubjectDataPortIsRequested() {

        runner.run(context -> assertThat(context.getBean(ReactiveSubjectDataPort.class))
            .isInstanceOf(AuthorizingReactiveSubjectDataPort.class));
    }

    @Test
    void shouldAskAnonymousCallerToSignInOnTheInjectedPort() {

        runner.run(context -> {

            final ReactiveSubjectDataPort port = context.getBean(ReactiveSubjectDataPort.class);

            assertThatThrownBy(() -> ReactorFlow.toFlux(port.export(SUBJECT)).blockLast())
                .isInstanceOf(SubjectAuthenticationRequiredException.class);
            assertThatThrownBy(() -> ReactorFlow.toFlux(port.erase(SUBJECT, ErasureStrategy.ANONYMIZE)).blockLast())
                .isInstanceOf(SubjectAuthenticationRequiredException.class);
        });
    }

    @Test
    void shouldRefuseStrangerOnTheInjectedPort() {

        runner.withBean(SecurityContextAccessor.class, () -> accessorFor(STRANGER_ID, Set.of()))
            .run(context -> assertThatThrownBy(
                () -> ReactorFlow.toFlux(context.getBean(ReactiveSubjectDataPort.class).export(SUBJECT)).blockLast())
                .isInstanceOf(SubjectAccessDeniedException.class));
    }

    @Test
    void shouldAdmitTheSubjectOnTheInjectedPort() {

        runner.withBean(SecurityContextAccessor.class, () -> accessorFor(SUBJECT_ID, Set.of()))
            .run(
                context -> assertThat(ReactorFlow.toFlux(context.getBean(ReactiveSubjectDataPort.class).export(SUBJECT))
                    .collectList()
                    .block()).isEmpty());
    }

    @Test
    void shouldAdmitRoleTheSubjectEntitysScopeDeclares() {

        runner.withBean(SecurityContextAccessor.class, () -> accessorFor(STRANGER_ID, Set.of(ADMIN)))
            .withBean(SubjectAccessScope.class, () -> scopeAdmitting(ADMIN))
            .run(
                context -> assertThat(ReactorFlow.toFlux(context.getBean(ReactiveSubjectDataPort.class).export(SUBJECT))
                    .collectList()
                    .block()).isEmpty());
    }

    @Test
    void shouldLeaveTheRawPortOpenToTrustedSystemCaller() {

        runner
            .run(context -> assertThat(
                ReactorFlow
                    .toFlux(
                        context.getBean(PrivacyPortBeans.RAW_REACTIVE_SUBJECT_DATA_PORT, ReactiveSubjectDataPort.class)
                            .export(SUBJECT))
                    .collectList()
                    .block())
                .isEmpty());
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

    // DatabaseClient.create reads the factory's metadata name to pick a bind-marker strategy, so a bare mock fails.
    private static ConnectionFactory connectionFactory() {

        final ConnectionFactory factory = mock(ConnectionFactory.class);
        final ConnectionFactoryMetadata metadata = mock(ConnectionFactoryMetadata.class);
        given(metadata.getName()).willReturn("PostgreSQL");
        given(factory.getMetadata()).willReturn(metadata);
        return factory;
    }

    /** A contribution reading and erasing nothing, present only to switch the wiring on. */
    private static final class StubContribution implements ReactiveSubjectDataContribution {

        @Override
        public String entityType() {

            return CUSTOMER;
        }

        @Override
        public int erasureOrder() {

            return 0;
        }

        @Override
        public Flux<SubjectRecord> read(final SubjectRef subject) {

            return Flux.empty();
        }

        @Override
        public Mono<Long> erase(final SubjectRef subject, final ErasureStrategy strategy) {

            return Mono.just(0L);
        }
    }
}
