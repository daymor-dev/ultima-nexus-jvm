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

package dev.daymor.ultimanexus.jvm.test.functional.spring.events;

import java.net.URI;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.application.contract.event.EventType;
import dev.daymor.ultimanexus.jvm.test.functional.spring.writable.FTWritableTestBase;

/**
 * Verifies {@code @Events} domain-event publishing: a create, update and delete
 * through the generated controller each fire the matching lifecycle event
 * exactly once after their transaction commits.
 *
 * <p>
 * The generated service's event-publishing weave drives an {@code EntityEvent}
 * on every write, and the framework-generic {@link FTEventRecorder} — bound to
 * {@code AFTER_COMMIT} — records it. A recorded event therefore proves the change
 * committed. The suite awaits each delivery, so it covers both synchronous
 * {@code @Events} and asynchronous {@code @Events(async = true)} entities: the
 * recorder observes the same after-commit event either way.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import({
 *     PostgresContainerTestConfig.class, EventRecorderTestConfig.class
 * })
 * class ArticleFT implements FTEventsTest {
 *
 *     @Override
 *     public String getValidInputJson() {
 *
 *         return "{\"title\":\"Hexagonal events\"}";
 *     }
 *
 *     // ... other template methods inherited from FTWritableTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTEventRecorder
 * @since  0.9.0
 */
public interface FTEventsTest extends FTWritableTestBase {

    /** The per-id path template appended to the base path. */
    String BY_ID = "/{id}";

    /** Seconds to await an after-commit delivery before failing. */
    long AWAIT_SECONDS = 5L;

    /**
     * Returns the recorder capturing after-commit events. The generator supplies
     * the accessor over the autowired bean.
     *
     * @return the after-commit event recorder
     */
    FTEventRecorder getEventRecorder();

    /**
     * Returns a valid JSON body for updating the entity created from
     * {@link #getValidInputJson()}, carrying the given id path segment.
     *
     * @param  idPath the id path segment of the entity to update
     * @return        a valid update JSON body
     */
    String getValidUpdateInputJson(String idPath);

    /**
     * Clears the recorder before each test so one action's events are isolated.
     */
    @BeforeEach
    default void clearEventRecorder() {

        getEventRecorder().clear();
    }

    /**
     * Asserts a create, update and delete each publish their matching event after
     * commit.
     *
     * @throws InterruptedException if awaiting a delivery is interrupted
     */
    @Test
    @DisplayName("A create, update and delete each publish their matching event after commit")
    default void shouldPublishLifecycleEventsAfterCommit() throws InterruptedException {

        final String idPath = createReturningId();
        final EventType created = getEventRecorder().awaitNext(EventType.CREATED, AWAIT_SECONDS, TimeUnit.SECONDS);

        requestClient().put()
            .uri(getBasePath() + BY_ID, idPath)
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidUpdateInputJson(idPath))
            .exchange()
            .expectStatus()
            .isOk();
        final EventType updated = getEventRecorder().awaitNext(EventType.UPDATED, AWAIT_SECONDS, TimeUnit.SECONDS);

        requestClient().delete().uri(getBasePath() + BY_ID, idPath).exchange().expectStatus().isNoContent();
        final EventType deleted = getEventRecorder().awaitNext(EventType.DELETED, AWAIT_SECONDS, TimeUnit.SECONDS);

        Assertions.assertTrue(
            created == EventType.CREATED && updated == EventType.UPDATED && deleted == EventType.DELETED,
            () -> "lifecycle events mismatched: created=" + created + " updated=" + updated + " deleted=" + deleted);
    }

    /**
     * Creates an entity through the POST endpoint and returns its id path segment
     * from the {@code Location} header.
     *
     * @return the created entity's id path segment
     */
    private String createReturningId() {

        final URI location = requestClient().post()
            .uri(getBasePath())
            .contentType(MediaType.APPLICATION_JSON)
            .body(getValidInputJson())
            .exchange()
            .expectStatus()
            .isCreated()
            .returnResult(Void.class)
            .getResponseHeaders()
            .getLocation();

        if (location == null) {

            return "";
        }
        final String path = location.getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
