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

package dev.daymor.ultimanexus.jvm.configuration.spring.event.async;

import java.util.ArrayList;
import java.util.List;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.core.task.TaskDecorator;
import org.springframework.core.task.support.CompositeTaskDecorator;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.event.async.EventMdcTaskDecorator;

/**
 * Spring Boot auto-configuration that registers the dedicated
 * asynchronous domain-event executor.
 *
 * <p>
 * When an entity carries {@code @Events(async = true)}, the framework
 * documents the off-thread delivery pattern: a listener additionally
 * annotated {@code @Async("ultimaNexusEventExecutor")} runs after the
 * write commits without holding the request thread. This
 * auto-configuration supplies the named {@code ultimaNexusEventExecutor}
 * bean that pattern references, with the request's SLF4J MDC
 * propagated onto the executor thread by the
 * {@link EventMdcTaskDecorator}. The executor is backed by virtual
 * threads by default; setting
 * {@code ultima-nexus.events.async.virtual-threads=false} falls back to
 * a bounded {@link ThreadPoolTaskExecutor} for explicit back-pressure.
 * The whole executor is omitted when
 * {@code ultima-nexus.events.async.enabled=false}.
 * </p>
 *
 * <p>
 * {@link EnableAsync} switches on Spring's {@code @Async} support so an
 * annotated listener is dispatched rather than run inline. The executor
 * bean is conditional on the absence of an application-supplied bean of
 * the same name, so an application that needs a bespoke executor can
 * declare its own {@code ultimaNexusEventExecutor} and take over.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    EventAsyncProperties
 * @see    EventMdcTaskDecorator
 * @since  0.9.0
 */
@AutoConfiguration
@EnableAsync
@EnableConfigurationProperties(EventAsyncProperties.class)
@ConditionalOnProperty(
    prefix = "ultima-nexus.events.async",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class EventAsyncAutoConfig {

    /** The bean name off-thread listeners reference as the async qualifier. */
    public static final String EVENT_EXECUTOR_BEAN = "ultimaNexusEventExecutor";

    /**
     * Registers the MDC-propagating decorator that keeps the request's
     * correlation id, user, and tenant id visible to logs and
     * observations emitted on an event-listener thread.
     *
     * @return the MDC task decorator.
     */
    @Bean
    @ConditionalOnMissingBean
    public EventMdcTaskDecorator eventMdcTaskDecorator() {

        return new EventMdcTaskDecorator();
    }

    /**
     * Registers the dedicated event executor — virtual-thread-backed by
     * default, or a bounded thread pool when virtual threads are
     * disabled — with every framework-contributed {@link TaskDecorator}
     * (the MDC decorator always, plus the tenant decorator when the
     * tenancy runtime is active) composed onto its threads.
     *
     * @param  properties     the bound async-delivery configuration.
     * @param  taskDecorators every framework {@link TaskDecorator} bean
     *                        to compose onto the executor threads.
     * @return                the executor off-thread event listeners run
     *                        on.
     */
    @Bean(name = EVENT_EXECUTOR_BEAN)
    @ConditionalOnMissingBean(name = EVENT_EXECUTOR_BEAN)
    public AsyncTaskExecutor ultimaNexusEventExecutor(
        final EventAsyncProperties properties, final ObjectProvider<TaskDecorator> taskDecorators) {

        final TaskDecorator decorator = composeDecorators(taskDecorators);

        if (properties.virtualThreads()) {

            final SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor(properties.threadNamePrefix());
            executor.setVirtualThreads(true);
            executor.setTaskDecorator(decorator);
            return executor;
        }

        return boundedPoolExecutor(properties, decorator);
    }

    private static TaskDecorator composeDecorators(final ObjectProvider<TaskDecorator> taskDecorators) {

        final List<TaskDecorator> decorators = new ArrayList<>();
        taskDecorators.orderedStream().forEach(decorators::add);
        return new CompositeTaskDecorator(decorators);
    }

    private static
        AsyncTaskExecutor boundedPoolExecutor(final EventAsyncProperties properties, final TaskDecorator decorator) {

        final EventAsyncProperties.Pool pool = properties.pool();
        final ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setThreadNamePrefix(properties.threadNamePrefix());
        executor.setCorePoolSize(pool.coreSize());
        executor.setMaxPoolSize(pool.maxSize());
        executor.setQueueCapacity(pool.queueCapacity());
        executor.setTaskDecorator(decorator);
        executor.initialize();
        return executor;
    }
}
