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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.Optional;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the REST path a stack entity's endpoints are mapped under.
 *
 * <p>
 * The path can be declared in three places: on {@code @GenerateStack} itself,
 * on {@code @ExposeRest} ({@code @ExposeRest("/catalogue")}), or on a bundling
 * annotation that carries the trigger — {@code @CrudApi},
 * {@code @ReadOnlyApi}, {@code @SecuredCrudApi} — which declares a
 * {@code path} member of its own because the {@code @GenerateStack} it carries
 * is fixed in the bundle's declaration. A path written on
 * {@code @GenerateStack} wins, then one written on {@code @ExposeRest}, then
 * one written on a bundle, and a type declaring none gets the path derived
 * from its name. Every generator that
 * needs the path — the stack, every URL pointing at the entity from a related
 * one, and the suites testing both — resolves it here, so the generated
 * endpoints, links and tests never disagree.
 * </p>
 *
 * {@snippet :
 *
 * String path = RestPathResolver.resolve(type, "Company"); // "/companies" unless one is declared
 * }
 *
 * @author Malcolm Rozé
 * @see    SourceTriggerBundles
 * @since  0.9.0
 */
public final class RestPathResolver {

    /** The stack trigger carrying the path member. */
    private static final String STACK_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.GenerateStack";

    /** The member declaring the path, on the trigger and on every bundle alike. */
    private static final String PATH_MEMBER = "path";

    /** The REST transport marker, whose value is the path in its shorthand form. */
    private static final String EXPOSE_REST_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.ExposeRest";

    /** The member {@code @ExposeRest} declares the path in. */
    private static final String VALUE_MEMBER = "value";

    private RestPathResolver() {

        // Not instantiable
    }

    /**
     * Returns the REST path the declaration's endpoints are mapped under.
     *
     * @param  type       the stack entity's declaration
     * @param  simpleName the entity's simple name, the derived path's source
     * @return            the declared path, or the one derived from the name
     */
    public static String resolve(final SourceType type, final String simpleName) {

        return declared(type).orElseGet(() -> NamingConventions.toRestPath(simpleName));
    }

    /**
     * Returns the REST path the declaration declares, on {@code @GenerateStack},
     * on {@code @ExposeRest} or on a bundle carrying the trigger.
     *
     * {@snippet :
     *
     * Optional<String> path = RestPathResolver.declared(type); // "/catalogue" for @CrudApi(path = "/catalogue")
     * }
     *
     * @param  type the stack entity's declaration
     * @return      the declared path, or empty when none is declared
     */
    public static Optional<String> declared(final SourceType type) {

        return type.annotation(STACK_ANNOTATION)
            .flatMap(RestPathResolver::pathOf)
            .or(() -> type.annotation(EXPOSE_REST_ANNOTATION).flatMap(RestPathResolver::exposedPathOf))
            .or(() -> SourceTriggerBundles.bundlesOn(type, STACK_ANNOTATION)
                .stream()
                .map(RestPathResolver::pathOf)
                .flatMap(Optional::stream)
                .findFirst());
    }

    private static Optional<String> pathOf(final SourceAnnotation annotation) {

        return nonEmpty(annotation, PATH_MEMBER);
    }

    private static Optional<String> exposedPathOf(final SourceAnnotation annotation) {

        return nonEmpty(annotation, VALUE_MEMBER);
    }

    private static Optional<String> nonEmpty(final SourceAnnotation annotation, final String member) {

        return annotation.stringValue(member).filter(path -> !path.isEmpty());
    }
}
