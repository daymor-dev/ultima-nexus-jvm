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

package dev.daymor.ultimanexus.jvm.test.functional.spring.storefile;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

import dev.daymor.ultimanexus.jvm.test.functional.spring.client.HttpTestResult;

/**
 * Asserts an attachment download honours HTTP range requests.
 *
 * <p>
 * Kept apart from {@link FTStoreFileTest}, which covers the attachment life
 * cycle — upload, listing, download, delete. Ranges are a separate contract
 * with their own failure modes (an off-by-one boundary, a suffix range, an
 * unsatisfiable range, a malformed header) and they outnumber the life-cycle
 * assertions, so a single mixin made the life cycle the minority concern in a
 * file named for it.
 * </p>
 *
 * <p>
 * Extends {@code FTStoreFileTest} rather than duplicating its fixtures: a
 * ranged read needs a stored file, which only the upload helper there produces.
 * </p>
 *
 * {@snippet :
 *
 * class TrackFT implements FTStoreFileRangeTest {}
 * }
 *
 * @author Malcolm Rozé
 * @see    FTStoreFileTest
 * @since  0.9.0
 */
public interface FTStoreFileRangeTest extends FTStoreFileTest {

    /**
     * Asserts a ranged download answers 206 with only the requested bytes, the
     * matching {@code Content-Range}, and the range's own length.
     */
    @Test
    @DisplayName("A ranged download answers 206 with only the requested bytes")
    default void shouldServeRequestedBytesWhenRangeRequested() {

        final String idPath = createAndPersistEntityReturningIdPath();
        final String fileId = uploadFile(idPath);
        final int total = FILE_BODY.length();

        final HttpTestResult<byte[]> result = requestClient().get()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .header(RANGE, "bytes=0-" + (PREFIX_LENGTH - 1))
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PARTIAL_CONTENT)
            .expectBody()
            .returnResult();

        final String downloaded = FTStoreFileTest.asText(result.getResponseBody());
        final String contentRange = result.getResponseHeaders().getFirst(CONTENT_RANGE);

        Assertions.assertTrue(
            FILE_BODY.substring(0, PREFIX_LENGTH).equals(downloaded)
                && ("bytes 0-" + (PREFIX_LENGTH - 1) + '/' + total).equals(contentRange),
            () -> "ranged download did not serve the requested bytes: downloaded="
                + downloaded
                + " contentRange="
                + contentRange);
    }

    /**
     * Asserts a suffix range answers the object's trailing bytes, which is what a
     * player asks for when it reads a trailing metadata block.
     */
    @Test
    @DisplayName("A suffix range answers the trailing bytes")
    default void shouldServeTrailingBytesWhenSuffixRangeRequested() {

        final String idPath = createAndPersistEntityReturningIdPath();
        final String fileId = uploadFile(idPath);

        final byte[] body = requestClient().get()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .header(RANGE, "bytes=-" + SUFFIX_LENGTH)
            .exchange()
            .expectStatus()
            .isEqualTo(HttpStatus.PARTIAL_CONTENT)
            .expectBody()
            .returnResult()
            .getResponseBody();

        Assertions.assertEquals(FILE_BODY.substring(FILE_BODY.length() - SUFFIX_LENGTH), FTStoreFileTest.asText(body),
            "suffix range did not serve the trailing bytes");
    }

    /**
     * Asserts a whole-object download advertises range support, so a player knows
     * it may seek before it tries.
     */
    @Test
    @DisplayName("A whole-object download advertises Accept-Ranges")
    default void shouldAdvertiseRangeSupportWhenDownloadingWholeObject() {

        final String idPath = createAndPersistEntityReturningIdPath();
        final String fileId = uploadFile(idPath);

        final String acceptRanges = requestClient().get()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseHeaders()
            .getFirst(ACCEPT_RANGES);

        Assertions.assertEquals("bytes", acceptRanges, "a download should advertise that it accepts byte ranges");
    }

    /**
     * Asserts a range lying outside the object is refused with 416 rather than
     * silently answered with the whole of it.
     */
    @Test
    @DisplayName("A range outside the object answers 416")
    default void shouldRejectRangeLyingOutsideTheObject() {

        final String idPath = createAndPersistEntityReturningIdPath();
        final String fileId = uploadFile(idPath);

        final int status = unsatisfiableRangeResult(idPath, fileId).getStatus().value();

        Assertions.assertEquals(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE.value(), status,
            "a range outside the object should be refused with 416");
    }

    /**
     * Asserts the 416 names the object's real length, which is what lets a client
     * retry with a range that fits instead of guessing.
     */
    @Test
    @DisplayName("A 416 carries the object's length in Content-Range")
    default void shouldCarryObjectLengthWhenRangeIsUnsatisfiable() {

        final String idPath = createAndPersistEntityReturningIdPath();
        final String fileId = uploadFile(idPath);

        final String contentRange
            = unsatisfiableRangeResult(idPath, fileId).getResponseHeaders().getFirst(CONTENT_RANGE);

        Assertions.assertEquals("bytes */" + FILE_BODY.length(), contentRange,
            "a 416 should carry the object's length in Content-Range");
    }

    /**
     * Requests a range the object cannot satisfy and returns the raw exchange.
     *
     * @param  idPath the parent entity's id path segment
     * @param  fileId the file id to download
     * @return        the exchange result of the refused request
     */
    private HttpTestResult<byte[]> unsatisfiableRangeResult(final String idPath, final String fileId) {

        return requestClient().get()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .header(RANGE, "bytes=9000-9999")
            .exchange()
            .expectBody()
            .returnResult();
    }

    /**
     * Asserts a malformed range header is ignored rather than rejected, which is
     * what RFC 9110 requires so a broken client still receives its bytes.
     */
    @Test
    @DisplayName("A malformed Range header falls back to the whole object")
    default void shouldServeWholeObjectWhenRangeHeaderIsMalformed() {

        final String idPath = createAndPersistEntityReturningIdPath();
        final String fileId = uploadFile(idPath);

        final byte[] body = requestClient().get()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .header(RANGE, "furlongs=0-3")
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody();

        Assertions.assertEquals(FILE_BODY, FTStoreFileTest.asText(body),
            "a malformed Range header should fall back to the whole object");
    }
}
