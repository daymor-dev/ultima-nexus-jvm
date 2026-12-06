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

package dev.daymor.ultimanexus.jvm.infrastructure.file.s3.reactive;

import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Flow;
import java.util.stream.Stream;

import com.adobe.testing.s3mock.testcontainers.S3MockContainer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3AsyncClient;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileInventoryPort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.ReactiveFileStorageRequest;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Integration test proving {@link ReactiveS3FileStorage} performs a full
 * non-blocking store, stream, and delete round-trip against a real
 * S3-compatible object store — an S3Mock container standing in for any S3
 * provider — through the AWS SDK v2 async client.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class ReactiveS3FileStorageIT {

    /** The S3Mock release serving the S3-compatible endpoint under test. */
    private static final String S3MOCK_VERSION = "5.2.3";

    /** S3Mock accepts any credentials; the SDK still has to sign with some. */
    private static final String CREDENTIAL = "test";

    /** Bucket the backend auto-creates on first write. */
    private static final String BUCKET = "manifests";

    /** Object key exercised by the round-trip. */
    private static final String KEY = "2026/manifest-1.txt";

    /** Content type stored with the object. */
    private static final String CONTENT_TYPE = "text/plain";

    /** Payload written then read back. */
    private static final String PAYLOAD = "hello reactive object store";

    /** The bucket the inventory test fills. */
    private static final String INVENTORY_BUCKET = "inventory";

    /** More objects than one page of a listing holds. */
    private static final int INVENTORY_OBJECTS = 1005;

    /** The key the inventory test describes and removes. */
    private static final String PRESENT_KEY = "k/7";

    /** The bytes of every object of the inventory test. */
    private static final byte[] SMALL_OBJECT = "abc".getBytes(StandardCharsets.UTF_8);

    /** The running S3Mock container. */
    private final S3MockContainer s3 = new S3MockContainer(S3MOCK_VERSION);

    /** The backend under test, wired to the container's endpoint. */
    private ReactiveS3FileStorage storage;

    /** The async client held open for cleanup. */
    private S3AsyncClient client;

    @BeforeAll
    void startContainer() {

        s3.start();
        client = S3AsyncClient.builder()
            .endpointOverride(URI.create(s3.getHttpEndpoint()))
            .region(Region.US_EAST_1)
            .credentialsProvider(StaticCredentialsProvider.create(AwsBasicCredentials.create(CREDENTIAL, CREDENTIAL)))
            .forcePathStyle(true)
            .build();
        storage = new ReactiveS3FileStorage(client);
    }

    @AfterAll
    void stopContainer() {

        if (client != null) {

            client.close();
        }
        s3.stop();
    }

    @Test
    void shouldRoundTripObjectAgainstRealStore() {

        final FileRef ref = block(storage.store(request()));

        assertThat(ref.bucket()).isEqualTo(BUCKET);

        final ReactiveFileContent content = block(storage.retrieve(ref));

        assertThat(content.contentType()).isEqualTo(CONTENT_TYPE);
        assertThat(readAll(content)).isEqualTo(PAYLOAD);

        JdkFlowAdapter.flowPublisherToFlux(storage.delete(ref)).then().block();

        assertThatThrownBy(() -> block(storage.retrieve(ref))).isInstanceOf(FileStorageException.class)
            .hasMessageContaining("not found");
    }

    @Test
    void shouldListDescribeAndRemoveObjectsAcrossPages() {

        for (int i = 0; i < INVENTORY_OBJECTS; i++) {

            block(storage.store(smallObject(INVENTORY_BUCKET, "k/" + i)));
        }
        final FileInventoryPort inventory = storage.inventory();

        try (Stream<StoredObject> listed = inventory.list(INVENTORY_BUCKET)) {

            assertThat(listed.map(StoredObject::key)).hasSize(INVENTORY_OBJECTS).doesNotHaveDuplicates();
        }
        assertThat(inventory.stat(INVENTORY_BUCKET, PRESENT_KEY))
            .hasValueSatisfying(object -> assertThat(object.size()).isEqualTo(SMALL_OBJECT.length));
        assertThat(inventory.stat(INVENTORY_BUCKET, "k/none")).isEmpty();

        inventory.remove(INVENTORY_BUCKET, PRESENT_KEY);
        inventory.remove(INVENTORY_BUCKET, PRESENT_KEY);

        assertThat(inventory.stat(INVENTORY_BUCKET, PRESENT_KEY)).isEmpty();
        assertThat(inventory.stat(INVENTORY_BUCKET, "k/8")).isPresent();

        try (Stream<StoredObject> none = inventory.list("never-created")) {

            assertThat(none).isEmpty();
        }
    }

    private static ReactiveFileStorageRequest smallObject(final String bucket, final String key) {

        return new ReactiveFileStorageRequest(bucket, key, CONTENT_TYPE,
            JdkFlowAdapter.publisherToFlowPublisher(Mono.just(ByteBuffer.wrap(SMALL_OBJECT.clone()))),
            (long) SMALL_OBJECT.length);
    }

    private static ReactiveFileStorageRequest request() {

        final ByteBuffer payload = ByteBuffer.wrap(PAYLOAD.getBytes(StandardCharsets.UTF_8));
        final Flow.Publisher<ByteBuffer> content = JdkFlowAdapter.publisherToFlowPublisher(Mono.just(payload));
        return new ReactiveFileStorageRequest(BUCKET, KEY, CONTENT_TYPE, content,
            (long) PAYLOAD.getBytes(StandardCharsets.UTF_8).length);
    }

    private static String readAll(final ReactiveFileContent content) {

        final Flux<ByteBuffer> flux = JdkFlowAdapter.flowPublisherToFlux(content.content());
        final StringBuilder builder = new StringBuilder();
        flux.toIterable().forEach(buffer -> builder.append(StandardCharsets.UTF_8.decode(buffer)));
        return builder.toString();
    }

    private static <T> T block(final Flow.Publisher<T> publisher) {

        return JdkFlowAdapter.flowPublisherToFlux(publisher).next().block();
    }
}
