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

package dev.daymor.ultimanexus.jvm.configuration.spring.mvc.async;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.JacksonJsonRedisSerializer;
import org.springframework.data.redis.serializer.StringRedisSerializer;
import org.springframework.scheduling.annotation.EnableAsync;

import dev.daymor.ultimanexus.jvm.application.contract.async.AsyncJob;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.MetricsRecorder;
import dev.daymor.ultimanexus.jvm.application.contract.metrics.NoOpMetricsRecorder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.AsyncJobController;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.AsyncJobStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.AsyncOperationDispatcher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.AsyncOperationResponder;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.InMemoryAsyncJobStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.RedisAsyncJobStore;

/**
 * Registers the asynchronous operation runtime — a job store, the
 * dispatcher, and the job-status controller — so an operation invoked
 * asynchronously returns {@code 202 Accepted} with a pollable status
 * resource out of the box.
 *
 * <p>
 * The store backend is selected by {@code ultima-nexus.async.store}:
 * {@code in-memory} (default, single-instance) or {@code redis} (shared,
 * requiring Spring Data Redis). The Redis store lives in a nested
 * configuration guarded on {@link RedisConnectionFactory} so the
 * auto-configuration loads cleanly even when the driver is absent. The
 * whole runtime is gated on {@code ultima-nexus.async.enabled} (default
 * {@code true}); {@link EnableAsync} switches on Spring's {@code @Async}
 * support for the dispatcher.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    AsyncProperties
 * @since  0.9.0
 */
@AutoConfiguration
@ConditionalOnClass(AsyncOperationDispatcher.class)
@ConditionalOnProperty(prefix = AsyncProperties.PREFIX, name = "enabled", matchIfMissing = true)
@EnableConfigurationProperties(AsyncProperties.class)
@EnableAsync
public class AsyncAutoConfig {

    /**
     * Registers the in-memory job store — the default backend, selected
     * when {@code ultima-nexus.async.store} is unset or {@code in-memory}.
     *
     * @param  properties the resolved async properties.
     * @return            the in-memory store.
     */
    @Bean
    @ConditionalOnMissingBean
    @ConditionalOnProperty(
        prefix = AsyncProperties.PREFIX,
        name = "store",
        havingValue = "in-memory",
        matchIfMissing = true)
    public AsyncJobStore asyncJobStore(final AsyncProperties properties) {

        return new InMemoryAsyncJobStore(properties.resolvedMaxSize());
    }

    /**
     * Registers the asynchronous dispatcher bound to the resolved
     * store, recording each job's wall-clock duration through the
     * application's {@link MetricsRecorder} (a no-op fallback is used
     * when no metrics backend is wired).
     *
     * @param  store   the resolved job store.
     * @param  metrics the available metrics recorder, if any.
     * @return         the dispatcher.
     */
    @Bean
    @ConditionalOnMissingBean
    public AsyncOperationDispatcher asyncOperationDispatcher(
        final AsyncJobStore store, final ObjectProvider<MetricsRecorder> metrics) {

        return new AsyncOperationDispatcher(store, metrics.getIfAvailable(NoOpMetricsRecorder::new));
    }

    /**
     * Registers the job-status controller the {@code Location} header
     * points at.
     *
     * @param  store the resolved job store.
     * @return       the controller.
     */
    @Bean
    @ConditionalOnMissingBean
    public AsyncJobController asyncJobController(final AsyncJobStore store) {

        return new AsyncJobController(store);
    }

    /**
     * Registers the responder a generated async controller delegates to,
     * bound to the configured jobs path.
     *
     * @param  dispatcher the async dispatcher.
     * @param  store      the resolved job store.
     * @param  properties the resolved async properties.
     * @return            the responder.
     */
    @Bean
    @ConditionalOnMissingBean
    public AsyncOperationResponder asyncOperationResponder(
        final AsyncOperationDispatcher dispatcher, final AsyncJobStore store, final AsyncProperties properties) {

        return new AsyncOperationResponder(dispatcher, store, properties.resolvedJobsPath());
    }

    /**
     * Nested configuration registering the Redis-backed job store, loaded
     * only when Spring Data Redis is on the classpath and
     * {@code ultima-nexus.async.store = redis}.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(RedisConnectionFactory.class)
    @ConditionalOnProperty(prefix = AsyncProperties.PREFIX, name = "store", havingValue = "redis")
    public static class RedisAsyncJobStoreConfiguration {

        /**
         * Registers the Redis {@link RedisTemplate} used by the store,
         * serialising the value as JSON.
         *
         * @param  connectionFactory the Redis connection factory.
         * @return                   the configured template.
         */
        @Bean
        @ConditionalOnMissingBean(name = "asyncJobRedisTemplate")
        public RedisTemplate<String, AsyncJob> asyncJobRedisTemplate(final RedisConnectionFactory connectionFactory) {

            final RedisTemplate<String, AsyncJob> template = new RedisTemplate<>();
            template.setConnectionFactory(connectionFactory);
            template.setKeySerializer(new StringRedisSerializer());
            template.setValueSerializer(new JacksonJsonRedisSerializer<>(AsyncJob.class));
            template.afterPropertiesSet();
            return template;
        }

        /**
         * Registers the Redis-backed job store.
         *
         * @param  template   the Redis template.
         * @param  properties the resolved async properties.
         * @return            the Redis store.
         */
        @Bean
        @ConditionalOnMissingBean
        public AsyncJobStore asyncJobStore(
            final RedisTemplate<String, AsyncJob> template, final AsyncProperties properties) {

            return new RedisAsyncJobStore(template, properties.resolvedTtl());
        }
    }
}
