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

package dev.daymor.ultimanexus.jvm.infrastructure.file.s3;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;

import com.adobe.testing.s3mock.testcontainers.S3MockContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test proving {@link S3FileStorage} performs a full store, stream,
 * and delete round-trip against a real S3-compatible object store — an S3Mock
 * container standing in for any S3 provider.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class S3FileStorageIT {

    /** The S3Mock release serving the S3-compatible endpoint under test. */
    private static final String S3MOCK_VERSION = "5.2.3";

    /** S3Mock accepts any credentials; the SDK still has to sign with some. */
    private static final String CREDENTIAL = "test";

    /** Bucket the backend auto-creates on first write. */
    private static final String BUCKET = "invoices";

    /** Object key exercised by the round-trip. */
    private static final String KEY = "2026/inv-1.pdf";

    /** Content type stored with the object. */
    private static final String CONTENT_TYPE = "application/pdf";

    /** Payload written then read back. */
    private static final String PAYLOAD = "hello object store";

    /** The running S3Mock container. */
    private final S3MockContainer s3 = new S3MockContainer(S3MOCK_VERSION);

    /** The backend under test, wired to the container's endpoint. */
    private S3FileStorage storage;

    /** The client held open for cleanup. */
    private S3Client client;

    @BeforeAll
    void startContainer() {

        s3.start();
        client = S3Client.builder()
            .endpointOverride(URI.create(s3.getHttpEndpoint()))
            .region(Region.US_EAST_1)
            .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(CREDENTIAL, CREDENTIAL)))
            .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
            .build();
        storage = new S3FileStorage(client);
    }

    @AfterAll
    void stopContainer() {

        if (client != null) {

            client.close();
        }
        s3.stop();
    }

    @Test
    void shouldRoundTripObjectAgainstRealStore() throws IOException {

        final FileRef ref = storage.store(request());

        assertThat(ref.bucket()).isEqualTo(BUCKET);

        try (FileContent content = storage.retrieve(ref)) {

            assertThat(content.contentType()).isEqualTo(CONTENT_TYPE);
            assertThat(new String(content.content().readAllBytes(), StandardCharsets.UTF_8)).isEqualTo(PAYLOAD);
        }

        storage.delete(ref);

        assertThatThrownBy(() -> storage.retrieve(ref)).isInstanceOf(FileStorageException.class)
            .hasMessageContaining("not found");
    }

    private static FileStorageRequest request() {

        final byte[] bytes = PAYLOAD.getBytes(StandardCharsets.UTF_8);
        return FileStorageRequest.of(BUCKET, KEY, CONTENT_TYPE, new ByteArrayInputStream(bytes));
    }
}
