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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.batch.file;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.io.Resource;
import org.springframework.core.io.WritableResource;
import org.springframework.mock.web.MockMultipartFile;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link BatchFileResource} verifying the import staging, the
 * export upload-on-close, and the readable resource spool-to-temp behaviour
 * against a mocked {@link FileStoragePort}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class BatchFileResourceTest {

    /** The staging bucket used across the cases. */
    private static final String BUCKET = "ultima-nexus-batch";

    /** The stored payload used across the cases. */
    private static final byte[] PAYLOAD = "reference,amount\nA-1,10".getBytes(StandardCharsets.UTF_8);

    /** The CSV content type used across the cases. */
    private static final String CSV = "text/csv";

    /** The export storage key used across the cases. */
    private static final String EXPORT_KEY = "export-key";

    /** The mocked storage port. */
    @Mock
    private FileStoragePort fileStoragePort;

    @Test
    void shouldStoreUploadUnderBucketWhenStaging(@TempDir final Path stagingDir) {

        final BatchFileResource bridge = new BatchFileResource(fileStoragePort, BUCKET, stagingDir);
        final MockMultipartFile upload = new MockMultipartFile("file", "orders.csv", CSV, PAYLOAD);

        final String key = bridge.stage(upload);

        final ArgumentCaptor<FileStorageRequest> request = ArgumentCaptor.forClass(FileStorageRequest.class);
        then(fileStoragePort).should().store(request.capture());
        assertThat(request.getValue().bucket()).isEqualTo(BUCKET);
        assertThat(request.getValue().key()).isEqualTo(key);
        assertThat(request.getValue().contentType()).isEqualTo(CSV);
    }

    @Test
    void shouldSpoolStoredObjectToTempFileWhenResolvingReadable(@TempDir final Path stagingDir) throws IOException {

        given(fileStoragePort.retrieve(any()))
            .willReturn(new FileContent(new ByteArrayInputStream(PAYLOAD), CSV, (long) PAYLOAD.length));
        final BatchFileResource bridge = new BatchFileResource(fileStoragePort, BUCKET, stagingDir);

        final Resource resource = bridge.readable("some-key");

        assertThat(resource.getInputStream().readAllBytes()).isEqualTo(PAYLOAD);
    }

    @Test
    void shouldUploadThroughPortWhenWritableStreamClosed(@TempDir final Path stagingDir) throws IOException {

        final byte[][] uploaded = new byte[1][];
        final String[] uploadedKey = new String[1];
        given(fileStoragePort.store(any())).willAnswer(invocation -> {

            final FileStorageRequest request = invocation.getArgument(0);
            uploadedKey[0] = request.key();
            uploaded[0] = request.content().readAllBytes();
            return null;
        });
        final BatchFileResource bridge = new BatchFileResource(fileStoragePort, BUCKET, stagingDir);
        final WritableResource resource = bridge.writable(EXPORT_KEY);

        try (OutputStream out = resource.getOutputStream()) {

            out.write(PAYLOAD);
        }

        assertThat(uploadedKey[0]).isEqualTo(EXPORT_KEY);
        assertThat(uploaded[0]).isEqualTo(PAYLOAD);
        assertThat(Files.exists(stagingDir.resolve(EXPORT_KEY))).isFalse();
    }
}
