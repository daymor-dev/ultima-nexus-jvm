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

package dev.daymor.ultimanexus.jvm.test.functional.spring.observability;

import io.micrometer.observation.tck.TestObservationRegistry;
import io.micrometer.observation.tck.TestObservationRegistryAssert;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Functional test interface proving the framework's class-level
 * {@code @Observed} weave on an entity's generated service records a
 * Micrometer observation through the {@code ObservedAspect} +
 * {@code FrameworkObservationConvention} wiring.
 *
 * <p>
 * A {@link TestObservationRegistry} is contributed by
 * {@link ObservationFtTestConfig} so the framework observation
 * auto-configuration activates the aspect. A {@code save} call routes
 * through the generated service proxy and the recorded observation is
 * asserted to carry the fixed framework metric name, the
 * {@code {prefix}#save} contextual (span) name, and the {@code entity}
 * / {@code operation} / {@code layer} / {@code outcome} low-cardinality
 * tags. A subsequent {@code findAll} read confirms a second observation
 * carrying {@code operation=findAll} and {@code outcome=success} is
 * recorded.
 * </p>
 *
 * <p>
 * Compose this interface in a concrete FT class alongside the read /
 * write suites; the generator supplies the registry accessor, the
 * observation prefix, and the {@code save} request body.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(
 *     webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
 *     properties = "management.observations.annotations.enabled=true")
 * class CompanyFT implements FTObservabilityTest {
 *
 *     @Override
 *     public TestObservationRegistry getObservationRegistry() {
 *
 *         return registry;
 *     }
 *
 *     @Override
 *     public String getObservedPrefix() {
 *
 *         return "company";
 *     }
 *
 *     @Override
 *     public String getSaveRequestBody() {
 *
 *         return "{\"name\":\"Observed Co\"}";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTObservabilityTest extends FTTestBase {

    /** Fixed framework metric name shared by every CRUD observation. */
    String METRIC = "ultima-nexus.crud";

    /** Low-cardinality tag key carrying the entity prefix. */
    String ENTITY_TAG = "entity";

    /** Low-cardinality tag key carrying the operation name. */
    String OPERATION_TAG = "operation";

    /** Low-cardinality tag key carrying the hexagonal layer. */
    String LAYER_TAG = "layer";

    /** Fixed layer-tag value for generated services. */
    String SERVICE_LAYER = "service";

    /** Low-cardinality tag key carrying the operation outcome. */
    String OUTCOME_TAG = "outcome";

    /** Outcome-tag value for an operation that returned normally. */
    String OUTCOME_SUCCESS = "success";

    /** The {@code save} operation / method name. */
    String SAVE_OPERATION = "save";

    /** The {@code findAll} operation / method name. */
    String FIND_ALL_OPERATION = "findAll";

    /** Separator between the entity prefix and method in the span name. */
    String SPAN_SEPARATOR = "#";

    /**
     * Returns the autowired {@link TestObservationRegistry}
     * collecting the recorded observations.
     *
     * @return The test observation registry.
     */
    TestObservationRegistry getObservationRegistry();

    /**
     * Returns the framework observation prefix — the {@code entity}
     * tag value and the span-name component before {@code #method}.
     *
     * @return The observation prefix.
     */
    String getObservedPrefix();

    /**
     * Returns a valid JSON request body for a {@code save}.
     *
     * @return The save request body.
     */
    String getSaveRequestBody();

    /**
     * Routes a {@code save} through the HTTP stack and asserts the
     * framework recorded an observation carrying the fixed metric
     * name, the {@code {prefix}#save} span name, and the entity /
     * operation / layer low-cardinality tags.
     */
    @Test
    @DisplayName("save records a framework observation with entity/operation/layer tags")
    default void shouldRecordObservationForWriteOperation() {

        requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getSaveRequestBody())
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        TestObservationRegistryAssert.assertThat(getObservationRegistry())
            .hasAnObservation(observation -> observation.hasNameEqualTo(METRIC)
                .hasContextualNameEqualTo(getObservedPrefix() + SPAN_SEPARATOR + SAVE_OPERATION)
                .hasLowCardinalityKeyValue(ENTITY_TAG, getObservedPrefix())
                .hasLowCardinalityKeyValue(OPERATION_TAG, SAVE_OPERATION)
                .hasLowCardinalityKeyValue(LAYER_TAG, SERVICE_LAYER)
                .hasLowCardinalityKeyValue(OUTCOME_TAG, OUTCOME_SUCCESS));
    }

    /**
     * Routes a {@code findAll} read through the HTTP stack and asserts
     * the framework recorded an observation carrying the fixed metric
     * name and an {@code operation=findAll} low-cardinality tag.
     */
    @Test
    @DisplayName("findAll records a framework observation tagged operation=findAll")
    default void shouldRecordObservationForReadOperation() {

        requestClient().get().uri(getBasePath()).exchange().expectStatus().is2xxSuccessful();

        TestObservationRegistryAssert.assertThat(getObservationRegistry())
            .hasAnObservation(observation -> observation.hasNameEqualTo(METRIC)
                .hasContextualNameEqualTo(getObservedPrefix() + SPAN_SEPARATOR + FIND_ALL_OPERATION)
                .hasLowCardinalityKeyValue(ENTITY_TAG, getObservedPrefix())
                .hasLowCardinalityKeyValue(OPERATION_TAG, FIND_ALL_OPERATION)
                .hasLowCardinalityKeyValue(LAYER_TAG, SERVICE_LAYER)
                .hasLowCardinalityKeyValue(OUTCOME_TAG, OUTCOME_SUCCESS));
    }
}
