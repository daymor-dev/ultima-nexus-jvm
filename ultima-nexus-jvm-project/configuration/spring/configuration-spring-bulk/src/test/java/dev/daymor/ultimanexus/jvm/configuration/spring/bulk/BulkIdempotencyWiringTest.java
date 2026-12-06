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

package dev.daymor.ultimanexus.jvm.configuration.spring.bulk;

import java.security.Principal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.configuration.spring.bulk.core.BulkCoreAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.InFlightKeys;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.CachedIdempotentResponse;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency.IdempotencyStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Wires {@link BulkAutoConfig} into a plain Spring MVC application that has no Spring Security at all, and proves
 * the registered {@link BulkIdempotencyInterceptor} is present exactly once and the replay it enables works over
 * the real dispatcher.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class BulkIdempotencyWiringTest {

    /** The bulk route. */
    private static final String BULK_ROUTE = "/api/things/bulk";

    /** A route outside the bulk surface. */
    private static final String PLAIN = "/api/things/plain";

    /** The key header. */
    private static final String KEY_HEADER = "Idempotency-Key";

    /** The key sent. */
    private static final String KEY = "key-1";

    /** The request body. */
    private static final String BODY = "{\"items\":[1]}";

    /** The name of the configurer bean registering the interceptor. */
    private static final String CONFIGURER = "bulkIdempotencyInterceptorConfigurer";

    /** The first caller. */
    private static final Principal ALICE = () -> "alice";

    /** The second caller. */
    private static final Principal BOB = () -> "bob";

    /** Three handler runs. */
    private static final int THREE_RUNS = 3;

    /** Four handler runs. */
    private static final int FOUR_RUNS = 4;

    /** Counts handler executions. */
    private static final AtomicInteger EXECUTIONS = new AtomicInteger();

    /** Runs the auto-configuration in a servlet application without Spring Security. */
    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(BulkCoreAutoConfig.class, BulkAutoConfig.class))
        .withUserConfiguration(MvcApp.class);

    @Test
    void shouldRegisterTheInterceptorExactlyOnce() {

        runner.run(context -> {

            final ExposedRegistry registry = new ExposedRegistry();
            context.getBeansOfType(WebMvcConfigurer.class).values().forEach(c -> c.addInterceptors(registry));

            assertThat(List.of(context.getBeanNamesForType(BulkIdempotencyFilter.class).length,
                context.getBeansOfType(WebMvcConfigurer.class).keySet().stream().filter(CONFIGURER::equals).count(),
                registry.getInterceptors().stream().filter(BulkIdempotencyInterceptor.class::isInstance).count()))
                .containsExactly(1, 1L, 1L);
        });
    }

    @Test
    void shouldReplayForAuthenticatedCallerOnBulkRouteAndLeaveOtherRoutesAlone() {

        runner.run(context -> {

            EXECUTIONS.set(0);
            final MockMvc mvc = mvc(context);
            mvc.perform(post(BULK_ROUTE, ALICE));
            mvc.perform(post(BULK_ROUTE, ALICE));
            mvc.perform(post(PLAIN, ALICE));
            mvc.perform(post(PLAIN, ALICE));

            assertThat(EXECUTIONS).hasValue(THREE_RUNS);
        });
    }

    @Test
    void shouldKeepTwoCallersApartAndRunUnauthenticatedRequestsEveryTime() {

        runner.run(context -> {

            EXECUTIONS.set(0);
            final MockMvc mvc = mvc(context);
            mvc.perform(post(BULK_ROUTE, ALICE));
            mvc.perform(post(BULK_ROUTE, BOB));
            mvc.perform(post(BULK_ROUTE, null));
            mvc.perform(post(BULK_ROUTE, null));

            assertThat(EXECUTIONS).hasValue(FOUR_RUNS);
        });
    }

    private static MockMvc mvc(final ApplicationContext context) {

        return MockMvcBuilders.webAppContextSetup((WebApplicationContext) context)
            .addFilters(context.getBean(BulkIdempotencyFilter.class))
            .build();
    }

    private static MockHttpServletRequestBuilder post(final String path, final Principal principal) {

        final MockHttpServletRequestBuilder builder = MockMvcRequestBuilders.post(path)
            .contentType(MediaType.APPLICATION_JSON)
            .header(KEY_HEADER, KEY)
            .content(BODY);

        if (principal == null) {

            return builder;
        }
        return builder.principal(principal);
    }

    /** Makes the registered interceptors readable. */
    private static final class ExposedRegistry extends InterceptorRegistry {

        @Override
        public List<Object> getInterceptors() {

            return super.getInterceptors();
        }
    }

    /** A plain MVC application: no Spring Security, an in-memory store and one controller. */
    @Configuration(proxyBeanMethods = false)
    @EnableWebMvc
    static class MvcApp {

        @Bean
        BulkProperties bulkProperties() {

            return BulkProperties.defaults();
        }

        @Bean
        IdempotencyStore idempotencyStore() {

            final Map<String, CachedIdempotentResponse> entries = new ConcurrentHashMap<>();

            final InFlightKeys claims
                = new InFlightKeys(InFlightKeys.DEFAULT_TIMEOUT, InFlightKeys.DEFAULT_MAX_ENTRIES);

            return new IdempotencyStore() {

                @Override
                public InFlightKeys.Outcome claim(final String idempotencyKey) {

                    return claims.acquire(idempotencyKey);
                }

                @Override
                public void release(final String idempotencyKey) {

                    claims.release(idempotencyKey);
                }

                @Override
                public Optional<CachedIdempotentResponse> lookup(final String idempotencyKey) {

                    return Optional.ofNullable(entries.get(idempotencyKey));
                }

                @Override
                public void store(final String idempotencyKey, final CachedIdempotentResponse response) {

                    entries.put(idempotencyKey, response);
                }
            };
        }

        @Bean
        Things things() {

            return new Things();
        }
    }

    /** The handler. */
    @RestController
    static class Things {

        @PostMapping(path = {
            BULK_ROUTE, PLAIN
        })
        String handle() {

            return "run-" + EXECUTIONS.incrementAndGet();
        }
    }
}
