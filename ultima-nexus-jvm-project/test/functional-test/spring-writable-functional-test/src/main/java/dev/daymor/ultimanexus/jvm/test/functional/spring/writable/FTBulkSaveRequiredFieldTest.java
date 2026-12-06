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
import java.util.concurrent.atomic.AtomicReference;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

/**
 * Functional test interface asserting that a bulk create validates every item
 * before anything is stored.
 *
 * <p>
 * Each item of a {@code POST /{base}/bulk} envelope is validated with the
 * groups a single create uses. An envelope whose second item leaves a required
 * field out answers {@code 400 Bad Request} naming that field by position —
 * {@code items[1].<field>} — and stores nothing, not even the valid first
 * item. The stored-row count, read from the collection's total under
 * {@code ?total=true}, is the same before and after the refused request.
 * </p>
 *
 * {@snippet :
 * class CompanyFT implements FTBulkSaveRequiredFieldTest {
 *
 *     @Override
 *     public String getRequiredFieldName() {
 *
 *         return "name";
 *     }
 *
 *     @Override
 *     public String getBulkSaveBodyMissingRequiredField() {
 *
 *         return "{\"items\":[{\"name\":\"A\",\"country\":\"FR\"},{\"country\":\"FR\"}]}";
 *     }
 *
 *     @Override
 *     public String getStoredCountPath() {
 *
 *         return "$.totalElementsOrNull";
 *     }
 *
 *     // ... getBasePath(), requestClient(), ...
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTBulkSaveTest
 * @see    FTRequiredOnCreateTest
 * @since  0.9.0
 */
public interface FTBulkSaveRequiredFieldTest extends FTWritableTestBase {

    /** The position of the item that leaves the required field out. */
    int INVALID_ITEM_INDEX = 1;

    /**
     * Returns the name of a field a create must carry.
     *
     * @return the required field's name.
     */
    String getRequiredFieldName();

    /**
     * Returns a bulk-create envelope whose first item is valid and whose
     * second item leaves the required field out.
     *
     * @return the bulk-create body.
     */
    String getBulkSaveBodyMissingRequiredField();

    /**
     * Returns the JSON path of the collection's total row count under
     * {@code ?total=true}.
     *
     * @return the total-count JSON path, for example
     *         {@code "$.totalElementsOrNull"}.
     */
    String getStoredCountPath();

    /**
     * Posts a bulk create whose second item misses the required field and
     * asserts the {@code 400} names {@code items[1].<field>} while no row is
     * stored.
     */
    @Test
    @DisplayName("Should return 400 naming items[i].field and store nothing when a bulk item misses a required field")
    default void shouldRejectWholeBulkSaveWhenItemMissesRequiredField() {

        final long storedBefore = storedCount();

        requestClient().post()
            .uri(getBasePath() + FTBulkSaveTest.BULK_SUB_PATH)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getBulkSaveBodyMissingRequiredField())
            .exchange()
            .expectStatus()
            .isBadRequest()
            .expectBody()
            .jsonPath("$.errors[*].field")
            .<List<String>>value(this::assertNamesInvalidItemField);

        final long storedAfter = storedCount();

        if (storedAfter != storedBefore) {

            throw new AssertionError("a refused bulk create must store nothing, but the row count went from "
                + storedBefore
                + " to "
                + storedAfter);
        }
    }

    private void assertNamesInvalidItemField(final List<String> fields) {

        final String expected = "items[" + INVALID_ITEM_INDEX + "]." + getRequiredFieldName();

        if (!fields.contains(expected)) {

            throw new AssertionError("the 400 must name '" + expected + "', but named " + fields);
        }
    }

    private long storedCount() {

        final AtomicReference<@Nullable Number> total = new AtomicReference<>();
        requestClient().get()
            .uri(getBasePath() + "?total=true")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(getStoredCountPath())
            .<Number>value(total::set);
        final Number count = total.get();

        if (count == null) {

            throw new AssertionError("the collection answered no total at " + getStoredCountPath());
        }
        return count.longValue();
    }
}
