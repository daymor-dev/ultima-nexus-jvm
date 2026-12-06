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
 * Proves the reactive bulk routes are documented in the generated OpenAPI document the way the blocking ones are:
 * a {@code 200} and a {@code 207} that carry the bulk result schema, the refusals as problem details, and the
 * {@code Prefer} header a bulk request takes.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VoucherBulkOpenApiFT extends AbstractVoucherBulkFt {

    /** The document springdoc serves. */
    private static final String API_DOCS = "/v3/api-docs";

    /** The JSON path of the bulk create's responses. */
    private static final String SAVE_RESPONSES = "$.paths['/api/vouchers/bulk'].post.responses";

    /** The JSON path of the schema reference under a response's content. */
    private static final String SCHEMA_REF = ".content.*.schema.$ref";

    /** The schema every successful bulk answer carries. */
    private static final String BULK_RESULT = "BulkResult";

    /** The schema every refusal carries. */
    private static final String PROBLEM_DETAIL = "ProblemDetail";

    /** Where the {@code Prefer} parameter sits. */
    private static final String HEADER = "header";

    @Test
    void shouldDocumentTheBulkCreateWithTheBulkResultOnSuccessAndOnPartialSuccess() {

        client().get()
            .uri(API_DOCS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(SAVE_RESPONSES + "['200']" + SCHEMA_REF)
            .value(ref -> assertThat(ref.toString()).contains(BULK_RESULT))
            .jsonPath(SAVE_RESPONSES + "['207']" + SCHEMA_REF)
            .value(ref -> assertThat(ref.toString()).contains(BULK_RESULT))
            .jsonPath(SAVE_RESPONSES + "['400']" + SCHEMA_REF)
            .value(ref -> assertThat(ref.toString()).contains(PROBLEM_DETAIL));
    }

    @Test
    void shouldDocumentThePreferHeaderOnEveryBulkRoute() {

        client().get()
            .uri(API_DOCS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.paths['/api/vouchers/bulk'].post.parameters[?(@.name=='Prefer')].in")
            .isEqualTo(HEADER)
            .jsonPath("$.paths['/api/vouchers/bulk'].put.parameters[?(@.name=='Prefer')].in")
            .isEqualTo(HEADER)
            .jsonPath("$.paths['/api/vouchers/bulk'].patch.parameters[?(@.name=='Prefer')].in")
            .isEqualTo(HEADER)
            .jsonPath("$.paths['/api/vouchers/bulk'].delete.parameters[?(@.name=='Prefer')].in")
            .isEqualTo(HEADER);
    }

    @Test
    void shouldDocumentTheBulkResultOnTheReplacePatchAndDeleteRoutes() {

        client().get()
            .uri(API_DOCS)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath("$.paths['/api/vouchers/bulk'].put.responses['207']" + SCHEMA_REF)
            .value(ref -> assertThat(ref.toString()).contains(BULK_RESULT))
            .jsonPath("$.paths['/api/vouchers/bulk'].patch.responses['207']" + SCHEMA_REF)
            .value(ref -> assertThat(ref.toString()).contains(BULK_RESULT))
            .jsonPath("$.paths['/api/vouchers/bulk'].delete.responses['207']" + SCHEMA_REF)
            .value(ref -> assertThat(ref.toString()).contains(BULK_RESULT));
    }
}
