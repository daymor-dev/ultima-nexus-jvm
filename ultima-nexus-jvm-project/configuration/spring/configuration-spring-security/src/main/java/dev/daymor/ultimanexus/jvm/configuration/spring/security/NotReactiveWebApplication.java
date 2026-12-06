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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.core.type.AnnotatedTypeMetadata;

/**
 * Matches every application except a reactive web one.
 *
 * <p>
 * The thread-local security accessor is correct on a servlet application and on a
 * plain one — a batch job or a CLI reads the same holder — and wrong only where
 * the security context lives on the Reactor context instead. Spring Boot's own
 * conditions can say "servlet" or "not web", but not "anything but reactive", and
 * expressing the exclusion as two beans would let a third application type fall
 * through the gap and silently get no accessor at all.
 * </p>
 *
 * <p>
 * Asked of the context's own type rather than of the classpath: WebFlux on the
 * classpath does not make an application reactive, and a servlet application that
 * merely uses {@code WebClient} must keep the thread-local accessor.
 * </p>
 *
 * {@snippet :
 * // Declaration
 * @Conditional(NotReactiveWebApplication.class)
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveSecurityAutoConfig
 * @since  0.9.0
 */
class NotReactiveWebApplication implements Condition {

    /** The context type a reactive web application is started with. */
    private static final String REACTIVE_CONTEXT
        = "org.springframework.boot.web.context.reactive.ReactiveWebApplicationContext";

    @Override
    public boolean matches(final ConditionContext context, final AnnotatedTypeMetadata metadata) {

        final ClassLoader classLoader = context.getClassLoader();

        if (classLoader == null) {

            return true;
        }

        try {

            return !Class.forName(REACTIVE_CONTEXT, false, classLoader).isInstance(context.getResourceLoader());
        } catch (final ClassNotFoundException reactiveAbsent) {

            return true;
        }
    }
}
