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

package dev.daymor.ultimanexus.jvm.test.functional.spring.openapi;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test interface verifying the OpenAPI status-code matrix
 * the framework documents on a generated controller's operations.
 *
 * <p>
 * For every CRUD operation the framework emits an {@code @ApiResponses}
 * block whose status set is determined by the operation kind and the
 * entity's surface flags — {@code 201} on create, {@code 304} on a
 * conditional read of a versioned / auditable entity, {@code 207} on a
 * bulk or filtered-bulk write, {@code 415} on a body-bearing write,
 * {@code 500} on every operation, and so on. This suite parses the live
 * {@code /v3/api-docs} document and asserts, per operation, that the
 * documented status set contains the expected codes the generator
 * computed for this entity. It also asserts the framework's class-level
 * {@code @Tag} (the entity simple name) groups the operations. The
 * security requirement a secured entity carries is asserted by
 * {@link FTOpenApiSecurityRequirementTest}, mixed in only for a secured entity.
 * </p>
 *
 * <p>
 * The expected matrix is keyed by {@code "<METHOD> <path>"} (for example
 * {@code "GET /companies/{id}"}); each value is the list of HTTP status
 * codes the operation must document. The assertion is a containment
 * check, so an entity that additionally carries role / field gating
 * (adding {@code 403}) still passes.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTOpenApiStatusMatrixTest {
 *
 *     @Override
 *     public String getStatusMatrixTagName() {
 *
 *         return "Company";
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTOpenApiStatusMatrixTest extends FTTestBase {

    /** Key prefix for the GET operation on the tag-anchor path. */
    String GET_TAG_PATH_KEY = "GET ";

    /** Assertion label for the GET operation on the tag-anchor path. */
    String GET_TAG_PATH_LABEL = "GET %s operation";

    /**
     * Fetches the OpenAPI spec endpoint and parses the response body
     * into a typed {@link OpenAPI} document. Concrete classes own the
     * parser dependency.
     *
     * @return The parsed {@link OpenAPI} document, never null.
     */
    OpenAPI parseOpenApiStatusSpec();

    /**
     * Returns the entity simple name the framework emits as the
     * class-level {@code @Tag} on the controller (for example
     * {@code "Company"}).
     *
     * @return The entity tag name.
     */
    String getStatusMatrixTagName();

    /**
     * Returns a spec path key whose first operation carries the
     * class-level tag (for example {@code "/companies/{id}"}).
     *
     * @return The path key used to assert the class-level tag.
     */
    String getStatusMatrixTagPath();

    /**
     * Returns the expected status matrix keyed by {@code "<METHOD>
     * <path>"} — each value lists the HTTP status codes the operation
     * must document.
     *
     * @return The expected per-operation status matrix.
     */
    Map<String, List<String>> getExpectedStatusMatrix();

    @Test
    @DisplayName("OpenAPI documents the framework status matrix on every generated operation")
    default void shouldDocumentStatusMatrixOnEveryOperation() {

        final OpenAPI openApi = parseOpenApiStatusSpec();

        for (final Map.Entry<String, List<String>> entry: getExpectedStatusMatrix().entrySet()) {

            final Operation operation = OpenApiOperations.resolve(openApi, entry.getKey());
            assertThat(operation).as("operation %s", entry.getKey()).isNotNull();
            assertThat(operation.getResponses().keySet()).as("statuses on %s", entry.getKey())
                .containsAll(entry.getValue());
        }
    }

    @Test
    @DisplayName("OpenAPI groups the operations under the framework class-level entity tag")
    default void shouldGroupOperationsUnderEntityTag() {

        final OpenAPI openApi = parseOpenApiStatusSpec();
        final Operation operation = OpenApiOperations.resolve(openApi, GET_TAG_PATH_KEY + getStatusMatrixTagPath());
        assertThat(operation).as(GET_TAG_PATH_LABEL, getStatusMatrixTagPath()).isNotNull();
        assertThat(operation.getTags()).as("class-level tag").contains(getStatusMatrixTagName());
    }
}
