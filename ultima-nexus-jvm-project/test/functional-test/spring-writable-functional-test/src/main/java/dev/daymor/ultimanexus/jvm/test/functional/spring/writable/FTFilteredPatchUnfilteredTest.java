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
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestExchange;

/**
 * The answer of a filtered patch that carries no filter predicate.
 *
 * <p>
 * The generator mixes this suite in for every entity that serves the filtered patch, and tells it, from
 * the entity's {@code @Bulk(filterRequiredPolicy)}, which {@link UnfilteredWriteOutcome} to expect: a refusal
 * for {@code ENFORCE}, application to every row for {@code WARN} and {@code OFF}, and either for an
 * entity that defers to the application's configuration.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class CompanyFT implements FTFilteredPatchUnfilteredTest {
 *
 *     @Override
 *     public UnfilteredWriteOutcome unfilteredPatchOutcome() {
 *
 *         return UnfilteredWriteOutcome.EITHER;
 *     }
 *
 *     // ... other template methods
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTFilteredPatchTest
 * @since  0.9.0
 */
public interface FTFilteredPatchUnfilteredTest extends FTFilteredPatchTest {

    /**
     * Returns what a filtered patch without a filter predicate must answer.
     *
     * @return The outcome the entity's filter-required policy allows.
     */
    UnfilteredWriteOutcome unfilteredPatchOutcome();

    @Test
    @DisplayName("Should answer a filtered patch without a filter as the filter-required policy demands")
    default void shouldAnswerUnfilteredPatchAsTheFilterRequiredPolicyDemands() {

        // Arrange
        createMatchingRowsAndReturnFilterQuery();

        // Act
        final HttpTestExchange exchange = requestClient().patch()
            .uri(getBasePath())
            .contentType(MediaType.parseMediaType(MERGE_PATCH_MEDIA_TYPE))
            .body(getValidMergePatchBody())
            .exchange()
            .returnResult(byte[].class);

        // Assert
        unfilteredPatchOutcome().assertAnswered(exchange, getExpectedAffectedRowCount());
    }
}
