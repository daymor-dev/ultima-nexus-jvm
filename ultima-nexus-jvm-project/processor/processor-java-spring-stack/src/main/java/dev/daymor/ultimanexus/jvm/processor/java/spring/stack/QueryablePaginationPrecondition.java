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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.Set;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAttributeReader;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Refuses a {@code @Queryable(pagination = ...)} mode the generated stack does not know.
 *
 * <p>
 * The attribute is a string so a mode can be named without an annotation change, which also lets a typo
 * through: an unknown mode would compile and page by offset with nothing pointing at the misspelt value.
 * </p>
 *
 * {@snippet :
 *
 * boolean ok = QueryablePaginationPrecondition.check(type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// The diagnostic goes through the environment; PMD reads the error(..) call as an unguarded logger call.
@SuppressWarnings("PMD.GuardLogStatement")
final class QueryablePaginationPrecondition {

    /** The Queryable annotation FQN. */
    private static final String QUERYABLE_ANNOTATION = "dev.daymor.ultimanexus.jvm.annotation.Queryable";

    /** The {@code @Queryable#pagination} attribute name. */
    private static final String PAGINATION_ATTR = "pagination";

    /** The pagination modes the stack generates. */
    private static final Set<String> SUPPORTED = Set.of("OFFSET", "CURSOR");

    private QueryablePaginationPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that the declared pagination mode, if any, is one the stack generates.
     *
     * @param  type        the entity declaration, diagnostics are anchored on it.
     * @param  environment the environment diagnostics are reported through.
     * @return             {@code true} when no mode or a supported one is declared.
     */
    static boolean check(final SourceType type, final SourceEnvironment environment) {

        final String mode = SourceAttributeReader.readStringAttribute(type, QUERYABLE_ANNOTATION, PAGINATION_ATTR);

        if (mode.isEmpty() || SUPPORTED.contains(mode)) {

            return true;
        }
        environment.error("@Queryable(pagination = \""
            + mode
            + "\"): unknown pagination mode. Supported values: \"OFFSET\", \"CURSOR\".", type);
        return false;
    }
}
