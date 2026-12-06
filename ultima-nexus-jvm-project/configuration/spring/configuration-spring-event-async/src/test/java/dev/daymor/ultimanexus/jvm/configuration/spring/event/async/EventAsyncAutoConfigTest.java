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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.core.task.SimpleAsyncTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Boot-context test proving the async-event auto-config registers the
 * dedicated executor under the expected bean name, defaults to virtual
 * threads, falls back to a bounded pool, and is omitted when disabled.
 *
 * @author Malcolm Rozé
 */
class EventAsyncAutoConfigTest {

    /** Property toggling the bounded-pool fallback. */
    private static final String VIRTUAL_THREADS_OFF = "ultima-nexus.events.async.virtual-threads=false";

    /** Boot-context runner pre-loaded with the async-event auto-config. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(EventAsyncAutoConfig.class));

    @Test
    void shouldRegisterVirtualThreadEventExecutorByDefault() {

        runner.run(context -> {

            assertThat(context).hasBean(EventAsyncAutoConfig.EVENT_EXECUTOR_BEAN);
            assertThat(context.getBean(EventAsyncAutoConfig.EVENT_EXECUTOR_BEAN))
                .isInstanceOf(SimpleAsyncTaskExecutor.class);
        });
    }

    @Test
    void shouldBindDefaultThreadNamePrefixWhenUnset() {

        runner.run(context -> assertThat(context.getBean(EventAsyncProperties.class).threadNamePrefix())
            .isEqualTo(EventAsyncProperties.DEFAULT_THREAD_NAME_PREFIX));
    }

    @Test
    void shouldUseBoundedPoolWhenVirtualThreadsDisabled() {

        runner.withPropertyValues(VIRTUAL_THREADS_OFF)
            .run(context -> assertThat(context.getBean(EventAsyncAutoConfig.EVENT_EXECUTOR_BEAN))
                .isInstanceOf(ThreadPoolTaskExecutor.class));
    }

    @Test
    void shouldOmitExecutorWhenDisabled() {

        runner.withPropertyValues("ultima-nexus.events.async.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(AsyncTaskExecutor.class));
    }

    @Test
    void shouldBackOffWhenApplicationDeclaresOwnEventExecutor() {

        runner.withPropertyValues(VIRTUAL_THREADS_OFF)
            .withBean(EventAsyncAutoConfig.EVENT_EXECUTOR_BEAN, AsyncTaskExecutor.class, SimpleAsyncTaskExecutor::new)
            .run(context -> assertThat(context.getBean(EventAsyncAutoConfig.EVENT_EXECUTOR_BEAN))
                .isInstanceOf(SimpleAsyncTaskExecutor.class));
    }
}
