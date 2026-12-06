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

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.client.RestClient;

import dev.daymor.ultimanexus.jvm.application.contract.client.ClientCodec;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientException;
import dev.daymor.ultimanexus.jvm.application.contract.client.ClientFile;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredFile;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.client.DossierClient;
import dev.daymor.ultimanexus.jvm.example.spring.crud.customized.security.AuthenticatedFtTestConfig;
import dev.daymor.ultimanexus.jvm.infrastructure.client.rest.RestClientTransport;
import dev.daymor.ultimanexus.jvm.test.functional.spring.IsolatedPostgresContainerTestConfig;
import dev.daymor.ultimanexus.jvm.test.functional.spring.client.LocalServerRestClients;
import dev.daymor.ultimanexus.jvm.test.functional.spring.security.JwtTestFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

/**
 * End-to-end functional test for server-computed attachments on the blocking stack, driven through the
 * generated typed client: the dossier's {@code seal} holds one PNG checked by an inspector, and its
 * {@code sealPreview} thumbnails are derived from it by the server.
 *
 * <p>
 * Proves that an upload answered {@code 201} is one whose previews exist; that bytes which only claim
 * to be a PNG are refused with {@code 415} and leave neither a seal nor a preview behind; that a second
 * seal replaces the first and its previews; that the current seal and each preview are read without a
 * file id, revalidating with {@code 304}; that the typed client offers no write to the derived
 * attachment; and that removing the seal removes its previews.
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
class DossierSealFT {

    /** The logical service name the generated client targets. */
    private static final String SERVICE = "dossier";

    /** Header the framework's chain reads the bearer token from. */
    private static final String AUTHORIZATION = "Authorization";

    /** Roles the token carries: the application's chain authenticates every request. */
    private static final String[] TEST_ROLES = {
        "USER", "ADMIN", "PAYROLL", "FINANCE", "MANAGER"
    };

    /** The uploaded seal's name. */
    private static final String FILENAME = "seal.png";

    /** The seal's content type. */
    private static final String PNG_TYPE = "image/png";

    /** The side of the uploaded seal, in pixels. */
    private static final int SEAL_SIDE = 32;

    /** The status an upload the inspector refuses answers with. */
    private static final int UNSUPPORTED_MEDIA_TYPE = 415;

    /** The status a revalidation of an unchanged preview answers with. */
    private static final int NOT_MODIFIED = 304;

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
    void shouldRenderEveryPreviewBeforeAnsweringTheUpload() throws IOException {

        final DossierClient client = client();
        final UUID dossierId = createDossier(client);
        client.uploadSealFile(dossierId, seal(png()));

        assertThat(List.of(widthOf(client.downloadSealPreviewVariant(dossierId, SealPreviews.SMALL)),
            widthOf(client.downloadSealPreviewVariant(dossierId, SealPreviews.LARGE))))
            .as("an upload answered 201 is one whose previews exist")
            .containsExactly(SealPreviews.SMALL_SIDE, SealPreviews.LARGE_SIDE);
    }

    @Test
    void shouldServeTheCurrentSealWithoutItsId() throws IOException {

        final DossierClient client = client();
        final UUID dossierId = createDossier(client);
        final byte[] png = png();
        client.uploadSealFile(dossierId, seal(png));

        try (ClientFile current = client.downloadCurrentSealFile(dossierId)) {

            assertThat(current.content().readAllBytes()).isEqualTo(png);
        }
    }

    @Test
    void shouldReplaceTheSealAndItsPreviewsWhenAnotherIsUploaded() throws IOException {

        final DossierClient client = client();
        final UUID dossierId = createDossier(client);
        client.uploadSealFile(dossierId, seal(png()));
        final List<UUID> firstPreviews = idsOf(client.listSealPreviewFiles(dossierId));
        final UUID secondId = client.uploadSealFile(dossierId, seal(png()));

        final List<UUID> secondPreviews = idsOf(client.listSealPreviewFiles(dossierId));

        assertThat(List.of(idsOf(client.listSealFiles(dossierId)), secondPreviews.size(),
            secondPreviews.stream().noneMatch(firstPreviews::contains)))
            .as("the seal holds one file, and the previews derived from a replaced seal go with it")
            .containsExactly(List.of(secondId), 2, true);
    }

    @Test
    void shouldRefuseBytesThatAreNotPngAndKeepNothing() throws IOException {

        final DossierClient client = client();
        final UUID dossierId = createDossier(client);

        try (ClientFile impostor = seal("not a picture".getBytes(StandardCharsets.UTF_8))) {

            final Throwable refusal = catchThrowable(() -> client.uploadSealFile(dossierId, impostor));

            assertThat(
                List.of(statusOf(refusal), client.listSealFiles(dossierId), client.listSealPreviewFiles(dossierId)))
                .as("the declared type is only the client's word; a refused upload keeps nothing")
                .containsExactly(UNSUPPORTED_MEDIA_TYPE, List.of(), List.of());
        }
    }

    @Test
    void shouldAnswerNotModifiedWhenThePreviewIsUnchanged() throws IOException {

        final DossierClient client = client();
        final UUID dossierId = createDossier(client);
        client.uploadSealFile(dossierId, seal(png()));
        final RestClient http = LocalServerRestClients.builder()
            .baseUrl(serverUrl() + "/api/dossiers/" + dossierId + "/sealPreview/variants/")
            .defaultHeader(AUTHORIZATION, bearer())
            .build();
        final String tag = http.get().uri(SealPreviews.SMALL).retrieve().toEntity(byte[].class).getHeaders().getETag();

        final int status = http.get()
            .uri(SealPreviews.SMALL)
            .header(HttpHeaders.IF_NONE_MATCH, tag)
            .retrieve()
            .toBodilessEntity()
            .getStatusCode()
            .value();

        assertThat(status).isEqualTo(NOT_MODIFIED);
    }

    @Test
    void shouldOfferNoWriteToTheDerivedAttachment() {

        assertThat(List.of(DossierClient.class.getMethods()).stream().map(Method::getName))
            .as("only the server writes the previews, so the client can only read them")
            .contains("downloadSealPreviewVariant", "listSealPreviewFiles")
            .doesNotContain("uploadSealPreviewFile", "deleteSealPreviewFile");
    }

    @Test
    void shouldRemoveThePreviewsWithTheirSeal() throws IOException {

        final DossierClient client = client();
        final UUID dossierId = createDossier(client);
        final UUID sealId = client.uploadSealFile(dossierId, seal(png()));

        client.deleteSealFile(dossierId, sealId);

        assertThat(client.listSealPreviewFiles(dossierId)).as("files derived from a removed seal go with it").isEmpty();
    }

    private static UUID createDossier(final DossierClient client) {

        return client.save(DossierEntity.builder().reference("DOS-SEAL").build()).getId();
    }

    private static int statusOf(final Throwable refusal) {

        if (refusal instanceof final ClientException exception) {

            return exception.status();
        }
        return 0;
    }

    private static List<UUID> idsOf(final List<StoredFile> files) {

        return files.stream().map(StoredFile::id).toList();
    }

    private static ClientFile seal(final byte[] bytes) {

        return ClientFile.of(FILENAME, PNG_TYPE, new ByteArrayInputStream(bytes), bytes.length);
    }

    private static byte[] png() throws IOException {

        final BufferedImage image = new BufferedImage(SEAL_SIDE, SEAL_SIDE, BufferedImage.TYPE_INT_RGB);
        image.setRGB(0, 0, UUID.randomUUID().hashCode());
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, "png", encoded);

        return encoded.toByteArray();
    }

    private static int widthOf(final ClientFile file) throws IOException {

        try (file) {

            return ImageIO.read(file.content()).getWidth();
        }
    }

    private DossierClient client() {

        return new DossierClient(
            new RestClientTransport(LocalServerRestClients.builder().defaultHeader(AUTHORIZATION, bearer()), codec,
                Map.of(SERVICE, serverUrl() + "/api")));
    }

    private String serverUrl() {

        return "http://localhost:" + port;
    }

    private String bearer() {

        return "Bearer " + jwtTestFactory.mintForRoles(TEST_ROLES);
    }
}
