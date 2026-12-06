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

package dev.daymor.ultimanexus.jvm.example.spring.crud.ownedby;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.client.RestTestClient;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedDataErasure;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.SecuredFtTestConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Proves erasing an owner also removes the owner's stored files, and only the objects nobody else uses.
 *
 * <p>
 * {@code Manual} (JPA) and {@code Brochure} (jOOQ) carry deduplicated {@code @StoreFile} attachments. For each,
 * the leaving owner and the staying owner attach the same bytes, so the two files share one stored object, and
 * the leaving owner attaches a second file only they have. Erasing the leaving owner must remove their rows,
 * their file rows, the object only they used and the dedupe reference they held; the staying owner's file must
 * still be readable. A rolled-back erasure must lose nothing: the objects are deleted only once it commits.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureRestTestClient
@Import({
    PostgresContainerTestConfig.class, SecuredFtTestConfig.class
})
@TestPropertySource(properties = "ultima-nexus.security.filter-chain.enabled=true")
@ActiveProfiles("test")
class OwnerFileErasureFT {

    /** The role both callers hold. */
    private static final String USER = "USER";

    /** The subject whose data is erased. */
    private static final String LEAVING = "file-erasure-leaving";

    /** The subject whose data must survive. */
    private static final String STAYING = "file-erasure-staying";

    /** The multipart part name the endpoint reads the upload from. */
    private static final String PART = "file";

    /** The files segment of an entity's address. */
    private static final String FILES = "/files";

    /** The JPA and the jOOQ store the attached files are kept for. */
    private static final List<Store> STORES
        = List.of(new Store("/api/manuals", "manual_file", "manual_file_blob", "manual"),
            new Store("/api/brochures", "brochure_file", "brochure_file_blob", "brochure"));

    /** Types a JSON object body. */
    private static final ParameterizedTypeReference<Map<String, Object>> JSON_OBJECT
        = new ParameterizedTypeReference<>() {

        };

    /** Drives the running application over HTTP. */
    @Autowired
    private RestTestClient client;

    /** Mints a bearer token for any subject and roles. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    /** The erasure under test. */
    @Autowired
    private OwnedDataErasure erasure;

    /** Reads the file and ledger tables directly. */
    @Autowired
    private JdbcTemplate jdbc;

    /** The object store the application writes to. */
    @Autowired
    private FileStoragePort storage;

    /** The transaction manager the erasure joins the caller's transaction of. */
    @Autowired
    private PlatformTransactionManager transactionManager;

    @Test
    void shouldRemoveTheLeavingOwnersFilesAndKeepWhatTheStayingOwnerStillUses() {

        STORES.forEach(this::verifyFilesErased);
    }

    @Test
    void shouldKeepEveryRowAndObjectWhenTheErasureRollsBack() {

        STORES.forEach(this::verifyRollbackKeepsFiles);
    }

    private void verifyFilesErased(final Store store) {

        // Arrange
        final byte[] shared = bytes("shared by both owners");
        final byte[] onlyLeaving = bytes("only the leaving owner has this");
        final UUID leavingEntity = create(LEAVING, store.collection());
        final UUID stayingEntity = create(STAYING, store.collection());
        final UUID leavingShared = upload(LEAVING, store.collection(), leavingEntity, shared);
        upload(LEAVING, store.collection(), leavingEntity, onlyLeaving);
        final UUID stayingShared = upload(STAYING, store.collection(), stayingEntity, shared);
        final String sharedKey = keyOf(store, leavingShared);
        final String privateKey = onlyKeyOf(store, leavingEntity, sharedKey);
        final String checksum = checksumOf(store, leavingShared);

        // Act
        erase(LEAVING);

        // Assert
        assertThat(fileRows(store, leavingEntity)).as("%s: the leaving owner's file rows", store.collection()).isZero();
        assertThat(exists(store, privateKey)).as("%s: the object only the leaving owner used", store.collection())
            .isFalse();
        assertThat(exists(store, sharedKey)).as("%s: the object the staying owner still uses", store.collection())
            .isTrue();
        assertThat(references(store, checksum))
            .as("%s: the leaving owner's reference is given back", store.collection())
            .isOne();
        assertThat(download(STAYING, store.collection(), stayingEntity, stayingShared))
            .as("%s: the staying owner's file", store.collection())
            .isEqualTo(shared);
    }

