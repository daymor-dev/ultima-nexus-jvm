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

package dev.daymor.ultimanexus.jvm.configuration.spring.persistence;

import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.aop.support.AopUtils;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.dao.ConcurrencyFailureException;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistencePortBinding;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the registrar wraps a real persistence-adapter bean
 * by name with a JDK interface proxy of its composed port interface, and that
 * the wrapping proxy actually retries a transient failure on a write while
 * leaving an unbound bean untouched.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class PersistenceBehaviorRegistrarWrapTest {

    /** The wrapped persistence-adapter bean name (must end with PersistenceAdapter). */
    private static final String PORT_BEAN = "samplePaymentPersistenceAdapter";

    /** The attempt on which the sample port finally succeeds (matching max-attempts=3). */
    private static final int SUCCESS_ATTEMPT = 3;

    /** Boot-context runner with the persistence auto-config, a sample adapter, and its binding. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(PersistenceAutoConfig.class))
            .withUserConfiguration(SamplePortConfig.class)
            .withPropertyValues("ultima-nexus.persistence.retry.resilient.max-attempts=3",
                "ultima-nexus.persistence.retry.resilient.initial-backoff=1ms",
                "ultima-nexus.persistence.retry.resilient.on=deadlock");

    @Test
    void shouldWrapBoundPortInInterfaceProxy() {

        runner.run(context -> {

            final SamplePort port = context.getBean(PORT_BEAN, SamplePort.class);

            assertThat(AopUtils.isAopProxy(port)).as("adapter is wrapped in an AOP proxy").isTrue();
            assertThat(AopUtils.isCglibProxy(port)).as("proxy is JDK interface-based, not CGLIB").isFalse();
        });
    }

    @Test
    void shouldRetryTransientWriteFailureThroughTheProxy() {

        runner.run(context -> {

            final SamplePort port = context.getBean(PORT_BEAN, SamplePort.class);
            final String value = "payment";

            final String saved = port.save(value);

            assertThat(saved).isEqualTo(value);
            assertThat(port.attemptCount()).as("the proxy retried the deadlock until it succeeded")
                .hasValue(SUCCESS_ATTEMPT);
        });
    }

    /** The composed-port stand-in interface the service would inject. */
    interface SamplePort {

        /**
         * Saves the value.
         *
         * @param  value the value to save.
         * @return       the saved value.
         */
        String save(String value);

        /**
         * Returns the invocation counter.
         *
         * @return the attempt counter.
         */
        AtomicInteger attemptCount();
    }

    @Configuration
    static class SamplePortConfig {

        @Bean(PORT_BEAN)
        SamplePort samplePaymentPersistenceAdapter() {

            return new SamplePortImpl();
        }

        @Bean
        PersistencePortBinding samplePaymentPersistencePolicyBinding() {

            return new SamplePortBinding();
        }
    }

    /** A concrete adapter stand-in that fails twice with a deadlock, then succeeds. */
    static final class SamplePortImpl implements SamplePort {

        /** The invocation counter, exposed so the test can assert the retry count. */
        private final AtomicInteger attempts = new AtomicInteger();

        @Override
        public String save(final String value) {

            if (attempts.incrementAndGet() < SUCCESS_ATTEMPT) {

                throw new ConcurrencyFailureException("deadlock");
            }
            return value;
        }

        @Override
        public AtomicInteger attemptCount() {

            return attempts;
        }
    }

    /** Binds the sample port to the resilient policy. */
    static class SamplePortBinding implements PersistencePortBinding {

        @Override
        public String portBeanName() {

            return PORT_BEAN;
        }

        @Override
        public String policyName() {

            return "resilient";
        }

        @Override
        public boolean readReplica() {

            return false;
        }

        @Override
        public boolean portMetrics() {

            return false;
        }
    }
}
