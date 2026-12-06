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

package dev.daymor.ultimanexus.jvm.test.functional.spring.frontend;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;

import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

/**
 * Builds the multipart body a frontend test posts to an htmx upload.
 *
 * {@snippet :
 *
 * MultiValueMap<String, HttpEntity<?>> body = FrontendUploads.part(form.upload());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FrontendUploads {

    /** The multipart part the upload handler reads. */
    public static final String FILE_PART = "file";

    /** The sample image's width: wider than tall, so any declared shape crops it. */
    private static final int WIDTH = 96;

    /** The sample image's height. */
    private static final int HEIGHT = 64;

    private FrontendUploads() {

        // Not instantiable
    }

    /**
     * The multipart body carrying the sample file.
     *
     * @param  upload      what to send.
     * @return             the body, one {@code file} part.
     * @throws IOException when the sample image cannot be encoded.
     */
    public static MultiValueMap<String, HttpEntity<?>> part(final FrontendUpload upload) throws IOException {

        final HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.parseMediaType(upload.contentType()));
        headers
            .setContentDisposition(ContentDisposition.formData().name(FILE_PART).filename(upload.filename()).build());
        final MultiValueMap<String, HttpEntity<?>> parts = new LinkedMultiValueMap<>();
        parts.add(FILE_PART, new HttpEntity<>(new ByteArrayResource(content(upload)), headers));

        return parts;
    }

    private static byte[] content(final FrontendUpload upload) throws IOException {

        if (!upload.image()) {

            return "added through the edit page".getBytes(StandardCharsets.UTF_8);
        }
        final BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
        final ByteArrayOutputStream encoded = new ByteArrayOutputStream();
        ImageIO.write(image, upload.contentType().substring(upload.contentType().indexOf('/') + 1), encoded);

        return encoded.toByteArray();
    }
}
