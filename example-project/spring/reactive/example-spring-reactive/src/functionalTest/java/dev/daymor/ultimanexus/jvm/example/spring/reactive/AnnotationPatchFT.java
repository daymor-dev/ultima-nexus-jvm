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

package dev.daymor.ultimanexus.jvm.example.spring.reactive;

import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves a patch of one column over HTTP on the reactive stack is accepted although the entity requires another, and
 * keeps the stored value of the column it leaves out.
 *
 * <p>
 * A patch names only the fields it changes, so the required note it does not restate is neither demanded nor lost.
 * Publishing the annotation is the observable change: another courier can read it afterwards.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class, CourierFixtures.class
})
class AnnotationPatchFT {

    /** The annotations' by-id endpoint. */
    private static final String ANNOTATION_BY_ID = "/api/annotations/{id}";

    /** The courier owning the annotation. */
    private static final String ALICE = "patch-courier-alice";

    /** The courier reading the published annotation. */
    private static final String BOB = "patch-courier-bob";

    /** The JSON path of the note in a response. */
    private static final String NOTE_PATH = "$.note";

    /** The callers every case drives the application as. */
    @Autowired
    private CourierFixtures couriers;

    @Test
    void shouldPatchOneColumnWithoutRestatingTheRequiredNote() {

        final String id = couriers.createAnnotationAs(ALICE, false);
        final AtomicReference<String> note = new AtomicReference<>();

        couriers.clientFor(ALICE)
            .get()
            .uri(ANNOTATION_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(NOTE_PATH)
            .value(value -> note.set(value.toString()));
        couriers.clientFor(BOB).get().uri(ANNOTATION_BY_ID, id).exchange().expectStatus().isNotFound();

        couriers.clientFor(ALICE)
            .patch()
            .uri(ANNOTATION_BY_ID, id)
            .contentType(MediaType.APPLICATION_JSON)
            .bodyValue(Map.of("published", true))
            .exchange()
            .expectStatus()
            .is2xxSuccessful();

        couriers.clientFor(BOB)
            .get()
            .uri(ANNOTATION_BY_ID, id)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .jsonPath(NOTE_PATH)
            .value(value -> assertThat(value.toString()).isEqualTo(note.get()));
    }
}
