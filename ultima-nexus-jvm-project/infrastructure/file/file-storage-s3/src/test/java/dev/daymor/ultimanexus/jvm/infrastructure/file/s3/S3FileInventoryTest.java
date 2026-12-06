/*
 * Copyright (C) 2026 daymor.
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

import java.time.Instant;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.DeleteObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectRequest;
import software.amazon.awssdk.services.s3.model.HeadObjectResponse;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Request;
import software.amazon.awssdk.services.s3.model.ListObjectsV2Response;
import software.amazon.awssdk.services.s3.model.NoSuchBucketException;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.model.S3Object;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObject;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

/**
 * Unit tests for {@link S3FileInventory}: it pages through a bucket lazily and translates the vendor's answers.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class S3FileInventoryTest {

    /** Sample bucket. */
    private static final String BUCKET = "tracks";

    /** Sample key. */
    private static final String KEY = "2026/a.mp3";

    /** The date every sample object carries. */
    private static final Instant WHEN = Instant.parse("2026-01-02T03:04:05Z");

    /** The token of the second page. */
    private static final String NEXT_PAGE = "page-2";

    /** The size of the last object of the paged listing. */
    private static final long THIRD_SIZE = 3L;

    /** The size of the listed sample object. */
    private static final long LISTED_SIZE = 42L;

    /** The size a head request answers. */
    private static final long HEAD_SIZE = 7L;

    /** The status of an absent object. */
    private static final int NOT_FOUND = 404;

    /** The status of a failing store. */
    private static final int SERVER_ERROR = 500;

    /** The mocked S3 client. */
    @Mock
    private S3Client client;

    @Test
    void listsEveryPageLazilyFollowingTheContinuationToken() {

        given(client.listObjectsV2(any(ListObjectsV2Request.class))).willReturn(ListObjectsV2Response.builder()
            .contents(object("a", 1L), object("b", 2L))
            .isTruncated(true)
            .nextContinuationToken(NEXT_PAGE)
            .build(), ListObjectsV2Response.builder().contents(object("c", THIRD_SIZE)).isTruncated(false).build());

        try (Stream<StoredObject> objects = new S3FileInventory(client).list(BUCKET)) {

            then(client).should(never()).listObjectsV2(any(ListObjectsV2Request.class));
            assertThat(objects.map(StoredObject::key).toList()).containsExactly("a", "b", "c");
        }
        final ArgumentCaptor<ListObjectsV2Request> requests = ArgumentCaptor.forClass(ListObjectsV2Request.class);

        then(client).should(times(2)).listObjectsV2(requests.capture());
        assertThat(requests.getAllValues()).extracting(ListObjectsV2Request::bucket).containsOnly(BUCKET);
        assertThat(requests.getAllValues()).extracting(ListObjectsV2Request::continuationToken)
            .containsExactly(null, NEXT_PAGE);
    }

    @Test
    void carriesSizeAndDate() {

        given(client.listObjectsV2(any(ListObjectsV2Request.class)))
            .willReturn(ListObjectsV2Response.builder().contents(object(KEY, LISTED_SIZE)).isTruncated(false).build());

        try (Stream<StoredObject> objects = new S3FileInventory(client).list(BUCKET)) {

            assertThat(objects.toList()).containsExactly(new StoredObject(KEY, LISTED_SIZE, WHEN));
        }
    }

    @Test
    void anUnknownBucketListsNothing() {

        given(client.listObjectsV2(any(ListObjectsV2Request.class))).willThrow(NoSuchBucketException.builder().build());

        try (Stream<StoredObject> objects = new S3FileInventory(client).list(BUCKET)) {

            assertThat(objects).isEmpty();
        }
    }

    @Test
    void vendorFailuresWhileListingBecomeStorageFailures() {

        given(client.listObjectsV2(any(ListObjectsV2Request.class))).willThrow(S3Exception.builder().build());

        try (Stream<StoredObject> objects = new S3FileInventory(client).list(BUCKET)) {

            assertThatThrownBy(objects::toList).isInstanceOf(FileStorageException.class);
        }
    }

    @Test
    void statDescribesObjectsThroughHeadRequests() {

        given(client.headObject(any(HeadObjectRequest.class)))
            .willReturn(HeadObjectResponse.builder().contentLength(HEAD_SIZE).lastModified(WHEN).build());

        assertThat(new S3FileInventory(client).stat(BUCKET, KEY)).contains(new StoredObject(KEY, HEAD_SIZE, WHEN));
    }

    @Test
    void statOfAnAbsentObjectIsEmpty() {

        given(client.headObject(any(HeadObjectRequest.class))).willThrow(NoSuchKeyException.builder().build());

        assertThat(new S3FileInventory(client).stat(BUCKET, KEY)).isEmpty();
    }

    @Test
    void statTreatsAnS3NotFoundStatusAsAbsent() {

        given(client.headObject(any(HeadObjectRequest.class)))
            .willThrow(S3Exception.builder().statusCode(NOT_FOUND).build());

        assertThat(new S3FileInventory(client).stat(BUCKET, KEY)).isEmpty();
    }

    @Test
    void statFailsOnAnyOtherVendorError() {

        given(client.headObject(any(HeadObjectRequest.class)))
            .willThrow(S3Exception.builder().statusCode(SERVER_ERROR).build());

        assertThatThrownBy(() -> new S3FileInventory(client).stat(BUCKET, KEY))
            .isInstanceOf(FileStorageException.class);
    }

    @Test
    void removeDeletesExactlyThatKey() {

        new S3FileInventory(client).remove(BUCKET, KEY);

        final ArgumentCaptor<DeleteObjectRequest> request = ArgumentCaptor.forClass(DeleteObjectRequest.class);

        then(client).should().deleteObject(request.capture());
        assertThat(request.getValue().bucket()).isEqualTo(BUCKET);
        assertThat(request.getValue().key()).isEqualTo(KEY);
    }

    @Test
    void removingFromUnknownBucketsChangesNothing() {

        given(client.deleteObject(any(DeleteObjectRequest.class))).willThrow(NoSuchBucketException.builder().build());

        new S3FileInventory(client).remove(BUCKET, KEY);

        then(client).should().deleteObject(any(DeleteObjectRequest.class));
    }

    @Test
    void removeFailsOnVendorErrors() {

        given(client.deleteObject(any(DeleteObjectRequest.class))).willThrow(S3Exception.builder().build());

        assertThatThrownBy(() -> new S3FileInventory(client).remove(BUCKET, KEY))
            .isInstanceOf(FileStorageException.class);
    }

    private static S3Object object(final String key, final long size) {

        return S3Object.builder().key(key).size(size).lastModified(WHEN).build();
    }
}
