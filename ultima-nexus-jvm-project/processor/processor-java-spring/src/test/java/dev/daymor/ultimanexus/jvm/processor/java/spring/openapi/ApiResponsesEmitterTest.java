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

package dev.daymor.ultimanexus.jvm.processor.java.spring.openapi;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiMetaConfig;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ResponseCode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ApiResponsesEmitter}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ApiResponsesEmitterTest {

    /** {@code 200 OK}. */
    private static final int OK = 200;

    /** {@code 204 No Content}. */
    private static final int NO_CONTENT = 204;

    /** {@code 207 Multi-Status}. */
    private static final int MULTI_STATUS = 207;

    /** {@code 404 Not Found}. */
    private static final int NOT_FOUND = 404;

    /** Shared description string referenced by the not-found response codes. */
    private static final String NOT_FOUND_DESCRIPTION = "Not found";

    /** Shared description string referenced by the {@code 204 No Content} responses. */
    private static final String DELETED_DESCRIPTION = "Deleted";

    /**
     * {@code String.split} returns N+1 tokens for N matches; with 2 response entries each carrying the same header
     * pair the expected split size is {@code 3}.
     */
    private static final int EXPECTED_HEADER_SPLIT_SIZE = 3;

    @Test
    void shouldEmitApiResponsesAnnotationForSingleProblemDetailCode() {

        final Set<ResponseCode> codes
            = Set.of(new ResponseCode(NOT_FOUND, NOT_FOUND_DESCRIPTION, ResponseCode.SCHEMA_PROBLEM_DETAIL));
        final AnnotationSpec spec = ApiResponsesEmitter.build(codes);

        final String rendered = spec.toString();
        assertThat(rendered).contains("ApiResponses");
        assertThat(rendered).contains("ApiResponse");
        assertThat(rendered).contains("responseCode = \"404\"");
        assertThat(rendered).contains("description = \"" + NOT_FOUND_DESCRIPTION + "\"");
        assertThat(rendered).contains("implementation = org.springframework.http.ProblemDetail.class");
    }

    @Test
    void shouldOmitContentBlockForBodylessResponse() {

        final Set<ResponseCode> codes = Set.of(ResponseCode.bodyless(NO_CONTENT, DELETED_DESCRIPTION));
        final AnnotationSpec spec = ApiResponsesEmitter.build(codes);

        final String rendered = spec.toString();
        assertThat(rendered).contains("responseCode = \"204\"");
        assertThat(rendered).doesNotContain("content");
        assertThat(rendered).doesNotContain("Schema");
    }

    @Test
    void shouldPreserveInsertionOrderInValueArray() {

        final Set<ResponseCode> codes = new LinkedHashSet<>();
        codes.add(ResponseCode.bodyless(OK, "OK"));
        codes.add(ResponseCode.problem(NOT_FOUND, NOT_FOUND_DESCRIPTION));
        final AnnotationSpec spec = ApiResponsesEmitter.build(codes);

        final String rendered = spec.toString();
        final int okIndex = rendered.indexOf("\"200\"");
        final int notFoundIndex = rendered.indexOf("\"404\"");
        assertThat(okIndex).isPositive();
        assertThat(notFoundIndex).isGreaterThan(okIndex);
    }

    @Test
    void shouldResolveBulkResultSchemaTokenToBulkResultClass() {

        final Set<ResponseCode> codes = Set.of(ResponseCode.bulkResult(MULTI_STATUS, "envelope"));
        final AnnotationSpec spec = ApiResponsesEmitter.build(codes);

        final String rendered = spec.toString();
        assertThat(rendered).contains("responseCode = \"207\"")
            .contains("implementation = dev.daymor.ultimanexus.jvm.application.contract.bulk.BulkResult.class");
    }

    @Test
    void shouldRejectUnknownSchemaToken() {

        final Set<ResponseCode> codes = Set.of(new ResponseCode(OK, "ok", "unknown-token"));
        assertThatThrownBy(() -> ApiResponsesEmitter.build(codes)).isInstanceOf(IllegalArgumentException.class)
            .hasMessageContaining("unsupported schema token");
    }

    @Test
    void shouldAttachDeprecationHeadersToEveryApiResponse() {

        final Set<ResponseCode> codes = new LinkedHashSet<>();
        codes.add(ResponseCode.bodyless(NO_CONTENT, DELETED_DESCRIPTION));
        codes.add(ResponseCode.problem(NOT_FOUND, NOT_FOUND_DESCRIPTION));
        final List<AnnotationSpec> headers
            = DeprecationHeadersEmitter.build(new ApiMetaConfig.Deprecation(true, "2026-06-01", "2026-12-31", ""));
        final AnnotationSpec spec = ApiResponsesEmitter.build(codes, headers);

        final String rendered = spec.toString();
        assertThat(rendered.split("\"Deprecation\"", -1)).hasSize(EXPECTED_HEADER_SPLIT_SIZE);
        assertThat(rendered.split("\"Sunset\"", -1)).hasSize(EXPECTED_HEADER_SPLIT_SIZE);
    }
}
