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

/**
 * Hands out the rows of one seed in order, each with an index of its own.
 *
 * <p>
 * A seed that stores rows of several entities in one go (an owner and the
 * targets it links, for instance) cannot tell whether two of those entities are
 * one: a self-referencing relationship makes the owner and the target the same
 * table. Numbering every row of the seed from one sequence keeps every row
 * distinct whichever entities turn out to be the same.
 * </p>
 *
 * {@snippet :
 *
 * SeedSequence rows = new SeedSequence();
 * method.addStatement("final var owner = $L", rows.next(ownerBuilder, "Owner"));
 * method.addStatement("final var target = $L", rows.next(targetBuilder, "Target"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SeedSequence {

    /** The index the next row takes. */
    private int upcoming;

    /**
     * The builder expression of the next row of the seed.
     *
     * @param  builderType the row's test-data builder.
     * @param  simpleName  the row entity's simple name.
     * @return             the {@code a<Entity>(index)} expression.
     */
    CodeBlock next(final ClassName builderType, final String simpleName) {

        final CodeBlock row = SeedRows.entity(builderType, simpleName, upcoming);
        upcoming++;
        return row;
    }
}
