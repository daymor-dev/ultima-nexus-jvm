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

package dev.daymor.ultimanexus.jvm.example.spring.crud.customized;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientTransport;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.client.DossierClient;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * End-to-end functional test proving the framework-generated typed client's file
 * methods upload, stream back, and delete a {@code @StoreFile} attachment.
 *
 * <p>
 * The application boots with its full generated stack for {@code Dossier}. The
 * test wires the generated {@code DossierClient} against a live server and drives
 * {@code uploadFile} / {@code downloadFile} / {@code deleteFile} entirely through
 * the typed client — never hand-writing a multipart request. A successful
 * round-trip proves the generated file methods target the right verbs and paths
 * and stream a neutral {@code ClientFile} both ways over the vendor-neutral
 * {@code ClientTransport}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import({
    IsolatedPostgresContainerTestConfig.class, AuthenticatedFtTestConfig.class
})
@ActiveProfiles("test")
class DossierFileClientFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "dossier";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN", "PAYROLL", "FINANCE", "MANAGER"
    };

    /** The not-found status expected after the attachment is deleted. */
    private static final int NOT_FOUND = 404;

    /** The uploaded file's name. */
    private static final String FILENAME = "deliveryNote.txt";

    /** The uploaded file's content type. */
    private static final String CONTENT_TYPE = "text/plain";

    /** The uploaded file's bytes. */
    private static final byte[] CONTENT = "typed-client-file-2026".getBytes(StandardCharsets.UTF_8);

    /** The 415 an undeclared content type answers with. */
    private static final int UNSUPPORTED_MEDIA_TYPE = 415;

    /** The 413 an upload past the ceiling answers with. */
    private static final int CONTENT_TOO_LARGE = 413;

    /** Twice the declared 1KB ceiling, so the refusal is unambiguous. */
    private static final int OVERSIZED_BYTES = 2048;

    /** The live server port the application bound to. */
    @LocalServerPort
    private int port;

    /** The application's Jackson-backed client codec. */
    @Autowired
    private ClientCodec codec;

    /** Mints the bearer token the framework's chain validates. */
    @Autowired
    private JwtTestFactory jwtTestFactory;

    @Test
    void shouldUploadDownloadAndDeleteThroughGeneratedFileMethods() throws IOException {

        final DossierClient client = new DossierClient(transport());
        final UUID dossierId = client.save(DossierEntity.builder().reference("DOS-CLIENT-1").build()).getId();

        final UUID fileId = client.uploadFile(dossierId,
            ClientFile.of(FILENAME, CONTENT_TYPE, new ByteArrayInputStream(CONTENT), CONTENT.length));

        assertThat(fileId).as("uploadFile returns the created file id").isNotNull();

        try (ClientFile downloaded = client.downloadFile(dossierId, fileId)) {

            assertThat(downloaded.filename()).as("downloadFile echoes the filename").isEqualTo(FILENAME);
            assertThat(downloaded.content().readAllBytes()).as("downloadFile streams the uploaded bytes")
                .isEqualTo(CONTENT);
        }

        client.deleteFile(dossierId, fileId);

        assertThatThrownBy(() -> client.downloadFile(dossierId, fileId).close())
            .as("downloadFile after delete raises a 404 client exception")
            .isInstanceOfSatisfying(ClientException.class,
                exception -> assertThat(exception.status()).isEqualTo(NOT_FOUND));
    }

    @Test
    void shouldRefuseAnUploadWhoseContentTypeIsNotDeclared() {

        // Arrange — the entity declares text/plain and application/pdf.
        final DossierClient client = new DossierClient(transport());
        final UUID dossierId = client.save(DossierEntity.builder().reference("DOS-TYPE-1").build()).getId();

        // Act + Assert — the declared list is enforced by the endpoint, not only offered to a picker.
        assertThatThrownBy(() -> client.uploadFile(dossierId,
            ClientFile.of("payload.html", "text/html", new ByteArrayInputStream(CONTENT), CONTENT.length)))
            .as("an undeclared content type is refused with 415")
            .isInstanceOfSatisfying(ClientException.class,
                exception -> assertThat(exception.status()).isEqualTo(UNSUPPORTED_MEDIA_TYPE));
    }

    @Test
    void shouldRefuseAnUploadLargerThanTheDeclaredMaximum() {

        // Arrange — the entity declares a 1KB ceiling.
        final DossierClient client = new DossierClient(transport());
        final UUID dossierId = client.save(DossierEntity.builder().reference("DOS-SIZE-1").build()).getId();
        final byte[] oversized = new byte[OVERSIZED_BYTES];
        Arrays.fill(oversized, (byte) 'x');

        // Act + Assert
        assertThatThrownBy(() -> client.uploadFile(dossierId,
            ClientFile.of(FILENAME, CONTENT_TYPE, new ByteArrayInputStream(oversized), oversized.length)))
            .as("an upload past the ceiling is refused with 413")
            .isInstanceOfSatisfying(ClientException.class,
                exception -> assertThat(exception.status()).isEqualTo(CONTENT_TOO_LARGE));
    }

    private ClientTransport transport() {

        return new RestClientTransport(
            LocalServerRestClients.builder()
                .defaultHeader(AUTHORIZATION, "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES)),
            codec, Map.of(SERVICE, "http://localhost:" + port + "/api"));
    }
}
