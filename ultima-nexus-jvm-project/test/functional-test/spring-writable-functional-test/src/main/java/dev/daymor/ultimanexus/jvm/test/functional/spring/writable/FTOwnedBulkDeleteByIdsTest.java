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

package dev.daymor.ultimanexus.jvm.test.functional.spring.writable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;

/**
 * Functional test interface for the body-driven bulk-delete
 * ({@code DELETE /{base}/bulk}) endpoint of an entity declaring row
 * ownership.
 *
 * <p>
 * A single delete of a row the caller may not change answers
 * {@code 404}, exactly as for an id that names no row, so a caller
 * cannot learn which of another subject's rows exist. The bulk
 * delete keeps that: it cannot skip an unknown id while refusing a
 * foreign one without telling the two apart, so every id must name
 * a row the caller may change, and a request carrying any other id
 * is refused as a whole with {@code 404} and deletes nothing.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class NoteFT implements FTOwnedBulkDeleteByIdsTest {
 *
 *     @Override
 *     public String getBulkDeleteBodyWithUnknownIds() {
 *
 *         return "{\"items\":[\"00000000-0000-0000-0000-000000000000\"]}";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTBulkDeleteByIdsBaseTest
 * @since  0.9.0
 */
public interface FTOwnedBulkDeleteByIdsTest extends FTBulkDeleteByIdsBaseTest {

    @Test
    @DisplayName("Should refuse the whole bulk delete with 404 when an id names no row the caller may change")
    default void shouldRefuseWholeBulkDeleteWhenAnIdNamesNoWritableRow() {

        // Act / Assert — an unknown id and another subject's id are the same refusal, so neither is disclosed.
        requestClient().method(HttpMethod.DELETE)
            .uri(getBasePath() + BULK_SUB_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getBulkDeleteBodyWithUnknownIds())
            .exchange()
            .expectStatus()
            .isNotFound();
    }
}
