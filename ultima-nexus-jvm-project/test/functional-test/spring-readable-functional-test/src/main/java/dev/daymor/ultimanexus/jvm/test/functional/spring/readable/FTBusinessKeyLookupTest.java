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

package dev.daymor.ultimanexus.jvm.test.functional.spring.readable;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the business-key lookup endpoint
 * ({@code GET /<resource>/by-business-key/...}).
 *
 * <p>
 * An entity declaring one or more {@code @BusinessKey} record components
 * gains a dedicated single-result lookup that loads through Hibernate's
 * natural-id access (distinct from the paginated filter query). This
 * interface persists an entity through the HTTP save endpoint, then
 * confirms the lookup returns {@code 200} for its business key and
 * {@code 404} for a business key no row carries — proving the natural-id
 * lookup is wired end to end.
 * </p>
 *
 * <p>
 * The generator supplies {@link #getBusinessKeyCreateBody()} (the same
 * valid save body the FT uses for POST),
 * {@link #businessKeyLookupTemplate()} (the lookup path template with one
 * {@code {seg}} URI variable per business-key component),
 * {@link #businessKeyLookupValues()} (the persisted entity's business-key
 * value(s)), and {@link #absentBusinessKeyLookupValues()} (value(s) no
 * row carries). The values are bound as URI variables so the client URL
 * encodes them.
 * </p>
 *
 * {@snippet :
 *
 * @Override
 * public String businessKeyLookupTemplate() {
 *
 *     return "/by-business-key/{seg0}";
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTBusinessKeyLookupTest extends FTTestBase {

    /**
     * Returns the JSON save body whose business-key value the lookup
     * then resolves.
     *
     * @return The save-request JSON body.
     */
    String getBusinessKeyCreateBody();

    /**
     * Returns the lookup-path template (after the base path) with one
     * {@code {segN}} URI variable per business-key component — for
     * example {@code /by-business-key/{seg0}}, or a multi-segment
     * {@code /by-business-key/{seg0}/{seg1}} for a compound key.
     *
     * @return The business-key lookup-path template.
     */
    String businessKeyLookupTemplate();

    /**
     * Returns the persisted entity's business-key value(s), in
     * declaration order, bound positionally to the template's URI
     * variables.
     *
     * @return The business-key value(s).
     */
    Object[] businessKeyLookupValues();

    /**
     * Returns business-key value(s) that no persisted row carries, for
     * the not-found assertion.
     *
     * @return The absent business-key value(s).
     */
    Object[] absentBusinessKeyLookupValues();

    @Test
    @DisplayName("Should return 200 when an entity carries the business key")
    default void shouldReturn200WhenBusinessKeyExists() {

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getBusinessKeyCreateBody())
            .exchange()
            .expectStatus()
            .isCreated();

        requestClient().get()
            .uri(getBasePath() + businessKeyLookupTemplate(), businessKeyLookupValues())
            .exchange()
            .expectStatus()
            .isOk();
    }

    @Test
    @DisplayName("Should return 404 when no entity carries the business key")
    default void shouldReturn404WhenBusinessKeyAbsent() {

        requestClient().get()
            .uri(getBasePath() + businessKeyLookupTemplate(), absentBusinessKeyLookupValues())
            .exchange()
            .expectStatus()
            .isNotFound();
    }
}
