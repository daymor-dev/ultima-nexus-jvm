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

package dev.daymor.ultimanexus.jvm.configuration.spring.resilience;

import java.time.Duration;

import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.core.Disposable;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.GuardedCallable;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.OperationOverloadedException;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceGate;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResilienceOperationBinding;
import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.resilience.ReactiveResilienceGuard;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.service.GuardableTestPort;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Boot-context tests proving {@link ResilienceAutoConfig} registers the gate,
 * resolver, registrar, and reactive guard — and, critically, that the registrar
 * actually wraps a bound service so the declared limit is really enforced.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ResilienceAutoConfigTest {

    /** The bean name the test binding guards. */
    private static final String SERVICE_BEAN = "guardedService";

    /** The policy name the test binding selects. */
    private static final String STRICT = "strict";

    /** Property prefix for the strict policy's values. */
    private static final String STRICT_PREFIX = "ultima-nexus.resilience.policy.strict.";

    /** Property setting the strict bound to a single concurrent call. */
    private static final String BOUND_OF_ONE = STRICT_PREFIX + "max-concurrent=1";

    /** Property making the strict policy shed instead of waiting. */
    private static final String SHED_IMMEDIATELY = STRICT_PREFIX + "acquire-timeout=0s";

    /** The value the counting service returns. */
    private static final String DONE = "done";

    /** The bean name of the service no binding names. */
    private static final String UNBOUND_BEAN = "plainService";

    /** A bound service that reaches the registrar already wrapped in another proxy. */
    private static final String PRE_PROXIED_BEAN = "preProxiedService";

    /** How long a reactive assertion waits before failing. */
    private static final Duration VERIFY_TIMEOUT = Duration.ofSeconds(5);

    /** Boot-context runner with the resilience auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(ResilienceAutoConfig.class));

    @Test
    void shouldRegisterTheGateResolverRegistrarAndReactiveGuard() {

        runner.run(context -> {

            assertThat(context).hasSingleBean(ResilienceGate.class);
            assertThat(context).hasSingleBean(ResiliencePolicyResolver.class);
            assertThat(context).hasSingleBean(ResilienceRegistrar.class);
            assertThat(context).hasSingleBean(ReactiveResilienceGuard.class);
        });
    }

    @Test
    void shouldBackOffWhenTheApplicationSuppliesItsOwnGate() {

        runner.withUserConfiguration(CustomGateConfig.class)
            .run(context -> assertThat(context).getBean(ResilienceGate.class).isInstanceOf(NoopGate.class));
    }

    @Test
    void shouldNotRegisterAnythingWhenTheRuntimeIsDisabled() {

        runner.withPropertyValues("ultima-nexus.resilience.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(ResilienceRegistrar.class));
    }

    @Test
    void shouldWrapTheServiceNamedByTheBinding() {

        runner.withUserConfiguration(GuardedServiceConfig.class)
            .run(context -> assertThat(AopUtils.isAopProxy(context.getBean(SERVICE_BEAN))).isTrue());
    }

    @Test
    void shouldWrapTheServiceThatAnotherProxyAlreadyWraps() {

        // In a real application the service is already a CGLIB proxy by the time this runs — one
        // created for @Transactional. A CGLIB subclass declares only Spring's own proxy interfaces,
        // so a check that looks at the directly declared interfaces alone finds no service port and
        // silently leaves the policy unenforced.
        runner.withUserConfiguration(GuardedServiceConfig.class, PreProxiedServiceConfig.class)
            .run(context -> assertThat(AopUtils.isAopProxy(context.getBean(PRE_PROXIED_BEAN))).isTrue());
    }

    @Test
    void shouldShedOnTheServiceThatAnotherProxyAlreadyWraps() {

        runner.withUserConfiguration(GuardedServiceConfig.class, PreProxiedServiceConfig.class)
            .withPropertyValues(BOUND_OF_ONE, SHED_IMMEDIATELY)
            .run(context -> {

                final InheritedPortService service = context.getBean(PRE_PROXIED_BEAN, InheritedPortService.class);

                assertThatThrownBy(() -> assertThat(service.reentrant(service)).isEqualTo(DONE))
                    .isInstanceOf(OperationOverloadedException.class);
            });
    }

    @Test
    void shouldLeaveTheUnboundServiceUnguardedEvenThoughItIsProxied() {

        // Every framework service bean is proxied, because selecting by binding during
        // post-processing would re-enter bean creation. A service with no binding
        // resolves to an inert policy, so its calls are never shed regardless of load.
        runner.withUserConfiguration(GuardedServiceConfig.class)
            .withPropertyValues(BOUND_OF_ONE, SHED_IMMEDIATELY)
            .run(context -> {

                final CountingService plain = context.getBean(UNBOUND_BEAN, CountingService.class);

                assertThat(plain.reentrant(plain)).isEqualTo(DONE);
            });
    }

    @Test
    void shouldShedTheSecondSubscriberWhenTheReactiveBoundIsHeld() {

        // A reactive method returns as soon as the pipeline is assembled, so guarding
        // assembly would release the permit before any work ran and leave the bound
        // unenforced. The permit must be held for the SUBSCRIPTION's lifetime.
        runner.withUserConfiguration(GuardedServiceConfig.class)
            .withPropertyValues(BOUND_OF_ONE, SHED_IMMEDIATELY)
            .run(context -> {

                final CountingService service = context.getBean(SERVICE_BEAN, CountingService.class);

                // Hold the single permit with a live subscription that never completes,
                // then prove a second subscriber cannot get in.
                final Disposable holder = service.reactiveNeverCompletes().subscribe();

                try {

                    StepVerifier.create(service.reactiveWork())
                        .expectError(OperationOverloadedException.class)
                        .verify(VERIFY_TIMEOUT);
                } finally {

                    holder.dispose();
                }
            });
    }

    @Test
    void shouldAdmitAnUncontendedReactiveCall() {

        runner.withUserConfiguration(GuardedServiceConfig.class)
            .withPropertyValues(BOUND_OF_ONE, SHED_IMMEDIATELY)
            .run(context -> {

                final CountingService service = context.getBean(SERVICE_BEAN, CountingService.class);

                StepVerifier.create(service.reactiveWork()).expectNext(DONE).verifyComplete();
            });
    }

    @Test
    void shouldNotRecurseWhenAnUnboundServiceIsCalled() {

        // Resolving the bindings from inside a guarded call would re-enter the proxy
        // that is making it, recursing until the stack overflows.
        runner.withUserConfiguration(GuardedServiceConfig.class)
            .run(context -> assertThat(context.getBean(UNBOUND_BEAN, CountingService.class).work()).isEqualTo(DONE));
    }

    @Test
    void shouldKeepTheProxyAssignableToTheConcreteServiceType() {

        // A generated service is injected by its concrete type, so an interface proxy
        // would fail every such injection point at context startup.
        runner.withUserConfiguration(GuardedServiceConfig.class)
            .run(context -> assertThat(context.getBean(SERVICE_BEAN)).isInstanceOf(CountingService.class));
    }

    @Test
    void shouldNotProxyTheBeanThatIsNotService() {

        runner.withUserConfiguration(GuardedServiceConfig.class)
            .run(context -> assertThat(AopUtils.isAopProxy(context.getBean("plainHelper"))).isFalse());
    }

    @Test
    void shouldEnforceTheConfiguredLimitThroughTheWrappedService() {

        runner.withUserConfiguration(GuardedServiceConfig.class)
            .withPropertyValues(BOUND_OF_ONE, SHED_IMMEDIATELY)
            .run(context -> {

                final CountingService service = context.getBean(SERVICE_BEAN, CountingService.class);

                assertThat(service.work()).isEqualTo(DONE);
            });
    }

    @Test
    void shouldShedTheSecondCallWhenTheBoundIsAlreadyHeld() {

        runner.withUserConfiguration(GuardedServiceConfig.class)
            .withPropertyValues(BOUND_OF_ONE, SHED_IMMEDIATELY)
            .run(context -> {

                final CountingService service = context.getBean(SERVICE_BEAN, CountingService.class);

                assertThatThrownBy(() -> assertThat(service.reentrant(service)).isEqualTo(DONE))
                    .isInstanceOf(OperationOverloadedException.class);
            });
    }

    /**
     * Supplies an application-owned gate so the auto-config has something to
     * back off from.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    static class CustomGateConfig {

        /**
         * Returns the application's own gate.
         *
         * @return the custom gate.
         */
        @Bean
        ResilienceGate customGate() {

            return new NoopGate();
        }
    }

    /**
     * Supplies a guarded service plus its binding, and an unbound peer.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    static class GuardedServiceConfig {

        /**
         * Returns the service the binding names.
         *
         * @return the guarded service.
         */
        @Bean(SERVICE_BEAN)
        CountingService guardedService() {

            return new CountingService();
        }

        /**
         * Returns a service no binding names.
         *
         * @return the unguarded service.
         */
        @Bean(UNBOUND_BEAN)
        CountingService plainService() {

            return new CountingService();
        }

        /**
         * Returns a bean whose name is not a service, so it is never proxied.
         *
         * @return the plain helper.
         */
        @Bean("plainHelper")
        CountingService plainHelper() {

            return new CountingService();
        }

        /**
         * Returns the binding linking the guarded service to the strict policy.
         *
         * @return the operation binding.
         */
        @Bean
        ResilienceOperationBinding guardedServiceBinding() {

            return new StrictBinding();
        }
    }

    /**
     * Supplies a bound service that is already a CGLIB proxy when the registrar sees it.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    static class PreProxiedServiceConfig {

        /**
         * Returns the service wrapped in a CGLIB proxy, as an application's own
         * {@code @Transactional} advice would leave it.
         *
         * @return the pre-proxied service.
         */
        @Bean(PRE_PROXIED_BEAN)
        InheritedPortService preProxiedService() {

            return new InheritedPortService();
        }

        /**
         * Returns the binding linking the pre-proxied service to the strict policy.
         *
         * @return the operation binding.
         */
        @Bean
        ResilienceOperationBinding preProxiedServiceBinding() {

            return new PreProxiedBinding();
        }
    }

    /**
     * A service whose framework port is declared by its superclass rather than by
     * itself, as a generated service wrapped in any other proxy appears.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static class InheritedPortService extends CountingService {

        // The port is inherited; this type declares none of its own.
    }

    /**
     * Binds {@code preProxiedService} to the {@code strict} policy.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    static final class PreProxiedBinding implements ResilienceOperationBinding {

        @Override
        public String serviceBeanName() {

            return PRE_PROXIED_BEAN;
        }

        @Override
        public String policyName() {

            return STRICT;
        }
    }

    /**
     * Binds {@code guardedService} to the {@code strict} policy.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class StrictBinding implements ResilienceOperationBinding {

        @Override
        public String serviceBeanName() {

            return SERVICE_BEAN;
        }

        @Override
        public String policyName() {

            return STRICT;
        }
    }

    /**
     * A service whose {@code reentrant} call re-enters the proxy while still
     * holding a permit, which is how the test saturates a bound of one.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public static class CountingService implements GuardableTestPort {

        /**
         * Returns a fixed result.
         *
         * @return the result.
         */
        public String work() {

            return DONE;
        }

        /**
         * Calls back into the proxied peer while holding this call's permit.
         *
         * @param  self the proxied service to re-enter.
         * @return      the nested call's result.
         */
        public String reentrant(final CountingService self) {

            return self.work();
        }

        /**
         * Returns a single-valued pipeline, so the interceptor takes its
         * reactive path.
         *
         * @return the pipeline emitting the result.
         */
        public Mono<String> reactiveWork() {

            return Mono.just(DONE);
        }

        /**
         * Returns a pipeline that never terminates, used to pin the permit for
         * as long as the subscription lives.
         *
         * @return the never-completing pipeline.
         */
        public Mono<String> reactiveNeverCompletes() {

            return Mono.never();
        }
    }

    /**
     * A gate that admits everything, standing in for an application-supplied
     * backend.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NoopGate implements ResilienceGate {

        @Override
        public <T> T call(final ResiliencePolicy policy, final GuardedCallable<T> operation) {

            return operation.call();
        }
    }
}
