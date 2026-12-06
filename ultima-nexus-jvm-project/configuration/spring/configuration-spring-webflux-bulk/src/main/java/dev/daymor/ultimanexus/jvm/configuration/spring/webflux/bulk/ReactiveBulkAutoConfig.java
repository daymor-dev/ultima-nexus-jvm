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

package dev.daymor.ultimanexus.jvm.configuration.spring.webflux.bulk;

import jakarta.validation.Validator;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.reactive.HandlerMapping;

import dev.daymor.ultimanexus.jvm.configuration.spring.bulk.core.BulkCoreAutoConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.bulk.BulkProperties;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.IdempotencyWebFilter;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.InMemoryReactiveIdempotencyStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.MappedIdempotentHandlers;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.ReactiveBulkItemValidationAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.bulk.ReactiveIdempotencyStore;

/**
 * Spring Boot auto-configuration for the reactive bulk endpoints.
 *
 * <p>
 * The properties and the request helpers come from {@link BulkCoreAutoConfig}, which this configuration follows.
 * It adds the {@link ReactiveBulkItemValidationAdvice} that validates every item of a bulk request body, active
 * only in a reactive web application so a servlet application keeps its own advice. The bulk transaction
 * boundary is the reactive write transaction every reactive service already injects, so nothing is registered
 * for it here.
 * </p>
 *
 * {@snippet :
 *
 * // Registered through AutoConfiguration.imports - no application code.
 * // ultima-nexus.bulk.safety.max-items-per-request=250
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveBulkItemValidationAdvice
 * @since  0.9.0
 */
@AutoConfiguration(after = BulkCoreAutoConfig.class)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
@EnableConfigurationProperties(ReactiveIdempotencyProperties.class)
public class ReactiveBulkAutoConfig {

    /**
     * Registers the advice cascading a bulk request's validation into its items.
     *
     * @param  validators the application's bean validators.
     * @return            the advice.
     */
    @Bean
    @ConditionalOnMissingBean
    public
        ReactiveBulkItemValidationAdvice reactiveBulkItemValidationAdvice(final ObjectProvider<Validator> validators) {

        return new ReactiveBulkItemValidationAdvice(validators);
    }

    /**
     * The bounded in-memory store of the responses a repeated key replays; define a bean of
     * {@link ReactiveIdempotencyStore} to replace it with a shared store.
     *
     * @param  properties the idempotency properties.
     * @return            the in-memory store.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(prefix = "ultima-nexus.idempotency", name = "enabled", matchIfMissing = true)
    public ReactiveIdempotencyStore reactiveIdempotencyStore(final ReactiveIdempotencyProperties properties) {

        return new InMemoryReactiveIdempotencyStore(properties.ttl(), properties.maxSize(),
            properties.inFlightTimeout());
    }

    /**
     * The filter replaying the stored response of a repeated {@code Idempotency-Key} on a bulk route and on a
     * handler marked {@code @Idempotent}.
     *
     * @param  store           the store remembering the responses.
     * @param  properties      the bulk properties naming the bulk path segment.
     * @param  handlerMappings the application's handler mappings, read on the first request.
     * @return                 the filter.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnBean(ReactiveIdempotencyStore.class)
    public IdempotencyWebFilter idempotencyWebFilter(
        final ReactiveIdempotencyStore store, final BulkProperties properties,
        final ObjectProvider<HandlerMapping> handlerMappings) {

        return new IdempotencyWebFilter(store, properties.pathSegment(),
            new MappedIdempotentHandlers(() -> handlerMappings.orderedStream().toList()));
    }
}
