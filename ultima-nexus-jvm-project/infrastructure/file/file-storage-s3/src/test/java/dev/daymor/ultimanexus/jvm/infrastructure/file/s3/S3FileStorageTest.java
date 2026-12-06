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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.GetObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadBucketRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.PutObjectRequest;
import software.amazon.awssdk.services.s3.model.S3Exception;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;

/**
 * Unit tests for {@link S3FileStorage} verifying request routing and
 * vendor-exception translation against a mocked S3 client.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class S3FileStorageTest {

    /** Sample bucket name. */
    private static final String BUCKET = "invoices";

    /** Sample object key. */
    private static final String KEY = "2026/inv-1.pdf";

    /** Sample content type. */
    private static final String CONTENT_TYPE = "application/pdf";

    /** Sample payload. */
    private static final String PAYLOAD = "hello world";

    /** The mocked S3 client. */
    @Mock
    private S3Client client;

    @Test
    void shouldOfferTheInventoryOfTheBucketsItReads() {

        final S3FileStorage storage = new S3FileStorage(client);

        given(client.headObject(any(HeadObjectRequest.class))).willThrow(NoSuchKeyException.builder().build());

        assertThat(storage.inventory().stat(BUCKET, KEY)).isEmpty();
    }

    @Test
    void shouldPutObjectWhenStoringWithKnownSize() {

        final S3FileStorage storage = new S3FileStorage(client);

        final FileRef ref = storage.store(request());

        then(client).should().headBucket(any(HeadBucketRequest.class));
        then(client).should().putObject(any(PutObjectRequest.class), any(RequestBody.class));
        assertThat(ref.key()).isEqualTo(KEY);
    }

    @Test
    void shouldCreateBucketWhenMissingOnStore() {

        willThrow(NoSuchBucketException.builder().build()).given(client).headBucket(any(HeadBucketRequest.class));
        final S3FileStorage storage = new S3FileStorage(client);

        storage.store(request());

        then(client).should().createBucket(anyConsumer());
        then(client).should().putObject(any(PutObjectRequest.class), any(RequestBody.class));
    }

    @Test
    void shouldTranslateMissingKeyWhenRetrieving() {

        given(client.getObject(any(GetObjectRequest.class))).willThrow(NoSuchKeyException.builder().build());
        final S3FileStorage storage = new S3FileStorage(client);

        assertThatThrownBy(() -> storage.retrieve(new FileRef(BUCKET, KEY)))
            .isInstanceOf(StoredObjectNotFoundException.class)
            .hasMessageContaining("not found");
    }

    @Test
    void shouldTranslateVendorErrorWhenStoreFails() {

        willThrow(S3Exception.builder().message("boom").build()).given(client)
            .putObject(any(PutObjectRequest.class), any(RequestBody.class));
        final S3FileStorage storage = new S3FileStorage(client);

        assertThatThrownBy(() -> storage.store(request())).isInstanceOf(FileStorageException.class)
            .hasMessageContaining("Failed to store object");
    }

    private static FileStorageRequest request() {

        final InputStream content = new ByteArrayInputStream(PAYLOAD.getBytes(StandardCharsets.UTF_8));
        return new FileStorageRequest(BUCKET, KEY, CONTENT_TYPE, content,
            (long) PAYLOAD.getBytes(StandardCharsets.UTF_8).length);
    }

    @SuppressWarnings("unchecked")
    private static <T> Consumer<T> anyConsumer() {

        return any(Consumer.class);
    }
}
