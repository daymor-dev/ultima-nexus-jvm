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

package dev.daymor.ultimanexus.jvm.example.spring.crud.storefile;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.support.TransactionTemplate;

import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Functional test of the removal of a derived file's row that another transaction already removed: the derivation
 * job in the background and a request removing the artwork both take back the same backdrop row, and whichever
 * comes second must find nothing to do rather than fail.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
// The same configuration the generated suites of this application boot with, so the context is shared.
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=false")
@ActiveProfiles("test")
class DerivedFileRowRemovalFT {

    /** The collection the {@code Recording} entity is exposed at. */
    private static final String COLLECTION = "/api/recordings";

    /** Calls the application as a client does. */
    @Autowired
    private RestTestClient client;

    /** The generated repository of the backdrop rows. */
    @Autowired
    private RecordingArtworkBackdropFileRepository backdrops;

    /** Runs the removal in a transaction, as the request that removes an artwork does. */
    @Autowired
    private TransactionTemplate transaction;

    /** The application's database, through which "the other transaction" removes the row. */
    @Autowired
    private JdbcClient jdbc;

    @Test
    void shouldRemoveNothingWhenTheRowWasAlreadyRemoved() {

        // Arrange
        final UUID recordingId = createRecording();
        final UUID uploadId = UUID.randomUUID();
        backdrops.save(backdropRow(recordingId, uploadId));

        // Act
        final Boolean removed = transaction.execute(status -> {

            final List<RecordingArtworkBackdropFileEntity> rows
                = backdrops.findByOwnerIdAndSourceId(recordingId, uploadId);
            jdbc.sql("delete from recording_artwork_backdrop_file where owner_id = :owner")
                .param("owner", recordingId)
                .update();

            return backdrops.delete(rows.get(0));
        });
        client.delete().uri(COLLECTION + "/" + recordingId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(removed).as("the row was gone, so this removal changed nothing").isFalse();
    }

    @Test
    void shouldReportTheRemovalOfTheRowOnlyOnce() {

        // Arrange
        final UUID recordingId = createRecording();
        final RecordingArtworkBackdropFileEntity row = backdrops.save(backdropRow(recordingId, UUID.randomUUID()));

        // Act
        final boolean first = backdrops.delete(row);
        final boolean second = backdrops.delete(row);
        client.delete().uri(COLLECTION + "/" + recordingId).exchange().expectStatus().isNoContent();

        // Assert
        assertThat(first).as("the first removal took the row").isTrue();
        assertThat(second).as("the second found it gone").isFalse();
    }

    private static RecordingArtworkBackdropFileEntity backdropRow(final UUID recordingId, final UUID uploadId) {

        return new RecordingArtworkBackdropFileEntity(recordingId, uploadId, "key", "backdrop.webp", "image/webp", 1L);
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri(COLLECTION)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Row removal"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
    }
}
