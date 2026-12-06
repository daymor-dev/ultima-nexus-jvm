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

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reads the routes declared by {@code @GenerateGateway} off an application
 * class.
 *
 * <p>
 * Resolution is vendor-neutral: it reads the declaration through the
 * language-neutral source model and produces plain {@link GatewayRoute}
 * values, so nothing here depends on the input language or on the gateway
 * library the routes are ultimately emitted for.
 * </p>
 *
 * {@snippet :
 *
 * List<GatewayRoute> routes = GatewayRouteReader.read(applicationType, environment);
 * }
 *
 * @author Malcolm Rozé
 * @see    GatewayRoute
 * @since  0.9.0
 */
public final class GatewayRouteReader {

    /** Fully-qualified name of the gateway annotation. */
    public static final String GENERATE_GATEWAY_FQN = "dev.daymor.ultimanexus.jvm.annotation.GenerateGateway";

    /** Prefix shared by this reader's diagnostics. */
    private static final String PREFIX = "@GenerateGateway on '";

    /** The annotation member holding the routes. */
    private static final String VALUE = "value";

    /** The default number of leading segments stripped when the route does not say. */
    private static final int DEFAULT_STRIP_PREFIX = 1;

    private GatewayRouteReader() {

        // Not instantiable
    }

    /**
     * Reads the gateway routes declared on the application class.
     *
     * @param  applicationType the annotated application class.
     * @param  environment     the host compiler services diagnostics are
     *                         reported through.
     * @return                 the declared routes, empty when the class
     *                         carries no usable gateway declaration.
     */
    @SuppressWarnings("PMD.GuardLogStatement")
    public static List<GatewayRoute> read(final SourceType applicationType, final SourceEnvironment environment) {

        final Optional<SourceAnnotation> gateway = applicationType.annotation(GENERATE_GATEWAY_FQN);

        if (gateway.isEmpty()) {

            return List.of();
        }
        final List<GatewayRoute> routes = new ArrayList<>();

        for (final SourceAnnotation declared: gateway.get().annotationArrayValue(VALUE)) {

            final GatewayRoute route = readRoute(declared);

            if (route.path().isEmpty() || route.service().isEmpty()) {

                environment.error(PREFIX
                    + applicationType.simpleName()
                    + "' declares a route with no path or no service. Every route must name both the incoming "
                    + "path pattern and the logical service it forwards to.", applicationType);
                continue;
            }
            routes.add(route);
        }

        if (routes.isEmpty()) {

            environment.error(
                PREFIX
                    + applicationType.simpleName()
                    + "' declares no route, so the gateway would forward nothing. Declare at least one @Route.",
                applicationType);
        }
        return routes;
    }

    private static GatewayRoute readRoute(final SourceAnnotation annotation) {

        return new GatewayRoute(annotation.stringValue("path").orElse(""), annotation.stringValue("service").orElse(""),
            annotation.intValue("stripPrefix").orElse(DEFAULT_STRIP_PREFIX));
    }
}
