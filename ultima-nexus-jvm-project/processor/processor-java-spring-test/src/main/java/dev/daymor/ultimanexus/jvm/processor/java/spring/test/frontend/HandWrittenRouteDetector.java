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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.frontend;

import java.util.List;

import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Reports whether the application hand-writes a Vaadin route that claims a
 * generated view's path.
 *
 * <p>
 * A generated view carries {@code @Route(registerAtStartup = false)} so that an
 * application view declaring the same path transparently replaces it — the
 * documented frontend escape hatch. When that happens the generated view is never
 * registered and so is unreachable, and a render test navigating to it would assert
 * against a page the running application does not serve. Detecting the override at
 * generation time lets the render test skip exactly the view the application took
 * over while still covering the ones it did not.
 * </p>
 *
 * {@snippet :
 *
 * boolean overridden = HandWrittenRouteDetector.claimsRoute(roundTypes, "notes");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class HandWrittenRouteDetector {

    /** The Vaadin route annotation an application view declares. */
    private static final String ROUTE_ANNOTATION_FQN = "com.vaadin.flow.router.Route";

    /** The annotation member holding the route path. */
    private static final String VALUE_MEMBER = "value";

    /** The annotation member deciding whether the startup scan registers the view. */
    private static final String REGISTER_AT_STARTUP_MEMBER = "registerAtStartup";

    private HandWrittenRouteDetector() {

        // Not instantiable
    }

    /**
     * Returns whether any application type claims the given route path at startup.
     *
     * @param  roundTypes the application types of the current processing round
     * @param  route      the generated route path, with no leading slash
     * @return            whether an application view already claims that path
     */
    public static boolean claimsRoute(final List<? extends SourceType> roundTypes, final String route) {

        for (final SourceType type: roundTypes) {

            if (claimsRoute(type, route)) {

                return true;
            }
        }
        return false;
    }

    private static boolean claimsRoute(final SourceType type, final String route) {

        return type.annotation(ROUTE_ANNOTATION_FQN)
            .filter(HandWrittenRouteDetector::registersAtStartup)
            .filter(annotation -> route.equals(annotation.stringValue(VALUE_MEMBER).orElse("")))
            .isPresent();
    }

    private static boolean registersAtStartup(final SourceAnnotation annotation) {

        // Absent means the Vaadin default of true, so only an explicit false opts the route out.
        return annotation.booleanValue(REGISTER_AT_STARTUP_MEMBER).orElse(Boolean.TRUE);
    }
}
