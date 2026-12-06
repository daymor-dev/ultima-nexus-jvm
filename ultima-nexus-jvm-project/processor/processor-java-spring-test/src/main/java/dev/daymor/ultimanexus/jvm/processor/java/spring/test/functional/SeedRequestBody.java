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

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.UniqueSeedFields;

/**
 * The request body a seed iteration posts.
 *
 * <p>
 * A seed loop posts one body {@code count} times. On an entity with a unique
 * field that can only succeed once — the first insert takes the value and every
 * later one violates the constraint, so the seeded collection is one row and
 * every pagination assertion built on it fails, reporting a paging fault where
 * the cause is the fixture.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class SeedRequestBody {

    /** The constant body, used when nothing needs varying. */
    private static final String CONSTANT_BODY = "getValidInputJson()";

    private SeedRequestBody() {

        // Not instantiable
    }

    /**
     * The body expression for one seed iteration.
     *
     * @param  metadata      the entity metadata.
     * @param  indexVariable the loop variable the value is varied by.
     * @return               the body expression.
     */
    static CodeBlock of(final EntityMetadata metadata, final String indexVariable) {

        if (UniqueSeedFields.of(metadata).isEmpty()) {

            return CodeBlock.of(CONSTANT_BODY);
        }
        // Each varied value is the field's sample followed by the row index, rather than the index alone: the
        // sample is what satisfies the field's own constraints, and a bare ordinal would trade a uniqueness failure
        // for a validation one.
        return OwnedParentAccessMethods.named(metadata, SeedRows.body(metadata, indexVariable));
    }
}
