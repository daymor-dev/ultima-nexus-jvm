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

package dev.daymor.ultimanexus.jvm.processor.java.spring.application;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits the gateway route locator for an application declaring
 * {@code @GenerateGateway}, independently of the input language.
 *
 * <p>
 * Both compiler front ends drive this: the Java processor and the Kotlin
 * symbol processor each discover the annotated declaration their own way and
 * then hand it here, so the rejection rules and the emitted locator are
 * identical whichever language the application is written in.
 * </p>
 *
 * {@snippet :
 *
 * GatewayEmitter.emit(applicationType, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    GatewayRouteReader
 * @since  0.9.0
 */
public final class GatewayEmitter {

    /** Fully-qualified name of the full-application annotation this one excludes. */
    private static final String GENERATE_APPLICATION_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateApplication";

    /** Suffix of the generated route-locator class. */
    private static final String ROUTES_SUFFIX = "Routes";

    private GatewayEmitter() {

        // Not instantiable
    }

    /**
     * Emits the route locator for the annotated application.
     *
     * <p>
     * Nothing is written when the declaration is rejected or declares no
     * usable route; the diagnostic explaining why is reported through the
     * environment.
     * </p>
     *
     * @param applicationType the annotated application class.
     * @param environment     the host compiler services.
     */
    @SuppressWarnings("PMD.GuardLogStatement")
    public static void emit(final SourceType applicationType, final SourceEnvironment environment) {

        if (applicationType.annotation(GENERATE_APPLICATION_FQN).isPresent()) {

            environment.error(
                "'"
                    + applicationType.simpleName()
                    + "' declares both @GenerateGateway and @GenerateApplication. A gateway forwards requests "
                    + "to other services and serves no entities of its own, so an application is one or the "
                    + "other. Move the entities to the service they belong to, or drop @GenerateGateway.",
                applicationType);
            return;
        }
        final List<GatewayRoute> routes = GatewayRouteReader.read(applicationType, environment);

        if (routes.isEmpty()) {

            return;
        }
        final String className = applicationType.simpleName() + ROUTES_SUFFIX;
        environment.output()
            .write(new GatewayRouteGenerator(applicationType.packageName(), className, routes).generate(),
                applicationType);
    }
}
