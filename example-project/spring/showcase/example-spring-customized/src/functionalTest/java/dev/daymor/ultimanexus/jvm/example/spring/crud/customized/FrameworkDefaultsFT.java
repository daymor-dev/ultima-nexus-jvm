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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.Environment;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional coverage of the framework's zero-config defaults: every
 * opinionated Spring/infrastructure default is shipped as code by the
 * starter, so a generated application gets a production-grade runtime
 * from an {@code application.properties} that sets none of them — and
 * any value the application does supply still wins.
 *
 * <p>
 * This example's {@code application.properties} deliberately omits
 * {@code spring.threads.virtual.enabled}, {@code server.http2.enabled},
 * and {@code spring.jpa.open-in-view}. The nested
 * {@link DefaultsAppliedTest} boots the real application and asserts the
 * framework's code-shipped defaults are in effect; {@link OverrideWinsTest}
 * boots it with an explicit override and asserts the user value wins,
 * proving the low-precedence contribution never overrides an application
 * choice.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrameworkDefaultsFT {

    /** The virtual-threads property the runtime defaults contributor ships. */
    private static final String VIRTUAL_THREADS = "spring.threads.virtual.enabled";

    /** The HTTP/2 property the runtime defaults contributor ships. */
    private static final String HTTP2 = "server.http2.enabled";

    /** The Open-Session-In-View property the JPA-runtime defaults contributor ships. */
    private static final String OPEN_IN_VIEW = "spring.jpa.open-in-view";

    /**
     * Boots the application with no override and asserts the
     * framework-shipped defaults are resolved.
     */
    @Nested
    @SpringBootTest
    @Import(PostgresContainerTestConfig.class)
    @ActiveProfiles("test")
    class DefaultsAppliedTest {

        /** The resolved application environment. */
        @Autowired
        private Environment environment;

        @Test
        void shouldApplyFrameworkShippedDefaultsWhenApplicationSetsNone() {

            assertThat(environment.getProperty(VIRTUAL_THREADS, Boolean.class)).as("virtual threads default").isTrue();
            assertThat(environment.getProperty(HTTP2, Boolean.class)).as("cleartext server stays on HTTP/1.1").isNull();
            assertThat(environment.getProperty(OPEN_IN_VIEW, Boolean.class)).as("open-in-view default").isFalse();
        }
    }

    /**
     * Boots the application with an explicit override and asserts the
     * application value wins over the low-precedence framework default.
     */
    @Nested
    @SpringBootTest(properties = VIRTUAL_THREADS + "=false")
    @Import(PostgresContainerTestConfig.class)
    @ActiveProfiles("test")
    class OverrideWinsTest {

        /** The resolved application environment. */
        @Autowired
        private Environment environment;

        @Test
        void shouldYieldToAnApplicationOverride() {

            assertThat(environment.getProperty(VIRTUAL_THREADS, Boolean.class))
                .as("application override must win over the framework default")
                .isFalse();
        }
    }
}
