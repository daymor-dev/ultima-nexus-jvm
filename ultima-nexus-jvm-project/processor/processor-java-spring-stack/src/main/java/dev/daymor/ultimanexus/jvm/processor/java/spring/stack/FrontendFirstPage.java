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

import java.util.ArrayList;
import java.util.List;

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * Emits the query a generated frontend reads its first page of rows with, fetching the to-one relationships a row
 * shows.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FrontendFirstPage {

    private FrontendFirstPage() {

    }

    /**
     * Returns the call listing the rows through an in-process service, fetching the relationships a row shows.
     *
     * @param  metadata the entity read.
     * @param  field    the field holding the service.
     * @return          the list expression.
     */
    static CodeBlock listCall(final EntityMetadata metadata, final String field) {

        if (fetchedRelationships(metadata).isEmpty()) {

            return CodeBlock.of("$N.findAll()", field);
        }
        return CodeBlock.of("$N.findAll($T.empty(), $L).content()", field, FrontendClassNames.FILTER_REQUEST,
            query(metadata));
    }

    /**
     * Returns the query reading the first page of rows, fetching with them the to-one relationships a row shows.
     *
     * <p>
     * A row is rendered after the service returned it, outside the transaction that read it, so a related row left
     * lazy cannot be read for its label or its identifier. Asking the service to fetch it with the page is the
     * service's own way of answering that.
     * </p>
     *
     * @param  metadata the entity read.
     * @return          the {@code FindAllQuery} expression.
     */
    static CodeBlock query(final EntityMetadata metadata) {

        final CodeBlock page = CodeBlock.of("$T.ofPage($T.FIRST_PAGE, $T.DEFAULT_PAGE_CAP, false)",
            FrontendClassNames.PAGE_REQUEST, FrontendClassNames.PAGE_REQUEST, FrontendClassNames.LIST_READABLE);
        final List<CodeBlock> paths
            = fetchedRelationships(metadata).stream().map(path -> CodeBlock.of("$S", path)).toList();

        if (paths.isEmpty()) {

            return CodeBlock.of("$T.of($L, $T.unsorted())", FrontendClassNames.FIND_ALL_QUERY, page,
                FrontendClassNames.ORDER);
        }
        return CodeBlock.of("new $T<>($L, $T.unsorted(), $T.of($L))", FrontendClassNames.FIND_ALL_QUERY, page,
            FrontendClassNames.ORDER, FrontendClassNames.FETCH_PLAN, CodeBlock.join(paths, ", "));
    }

    // Only a JPA-kept entity reads related rows lazily; the other stores hold the key and have nothing to fetch.
    private static List<String> fetchedRelationships(final EntityMetadata metadata) {

        if (!metadata.adapterPlan().hasJpaOutput()) {

            return List.of();
        }
        final List<String> paths = new ArrayList<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            if (property.isRelationship() && property.relationship().isToOne()) {

                paths.add(property.fieldName());
            }
        }
        return paths;
    }
}
