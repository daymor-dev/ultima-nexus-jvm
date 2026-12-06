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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.Locale;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;

/**
 * Resolves the {@link ActionEndpoint} customisation for an action from
 * its {@code @Action} attributes, applying the shape-derived defaults.
 *
 * <p>
 * Separated from {@link SourceActionResolver} so the resolver stays focused on
 * candidate selection and shape classification while this helper owns the
 * endpoint knobs: kebab-case path derivation, shape-derived HTTP method,
 * the async response mode, and the bulk persistence strategy.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ActionEndpointResolver {

    /** Default HTTP method for shapes that POST. */
    private static final String POST = "POST";

    /** Default HTTP method for the read-only query shape. */
    private static final String GET = "GET";

    /** The HTTP methods an action endpoint can be declared with. */
    static final Set<String> SUPPORTED_METHODS = Set.of(GET, POST, "PUT", "PATCH", "DELETE");

    /** The async {@code POLL} mode — 202 plus a pollable job resource. */
    private static final String POLL = "POLL";

    /** The default bulk persistence strategy. */
    private static final String AUTO = "AUTO";

    private ActionEndpointResolver() {

        // Not instantiable
    }

    /**
     * Resolves the endpoint customisation for an action.
     *
     * @param  reader     the action's {@code @Action} reader.
     * @param  methodName the action method name.
     * @param  shape      the classified action shape.
     * @return            the resolved endpoint.
     */
    static ActionEndpoint resolve(final ActionAttributes reader, final String methodName, final ActionShape shape) {

        return new ActionEndpoint(resolvedPath(reader, methodName), resolvedMethod(reader, shape),
            reader.string("summary"), reader.stringArray("roles"), reader.bool("idempotent"), resolvedAsyncMode(reader),
            resolvedBulkStrategy(reader));
    }

    private static String resolvedPath(final ActionAttributes reader, final String methodName) {

        final String path = reader.string("path");

        if (path.isEmpty()) {

            return NamingConventions.toKebabCase(methodName);
        }
        return path;
    }

    private static String resolvedMethod(final ActionAttributes reader, final ActionShape shape) {

        final String httpMethod = reader.string("method");

        if (httpMethod.isEmpty()) {

            return defaultHttpMethod(shape);
        }
        return httpMethod.toUpperCase(Locale.ROOT);
    }

    private static String resolvedAsyncMode(final ActionAttributes reader) {

        if (!reader.bool("async")) {

            return "";
        }
        final String mode = reader.string("asyncMode");

        if (mode.isEmpty()) {

            return POLL;
        }
        return mode;
    }

    private static String resolvedBulkStrategy(final ActionAttributes reader) {

        final String strategy = reader.string("bulkStrategy");

        if (strategy.isEmpty()) {

            return AUTO;
        }
        return strategy;
    }

    private static String defaultHttpMethod(final ActionShape shape) {

        if (shape == ActionShape.QUERY) {

            return GET;
        }
        return POST;
    }
}
