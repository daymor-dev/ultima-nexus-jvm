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

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Functional test interface asserting that a create missing a required field
 * is refused before it reaches the store.
 *
 * <p>
 * A field the row cannot be stored without and no server-side step fills in
 * must be supplied on create. Leaving it out answers {@code 400 Bad Request}
 * with the field named in the problem response's {@code errors} — never a
 * {@code 500} from the database's own {@code NOT NULL} refusal.
 * </p>
 *
 * {@snippet :
 * class CompanyFT implements FTRequiredOnCreateTest {
 *
 *     @Override
 *     public String getRequiredFieldName() {
 *
 *         return "name";
 *     }
 *
 *     @Override
 *     public String getInputJsonMissingRequiredField() {
 *
 *         return "{\"country\":\"FR\"}";
 *     }
 *
 *     // ... getBasePath(), requestClient(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTSaveTest
 * @since  0.9.0
 */
public interface FTRequiredOnCreateTest extends FTWritableTestBase {

    /**
     * Returns the name of a field a create must carry.
     *
     * @return the required field's name.
     */
    String getRequiredFieldName();

    /**
     * Returns an otherwise valid create body that leaves the required field
     * out.
     *
     * @return the create body.
     */
    String getInputJsonMissingRequiredField();

    /**
     * Posts a create body without the required field and asserts the
     * {@code 400} names it.
     */
    @Test
    @DisplayName("Should return 400 naming the field when a create leaves a required field out")
    default void shouldRejectCreateWhenRequiredFieldIsMissing() {

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getInputJsonMissingRequiredField())
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath("$.errors[*].field")
            .<List<String>>value(this::assertNamesRequiredField);
    }

    private void assertNamesRequiredField(final List<String> fields) {

        if (!fields.contains(getRequiredFieldName())) {

            throw new AssertionError(
                "the 400 must name the missing field '" + getRequiredFieldName() + "', but named " + fields);
        }
    }
}
