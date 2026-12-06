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

import java.nio.charset.StandardCharsets;
import java.util.regex.Pattern;

import org.springframework.http.HttpStatus;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestExchange;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a write without a filter predicate must answer, as the filter-required policy of its operation decides.
 *
 * <p>
 * An entity that declares {@code @Bulk(filterRequiredPolicy = ENFORCE)} refuses the write with
 * {@code 422 Unprocessable Content}; one that declares {@code WARN} or {@code OFF} applies it to every row; one
 * that declares nothing takes the policy the application is configured with
 * ({@code ultima-nexus.bulk.safety.filter-required-by-op}), which a test written from the entity cannot know. For
 * that last case the property that holds under every configuration is asserted: the write is either refused or
 * applied to every row, never half-applied.
 * </p>
 *
 * {@snippet :
 *
 * UnfilteredWriteOutcome outcome = UnfilteredWriteOutcome.EITHER;
 * }
 *
 * @author Malcolm Rozé
 * @see    FTFilteredUpdateUnfilteredTest
 * @see    FTFilteredPatchUnfilteredTest
 * @since  0.9.0
 */
public enum UnfilteredWriteOutcome {

    /** The write is refused with {@code 422}: the entity enforces a filter. */
    REFUSED,

    /** The write is applied to every row: the entity warns about or ignores a missing filter. */
    PERMITTED,

    /** The write is refused or applied to every row: the application's configuration decides. */
    EITHER;

    /**
     * Asserts the response to an unfiltered write is one this outcome allows.
     *
     * @param exchange     the response to the unfiltered write
     * @param affectedRows the number of rows the write must have reached when it was applied
     */
    void assertAnswered(final HttpTestExchange exchange, final long affectedRows) {

        final int status = exchange.getStatus().value();

        if (status == HttpStatus.UNPROCESSABLE_CONTENT.value()) {

            assertThat(this).as("a refused unfiltered write").isNotEqualTo(PERMITTED);
            return;
        }
        assertThat(this).as("an unfiltered write answered %s although the policy demands a refusal", status)
            .isNotEqualTo(REFUSED);
        assertThat(status).as("status of an unfiltered write that is applied").isEqualTo(HttpStatus.OK.value());
        assertThat(new String(exchange.getResponseBodyContent(), StandardCharsets.UTF_8))
            .as("rows reached by an unfiltered write")
            .containsPattern(Pattern.compile("\"affectedRows\"\\s*:\\s*" + affectedRows + "\\b"));
    }
}
