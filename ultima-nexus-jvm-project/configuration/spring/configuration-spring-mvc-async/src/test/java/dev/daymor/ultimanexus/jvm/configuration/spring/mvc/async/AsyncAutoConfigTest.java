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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.AsyncJobController;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.AsyncJobStore;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.AsyncOperationDispatcher;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.async.InMemoryAsyncJobStore;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link AsyncAutoConfig} verifying the default in-memory
 * store, dispatcher, and controller are registered, and that the runtime
 * can be disabled by property.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AsyncAutoConfigTest {

    /** The runner loading the async auto-configuration in isolation. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(AsyncAutoConfig.class));

    @Test
    void shouldRegisterInMemoryRuntimeByDefault() {

        runner.run(context -> {

            assertThat(context).hasSingleBean(AsyncJobStore.class);
            assertThat(context).getBean(AsyncJobStore.class).isInstanceOf(InMemoryAsyncJobStore.class);
            assertThat(context).hasSingleBean(AsyncOperationDispatcher.class);
            assertThat(context).hasSingleBean(AsyncJobController.class);
        });
    }

    @Test
    void shouldRegisterNothingWhenDisabled() {

        runner.withPropertyValues("ultima-nexus.async.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(AsyncJobStore.class));
    }
}
