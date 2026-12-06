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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RequiredParents;

/**
 * Builds the seed expressions a generated functional test writes.
 *
 * <p>
 * A jOOQ-persisted entity's output port speaks the domain model while
 * the test-data builder produces the entity, so the seed crosses the
 * same entity mapper the adapter uses.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock seed = SeedExpression.argument(builderType, "Track", true);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SeedExpression {

    /** The autowired entity-mapper field a jOOQ-seeded test maps its seed through. */
    private static final String SEED_MAPPER_FIELD = "seedEntityMapper";

    /** Call to the entity's test-data builder factory. */
    private static final String BUILDER_CALL = "$T.a$L()";

    private SeedExpression() {

        // Not instantiable
    }

    /**
     * Wraps a seed expression in the entity mapper when the store's
     * port speaks the domain model rather than the entity the
     * test-data builder produces.
     *
     * @param  seed    the seed expression.
     * @param  mapSeed whether the seed has to cross the mapper.
     * @return         the seed expression the port accepts.
     */
    static CodeBlock mapIfNeeded(final CodeBlock seed, final boolean mapSeed) {

        if (mapSeed) {

            return CodeBlock.of("$N.toDomain($L)", SEED_MAPPER_FIELD, seed);
        }
        return seed;
    }

    /**
     * Gives an unsaved sample the stored parents its required references must
     * point at, when the entity has any; returns the sample unchanged
     * otherwise.
     *
     * @param  seed        the sample expression.
     * @param  builderType the entity's test-data builder.
     * @param  metadata    the entity metadata.
     * @return             the sample, referencing stored parents where it must.
     */
    static
        CodeBlock withStoredParents(final CodeBlock seed, final ClassName builderType, final EntityMetadata metadata) {

        if (!RequiredParents.apply(metadata)) {

            return seed;
        }
        return CodeBlock.of("$T.withStoredParents(emf, $L)", builderType, seed);
    }

    /**
     * Builds the argument the seed {@code save} call takes — the
     * builder's entity, mapped to the domain model when the port
     * requires it.
     *
     * @param  builderType the test-data builder type.
     * @param  simpleName  the entity simple name.
     * @param  mapSeed     whether the seed has to cross the mapper.
     * @return             the seed argument expression.
     */
    static CodeBlock argument(final ClassName builderType, final String simpleName, final boolean mapSeed) {

        return mapIfNeeded(CodeBlock.of(BUILDER_CALL, builderType, simpleName), mapSeed);
    }
}