    private void verifyRollbackKeepsFiles(final Store store) {

        // Arrange
        final UUID entity = create(LEAVING, store.collection());
        final UUID file = upload(LEAVING, store.collection(), entity, bytes("kept when the erasure rolls back"));
        final String key = keyOf(store, file);

        // Act
        new TransactionTemplate(transactionManager).executeWithoutResult(status -> {

            erasure.eraseAll(LEAVING);
            status.setRollbackOnly();
        });

        // Assert
        assertThat(fileRows(store, entity)).as("%s: the file row", store.collection()).isOne();
        assertThat(exists(store, key)).as("%s: the stored object", store.collection()).isTrue();
        assertThat(download(LEAVING, store.collection(), entity, file))
            .as("%s: the file is still readable", store.collection())
            .isNotEmpty();
        erase(LEAVING);
    }

    private void erase(final String owner) {

        new TransactionTemplate(transactionManager).execute(status -> erasure.eraseAll(owner));
    }

    private long fileRows(final Store store, final UUID entity) {

        return Objects.requireNonNull(jdbc.queryForObject(
            "SELECT count(*) FROM %s WHERE owner_id = ?".formatted(store.fileTable()), Long.class, entity));
    }

    private String keyOf(final Store store, final UUID file) {

        return Objects.requireNonNull(jdbc.queryForObject(
            "SELECT storage_key FROM %s WHERE id = ?".formatted(store.fileTable()), String.class, file));
    }

    private String checksumOf(final Store store, final UUID file) {

        return Objects.requireNonNull(jdbc.queryForObject(
            "SELECT content_hash FROM %s WHERE id = ?".formatted(store.fileTable()), String.class, file));
    }

    private String onlyKeyOf(final Store store, final UUID entity, final String exceptKey) {

        final List<String> keys = jdbc.queryForList(
            "SELECT storage_key FROM %s WHERE owner_id = ? AND storage_key <> ?".formatted(store.fileTable()),
            String.class, entity, exceptKey);

        assertThat(keys).as("%s: the object only the leaving owner has", store.collection()).hasSize(1);

        return keys.getFirst();
    }

    private int references(final Store store, final String checksum) {

        return Objects.requireNonNull(jdbc.queryForObject(
            "SELECT refs FROM %s WHERE content_hash = ?".formatted(store.blobTable()), Integer.class, checksum));
    }

    private boolean exists(final Store store, final String key) {

        try {

            storage.retrieve(new FileRef(store.bucket(), key)).close();

            return true;
        } catch (final FileStorageException missing) {

            return false;
        }
    }

    private byte[] download(final String subject, final String collection, final UUID entity, final UUID file) {

        return Objects.requireNonNull(clientFor(subject).get()
            .uri(collection + '/' + entity + FILES + '/' + file)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody(byte[].class)
            .returnResult()
            .getResponseBody());
    }

    private UUID upload(final String subject, final String collection, final UUID entity, final byte[] content) {

        final MultipartBodyBuilder builder = new MultipartBodyBuilder();
        builder.part(PART, new ByteArrayResource(content))
            .filename(UUID.randomUUID() + ".bin")
            .contentType(MediaType.APPLICATION_OCTET_STREAM);
        final MultiValueMap<String, HttpEntity<?>> body = builder.build();

        return Objects.requireNonNull(clientFor(subject).post()
            .uri(collection + '/' + entity + FILES)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(body)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody(UUID.class)
            .returnResult()
            .getResponseBody());
    }

    private UUID create(final String subject, final String collection) {

        final Map<String,
            Object> created = clientFor(subject).post()
                .uri(collection)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"title\":\"file erasure probe\"}")
                .exchange()
                .expectStatus()
                .is2xxSuccessful()
                .expectBody(JSON_OBJECT)
                .returnResult()
                .getResponseBody();

        return UUID.fromString(String.valueOf(Objects.requireNonNull(created).get("id")));
    }

    // Unique per call, so a run never shares an object with another one in the same database.
    private static byte[] bytes(final String text) {

        return (text + ' ' + UUID.randomUUID()).getBytes(StandardCharsets.UTF_8);
    }

    private RestTestClient clientFor(final String subject) {

        return client.mutate()
            .defaultHeader("Authorization", "Bearer " + jwtTestFactory.mintForSubject(subject, USER))
            .build();
    }

    /**
     * One store's attachment.
     *
     * @param collection the entity's collection.
     * @param fileTable  the attachment's file table.
     * @param blobTable  the attachment's ledger of shared objects.
     * @param bucket     the bucket the objects are stored in.
     */
    private record Store(String collection, String fileTable, String blobTable, String bucket) {

    }
}
