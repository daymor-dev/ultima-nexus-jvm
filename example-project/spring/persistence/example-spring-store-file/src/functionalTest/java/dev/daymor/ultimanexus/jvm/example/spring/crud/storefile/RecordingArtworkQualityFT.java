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

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.resttestclient.autoconfigure.AutoConfigureRestTestClient;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.MediaType;
import org.springframework.http.client.MultipartBodyBuilder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.client.RestTestClient;

import dev.daymor.ultimanexus.jvm.application.contract.file.ImageRenditionPort;
import dev.daymor.ultimanexus.jvm.test.file.image.FfmpegPrecondition;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.BDDMockito.then;

/**
 * Proves the rendition quality can be overridden per deployment, without a
 * change to the declaration.
 *
 * <p>
 * The declaration fixes the default quality in the generated source; the
 * property {@code ultima-nexus.file.image.renditions.recording.artwork-rendition.quality}
 * overrides it when the application starts. The test uploads a cover under the
 * override and checks the renderer was asked for exactly that quality, with the
 * real renderer still doing the work. That the renderer honours the quality it
 * is given is the renderer's own integration test.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@AutoConfigureRestTestClient
@TestPropertySource(properties = {
    "ultima-nexus.security.filter-chain.enabled=false",
    "ultima-nexus.file.image.renditions.recording.artwork-rendition.quality=" + RecordingArtworkQualityFT.OVERRIDDEN
})
@ActiveProfiles("test")
class RecordingArtworkQualityFT {

    /** The quality the deployment overrides the declared one with. */
    static final int OVERRIDDEN = 40;

    /** The prefix of one recording's address. */
    private static final String PATH = "/api/recordings/";

    /** The uploaded cover's filename. */
    private static final String COVER_NAME = "cover.png";

    /** The uploaded cover's width and height. */
    private static final int COVER_SIDE = 64;

    /** The HTTP test client bound to the running server. */
    @Autowired
    private RestTestClient client;

    /** The real renderer, watched for the specification it is asked to render. */
    @MockitoSpyBean
    private ImageRenditionPort renderer;

    @BeforeAll
    static void requireFfmpeg() {

        FfmpegPrecondition.requireFfmpeg();
    }

    @Test
    void shouldRenderAtTheQualityTheDeploymentSets() throws IOException {

        final UUID recordingId = createRecording();
        final MultipartBodyBuilder cover = new MultipartBodyBuilder();
        cover.part("file", new NamedCover(png())).filename(COVER_NAME).contentType(MediaType.IMAGE_PNG);

        client.post()
            .uri(PATH + recordingId + "/artwork")
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(cover.build())
            .exchange()
            .expectStatus()
            .isCreated();

        then(renderer).should().render(any(), argThat(spec -> spec.quality() == OVERRIDDEN));
    }

    private UUID createRecording() {

        final Map<?,
            ?> created = Objects.requireNonNull(client.post()
                .uri("/api/recordings")
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("title", "Quality story"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(Map.class)
                .returnResult()
                .getResponseBody());

        return UUID.fromString(String.valueOf(created.get("id")));
    }

    private static byte[] png() throws IOException {

        final BufferedImage image = new BufferedImage(COVER_SIDE, COVER_SIDE, BufferedImage.TYPE_INT_RGB);
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, "png", encoded);

        return encoded.toByteArray();
    }

    /**
     * A byte-array resource that reports a filename, so the multipart part carries one.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private static final class NamedCover extends ByteArrayResource {

        /**
         * Creates a named resource over the given bytes.
         *
         * @param bytes the file bytes.
         */
        NamedCover(final byte[] bytes) {

            super(bytes);
        }

        @Override
        public String getFilename() {

            return COVER_NAME;
        }
    }
}
