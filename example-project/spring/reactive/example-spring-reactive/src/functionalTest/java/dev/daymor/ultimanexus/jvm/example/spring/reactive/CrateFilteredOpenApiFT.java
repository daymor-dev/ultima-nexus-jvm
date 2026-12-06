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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The generated OpenAPI document of the reactive predicate-driven writes on {@link Crate}: the aggregate
 * {@code BulkResult} on success, the problem detail of the unfiltered-write policy and affected-row cap
 * refusals ({@code 422}), and the {@code Prefer} header, on the three methods of the collection route.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CrateFilteredOpenApiFT extends AbstractVoucherBulkFt {

    /** The document path. */
    private static final String API_DOCS = "/v3/api-docs";

    /** The collection route, where every filtered write lives. */
    private static final String ROUTE = "$.paths['/api/crates']";

    /** The path from a response to the schema it references. */
    private static final String SCHEMA_REF = ".content.*.schema.$ref";

    /** The bulk-result schema name. */
    private static final String BULK_RESULT = "BulkResult";

    /** The problem-detail schema name. */
    private static final String PROBLEM_DETAIL = "ProblemDetail";

    /** The methods of the filtered writes. */
    private static final String[] METHODS = {
        "put", "patch", "delete"
    };

    @Test
    void shouldDocumentTheBulkResultAnd422ForEveryFilteredWrite() {

        for (final String method: METHODS) {

            final String responses = ROUTE + "." + method + ".responses";
            client().get()
                .uri(API_DOCS)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(responses + "['200']" + SCHEMA_REF)
                .value(ref -> assertThat(ref.toString()).contains(BULK_RESULT))
                .jsonPath(responses + "['207']" + SCHEMA_REF)
                .value(ref -> assertThat(ref.toString()).contains(BULK_RESULT))
                .jsonPath(responses + "['422']" + SCHEMA_REF)
                .value(ref -> assertThat(ref.toString()).contains(PROBLEM_DETAIL));
        }
    }

    @Test
    void shouldDocumentThePreferHeaderOnEveryFilteredWrite() {

        for (final String method: METHODS) {

            client().get()
                .uri(API_DOCS)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath(ROUTE + "." + method + ".parameters[?(@.name=='Prefer')].in")
                .isEqualTo("header");
        }
    }
}
