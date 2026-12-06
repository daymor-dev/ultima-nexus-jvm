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

package dev.daymor.ultimanexus.jvm.test.functional.spring.projection;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface for the on-the-fly {@code ?fields=}
 * projection surface emitted on the {@code findById} and
 * {@code findAll} endpoints when an entity opts into querying via
 * {@code @Queryable}.
 *
 * <p>
 * The framework weaves two extra {@code @GetMapping(params = "fields")}
 * handlers into the regular controller. Spring MVC routes to them only
 * when the request carries a {@code ?fields=} query parameter,
 * otherwise the unparameterised {@code findById} / {@code findAll}
 * handler returns the full entity. The projected response is a JSON
 * object (single row) or a page of JSON objects (list) whose keys are
 * exactly the requested leaves, in request order. An unknown field
 * name is rejected with a 400 before the query runs.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside the read
 * suite and implement the single hook returning a seeded row's id and
 * a known scalar leaf to project.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * class WidgetFT implements FTOnTheFlyFieldsTest {
 *
 *     @Override
 *     public String getBasePath() {
 *
 *         return "/widgets";
 *     }
 *
 *     @Override
 *     public OnTheFlyScenario seedOnTheFlyRow() {
 *
 *         // persist one row and return its id, the projected field and its value
 *         return new OnTheFlyScenario(id, "name", "Gizmo", "doesNotExist");
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTOnTheFlyFieldsTest extends FTTestBase {

    /** JSON path to the {@code id} leaf of a single projected row. */
    String JSON_ID = "$.id";

    /** Wire-form prefix introducing the {@code ?fields=} query parameter. */
    String FIELDS_QUERY = "?fields=";

    /** Field-name separator inside the {@code ?fields=} value. */
    String FIELD_SEPARATOR = ",";

    /**
     * Persists exactly one row and returns its id together with a
     * scalar leaf the test projects and asserts on.
     *
     * @return The seeded row's projection scenario.
     */
    OnTheFlyScenario seedOnTheFlyRow();

    private String singleRowFieldPath(final String field) {

        return "$." + field;
    }

    private String pageRowFieldPath(final String field) {

        return "$.content[0]." + field;
    }

    @Test
    @DisplayName("GET findById ?fields=id,<field> returns a single row with only the requested leaves")
    default void shouldReturnRequestedFieldsByIdWhenFieldsParamPresent() {

        final OnTheFlyScenario scenario = seedOnTheFlyRow();
        requestClient().get()
            .uri(getBasePath() + "/" + scenario.idPath() + FIELDS_QUERY + "id" + FIELD_SEPARATOR + scenario.field())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(JSON_ID)
            .isEqualTo(scenario.idPath())
            .jsonPath(singleRowFieldPath(scenario.field()))
            .isEqualTo(scenario.value());
    }

    @Test
    @DisplayName("GET findAll ?fields=<field> returns a page of rows carrying the requested leaf")
    default void shouldReturnRequestedFieldsPageWhenFieldsParamPresent() {

        final OnTheFlyScenario scenario = seedOnTheFlyRow();
        requestClient().get()
            .uri(getBasePath() + FIELDS_QUERY + scenario.field())
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(pageRowFieldPath(scenario.field()))
            .isEqualTo(scenario.value());
    }

    @Test
    @DisplayName("GET findAll ?fields=<field>,<unknown> is rejected with a 400")
    default void shouldRejectUnknownFieldNameWith400() {

        final OnTheFlyScenario scenario = seedOnTheFlyRow();
        requestClient().get()
            .uri(getBasePath() + FIELDS_QUERY + scenario.field() + FIELD_SEPARATOR + scenario.unknownField())
            .exchange()
            .expectStatus()
            .isBadRequest();
    }

    /**
     * The seeded row's projection anchor.
     *
     * @param idPath       The seeded row's id as a path segment.
     * @param field        A scalar leaf name to project and assert on.
     * @param value        The {@code field} value carried by the seeded
     *                     row.
     * @param unknownField A field name that does not exist on the
     *                     entity, used to drive the 400 case.
     */
    record OnTheFlyScenario(String idPath, String field, String value, String unknownField) {}
}
