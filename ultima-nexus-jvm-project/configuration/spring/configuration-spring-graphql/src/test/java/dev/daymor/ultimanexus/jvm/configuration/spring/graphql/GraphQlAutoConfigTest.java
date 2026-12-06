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

package dev.daymor.ultimanexus.jvm.configuration.spring.graphql;

import java.util.List;
import java.util.concurrent.Flow;
import java.util.concurrent.SubmissionPublisher;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.FilteredClassLoader;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.graphql.execution.DataFetcherExceptionResolver;
import org.springframework.graphql.execution.ReactiveSecurityDataFetcherExceptionResolver;
import org.springframework.graphql.execution.SecurityDataFetcherExceptionResolver;
import org.springframework.graphql.execution.SubscriptionExceptionResolver;

import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent;
import dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql.ConnectionAssembler;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql.FrameworkExceptionResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.graphql.GraphQlSubscriptionBridge;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link GraphQlAutoConfig}, proving what an application
 * gets without writing any wiring of its own.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class GraphQlAutoConfigTest {

    /** The auto-configuration under test. */
    private static final AutoConfigurations UNDER_TEST = AutoConfigurations.of(GraphQlAutoConfig.class);

    /** The runner applying the auto-configuration under test. */
    private final ApplicationContextRunner runner = new ApplicationContextRunner().withConfiguration(UNDER_TEST);

    /** A servlet web application. */
    private final WebApplicationContextRunner servletRunner
        = new WebApplicationContextRunner().withConfiguration(UNDER_TEST);

    /** A reactive web application. */
    private final ReactiveWebApplicationContextRunner reactiveRunner
        = new ReactiveWebApplicationContextRunner().withConfiguration(UNDER_TEST);

    @Test
    void shouldRegisterBothErrorSeamsWhenTheEngineIsPresent() {

        runner.run(context -> {

            // Registering only the data-fetcher resolver would leave a failing subscription reported as the
            // engine's opaque default, because that seam is past where a data fetcher can be observed.
            assertThat(context).hasSingleBean(DataFetcherExceptionResolver.class);
            assertThat(context).hasSingleBean(SubscriptionExceptionResolver.class);
        });
    }

    @Test
    void shouldRegisterTheConnectionAssemblerWhenTheEngineIsPresent() {

        runner.run(context -> assertThat(context).hasSingleBean(ConnectionAssembler.class));
    }

    @Test
    void shouldNotRegisterTheSubscriptionBridgeWhenNoChangeFeedExists() {

        runner.run(context -> assertThat(context).doesNotHaveBean(GraphQlSubscriptionBridge.class));
    }

    @Test
    void shouldRegisterTheSubscriptionBridgeWhenChangeFeedExists() {

        runner.withUserConfiguration(ChangeFeedConfig.class)
            .run(context -> assertThat(context).hasSingleBean(GraphQlSubscriptionBridge.class));
    }

    @Test
    void shouldReportAccessDenialsBeforeTheCatchAllOnServletApplication() {

        servletRunner.run(context -> {

            // The catch-all reports anything it sees as a sanitised INTERNAL_ERROR, so a method-security refusal has
            // to reach the security resolver first to come back as UNAUTHORIZED or FORBIDDEN.
            final List<DataFetcherExceptionResolver> resolvers = orderedResolvers(context);

            assertThat(resolvers).hasSize(2);
            assertThat(resolvers.getFirst()).isInstanceOf(SecurityDataFetcherExceptionResolver.class);
            assertThat(resolvers.getLast()).isInstanceOf(FrameworkExceptionResolver.class);
        });
    }

    @Test
    void shouldReportAccessDenialsBeforeTheCatchAllOnReactiveApplication() {

        reactiveRunner.run(context -> {

            final List<DataFetcherExceptionResolver> resolvers = orderedResolvers(context);

            assertThat(resolvers).hasSize(2);
            assertThat(resolvers.getFirst()).isInstanceOf(ReactiveSecurityDataFetcherExceptionResolver.class);
            assertThat(resolvers.getLast()).isInstanceOf(FrameworkExceptionResolver.class);
        });
    }

    @Test
    void shouldRegisterNoSecurityResolverWhenSpringSecurityIsAbsent() {

        servletRunner.withClassLoader(new FilteredClassLoader("org.springframework.security"))
            .run(context -> assertThat(context).doesNotHaveBean(SecurityDataFetcherExceptionResolver.class)
                .hasSingleBean(DataFetcherExceptionResolver.class));
    }

    private static List<DataFetcherExceptionResolver> orderedResolvers(final ApplicationContext context) {

        return context.getBeanProvider(DataFetcherExceptionResolver.class).orderedStream().toList();
    }

    /** Supplies the change feed the bridge is conditional on. */
    @Configuration(proxyBeanMethods = false)
    static class ChangeFeedConfig {

        @Bean
        ChangeFeedPort changeFeedPort() {

            return request -> emptyFeed();
        }

        private static Flow.Publisher<ChangeEvent> emptyFeed() {

            return new SubmissionPublisher<>();
        }
    }
}
