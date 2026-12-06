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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import dev.daymor.ultimanexus.jvm.test.functional.spring.FTTestBase;

/**
 * Verifies the {@code @StoreFile} attachment life cycle of an entity: a file
 * uploaded to the parent resource is listed, downloaded byte-for-byte, then
 * deleted.
 *
 * <p>
 * The generator emits four endpoints under the parent path — {@code POST
 * {basePath}/{id}/files} to upload a multipart file (returning the created file
 * id), {@code GET {basePath}/{id}/files} to list what is attached, {@code GET
 * {basePath}/{id}/files/{fileId}} to stream one back, and {@code DELETE
 * {basePath}/{id}/files/{fileId}} to remove it. This suite creates the parent,
 * uploads a file, asserts the listing names it, asserts the download returns the
 * exact bytes and echoes the original filename in the
 * {@code Content-Disposition} header, then deletes it and asserts a subsequent
 * download is {@code 404}. The bytes cross the vendor-neutral file-storage seam
 * while only the metadata row persists.
 * </p>
 *
 * <p>
 * Range requests are asserted separately, by {@link FTStoreFileRangeTest}, which
 * extends this interface — so an entity implementing that one gets both.
 * </p>
 *
 * {@snippet :
 * import org.springframework.boot.test.context.SpringBootTest;
 *
 * @SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
 * @AutoConfigureRestTestClient
 * @Import(PostgresContainerTestConfig.class)
 * class DossierFT implements FTStoreFileTest {
 *
 *     @Override
 *     public String createAndPersistEntityReturningIdPath() {
 *
 *         return persistDossier().getId().toString();
 *     }
 *
 *     // ... other template methods inherited from FTTestBase
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    FTTestBase
 * @since  0.9.0
 */
public interface FTStoreFileTest extends FTTestBase {

    /** The path segment a single unnamed attachment is served at. */
    String DEFAULT_SEGMENT = "files";

    /** The owner-id template every attachment path is nested under. */
    String ID_PREFIX = "/{id}/";

    /**
     * Matches each attachment's id in the listing body, in the order it appears.
     *
     * <p>
     * Read positionally rather than through a JSON path on an element index,
     * because a path assertion passes whichever order the rows came back in —
     * which is the failure this suite exists to catch.
     * </p>
     */
    Pattern LISTED_ID = Pattern.compile("\"id\"\\s*:\\s*\"([^\"]+)\"");

    /** The multipart part name the upload endpoint reads the file from. */
    String FILE_PART = "file";

    /** The uploaded file's original name, echoed back on download. */
    String FILENAME = "attachment.txt";

    /** The content type a plain-text attachment is uploaded as. */
    String DEFAULT_CONTENT_TYPE = "text/plain";

    /** The uploaded file's text body, streamed back verbatim on download. */
    String FILE_BODY = "attachment-body-2026";

    /** The request header a ranged download is asked for with. */
    String RANGE = "Range";

    /** The response header naming the range a partial response carries. */
    String CONTENT_RANGE = "Content-Range";

    /** The response header advertising range support. */
    String ACCEPT_RANGES = "Accept-Ranges";

    /** The number of leading bytes the ranged download asks for. */
    int PREFIX_LENGTH = 4;

    /** The number of trailing bytes the suffix download asks for. */
    int SUFFIX_LENGTH = 5;

    /**
     * Persists a parent entity and returns its id path segment, so the suite can
     * attach, download and delete a file under it.
     *
     * @return the persisted parent entity's id path segment
     */
    String createAndPersistEntityReturningIdPath();

    /**
     * The path segment the attachment under test is served at.
     *
     * <p>
     * Defaults to {@code files}, the segment a single {@code @StoreFile} has always used. An entity
     * declaring several serves each under its own name, so a generated suite for one of those
     * overrides this — without it every request goes to a path that does not exist and the whole
     * suite fails on {@code 404} rather than on anything it was written to check.
     * </p>
     *
     * @return the segment.
     */
    default String getAttachmentSegment() {

        return DEFAULT_SEGMENT;
    }

    /**
     * The attachment collection path template appended to the base path.
     *
     * @return the template.
     */
    default String filesPath() {

        return ID_PREFIX + getAttachmentSegment();
    }

    /**
     * The single-attachment path template appended to the base path.
     *
     * @return the template.
     */
    default String fileByIdPath() {

        return ID_PREFIX + getAttachmentSegment() + "/{fileId}";
    }

    /**
     * The content type the uploaded probe file is sent as.
     *
     * <p>
     * Plain text by default, which any attachment accepting every type takes. An attachment
     * restricted by {@code contentTypes} rejects that with {@code 415}, so a generated suite for one
     * of those overrides this with a type the declaration accepts — otherwise every upload in the
     * suite is refused and the suite reports the restriction rather than the behaviour it tests.
     * </p>
     *
     * @return the content type.
     */
    default String getAttachmentContentType() {

        return DEFAULT_CONTENT_TYPE;
    }

    /**
     * The uploaded probe file's name.
     *
     * <p>
     * Its extension should match {@link #getAttachmentContentType()}: some stores and clients infer
     * a type from the name, and a mismatch between the two is a difference the test would carry into
     * every assertion about the stored metadata.
     * </p>
     *
     * @return the file name.
     */
    default String getAttachmentFilename() {

        return FILENAME;
    }

    /**
     * Asserts the attachment listing is what a caller reads the file ids from, and
     * that it orders stably.
     *
     * <p>
     * Ordering is asserted rather than merely the contents, because an unordered
     * select answers in whatever order the store happens to yield: a listing that
     * reshuffles between refreshes makes a UI's attachment list jump, and the
     * three backends each reach this endpoint through a different query.
     * </p>
     */
    @Test
    @DisplayName("The attachment listing names every stored file, and is the same on every read")
    default void shouldListEveryStoredFileInStableOrder() {

        final String idPath = createAndPersistEntityReturningIdPath();
        // A second record with its own attachment: a listing that forgot to filter by owner returns
        // every stored file, which a single-owner assertion cannot tell apart from a correct one.
        final String neighbourPath = createAndPersistEntityReturningIdPath();
        uploadFile(neighbourPath);

        final List<String> beforeUpload = listedFileIds(idPath);
        final String fileId = uploadFile(idPath);
        final List<String> listed = listedFileIds(idPath);
        final List<String> reread = listedFileIds(idPath);

        requestClient().delete()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .exchange()
            .expectStatus()
            .isNoContent();

        // One assertion over the whole life cycle: a record with no attachments of its own lists
        // nothing even while a neighbour has one, an uploaded file is named (which is how a caller
        // learns the id the other endpoints take), a second read answers identically — an unordered
        // listing would reshuffle between refreshes — and a deleted attachment leaves.
        Assertions.assertEquals(List.of(List.of(), List.of(fileId), List.of(fileId), List.of()),
            List.of(beforeUpload, listed, reread, listedFileIds(idPath)),
            () -> "attachment listing did not track this record's own stored files: " + listed);
    }

    /**
     * Returns the attachment ids the listing endpoint reports, in the order it
     * reports them.
     *
     * <p>
     * Read as a typed list rather than through a JSON path so the ORDER is
     * observable: a path assertion on an element index passes whichever way the
     * rows came back, which is exactly the failure this suite is checking for.
     * </p>
     *
     * @param  idPath the owning record's id path segment.
     * @return        the listed attachment ids, in listing order.
     */
    // Not private: the single-attachment suite reads the listing the same way.
    default List<String> listedFileIds(final String idPath) {

        final byte[] body = requestClient().get()
            .uri(getBasePath() + filesPath(), idPath)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody();

        if (body == null) {

            return List.of();
        }
        final List<String> ids = new ArrayList<>();
        final Matcher matcher = LISTED_ID.matcher(new String(body, StandardCharsets.UTF_8));

        while (matcher.find()) {

            ids.add(matcher.group(1));
        }
        return List.copyOf(ids);
    }

    /**
     * Asserts a download may be kept by the client but is revalidated on every use, and never stored by a
     * shared cache: a file is read by an authorised caller, and the revalidation re-checks that access.
     */
    @Test
    @DisplayName("A download is private to the caller and revalidated on every use")
    default void shouldLetClientKeepDownloadButRevalidateIt() {

        final String idPath = createAndPersistEntityReturningIdPath();
        final String fileId = uploadFile(idPath);

        final String cacheControl = downloadHeader(idPath, fileId, HttpHeaders.CACHE_CONTROL);

        Assertions.assertEquals("no-cache, private", cacheControl,
            "a download must be revalidated on every use and kept out of shared caches");
    }

    /**
     * Asserts a file uploaded to the parent resource downloads byte-for-byte with
     * its original filename, and is gone after a delete.
     */
    @Test
    @DisplayName("A stored file uploads, downloads verbatim, then 404s after delete")
    default void shouldUploadDownloadAndDeleteStoredFile() {

        final String idPath = createAndPersistEntityReturningIdPath();

        final String fileId = uploadFile(idPath);

        final String downloaded = downloadFile(idPath, fileId);
        final String disposition = downloadContentDisposition(idPath, fileId);

        requestClient().delete()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .exchange()
            .expectStatus()
            .isNoContent();

        requestClient().get()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .exchange()
            .expectStatus()
            .isNotFound();

        Assertions.assertTrue(FILE_BODY.equals(downloaded) && disposition.contains(getAttachmentFilename()),
            () -> "stored file did not round-trip: downloaded=" + downloaded + " contentDisposition=" + disposition);
    }

    /**
     * Asserts a browser-renderable stored file is sent {@code inline} so a
     * player or a browser tab renders it in place rather than downloading it.
     */
    @Test
    @DisplayName("A renderable stored file is sent inline")
    default void shouldSendInlineWhenContentTypeIsRenderable() {

        final String idPath = createAndPersistEntityReturningIdPath();
        final String fileId = uploadFile(idPath);

        final String disposition = downloadContentDisposition(idPath, fileId);

        Assertions.assertTrue(disposition.startsWith("inline"),
            () -> "renderable file was not sent inline: contentDisposition=" + disposition);
    }

    /**
     * Renders a response body as text, treating an absent body as empty.
     *
     * @param  body the raw response body, or {@code null}
     * @return      the body as a string, never {@code null}
     */
    // Not private: the range mixin extends this one and inherits it, and a private interface method
    // is invisible to a subinterface.
    static String asText(final byte @Nullable [] body) {

        if (body == null) {

            return "";
        }

        return new String(body, StandardCharsets.UTF_8);
    }

    /**
     * Uploads {@link #FILE_BODY} as a multipart file under the given parent and
     * returns the created file id.
     *
     * @param  idPath the parent entity's id path segment
     * @return        the created file id
     */
    // Not private, for the same reason as asText: a ranged read needs a stored file, and this is
    // the only helper that produces one.
    default String uploadFile(final String idPath) {

        final HttpHeaders partHeaders = new HttpHeaders();
        partHeaders.setContentType(MediaType.parseMediaType(getAttachmentContentType()));
        partHeaders.setContentDisposition(
            ContentDisposition.formData().name(FILE_PART).filename(getAttachmentFilename()).build());
        final HttpEntity<ByteArrayResource> filePart
            = new HttpEntity<>(new ByteArrayResource(FILE_BODY.getBytes(StandardCharsets.UTF_8)), partHeaders);
        final MultiValueMap<String, HttpEntity<?>> parts = new LinkedMultiValueMap<>();
        parts.add(FILE_PART, filePart);

        final byte[] body = requestClient().post()
            .uri(getBasePath() + filesPath(), idPath)
            .contentType(MediaType.MULTIPART_FORM_DATA)
            .body(parts)
            .exchange()
            .expectStatus()
            .isCreated()
            .expectBody()
            .returnResult()
            .getResponseBody();

        if (body == null) {

            return "";
        }
        return new String(body, StandardCharsets.UTF_8).replace("\"", "");
    }

    /**
     * Downloads the given file and returns its body as text.
     *
     * @param  idPath the parent entity's id path segment
     * @param  fileId the file id to download
     * @return        the downloaded body as a string
     */
    private String downloadFile(final String idPath, final String fileId) {

        final byte[] body = requestClient().get()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseBody();

        if (body == null) {

            return "";
        }
        return new String(body, StandardCharsets.UTF_8);
    }

    /**
     * Downloads the given file and returns its {@code Content-Disposition} header.
     *
     * @param  idPath the parent entity's id path segment
     * @param  fileId the file id to download
     * @return        the {@code Content-Disposition} header value, or {@code ""}
     */
    private String downloadContentDisposition(final String idPath, final String fileId) {

        return downloadHeader(idPath, fileId, HttpHeaders.CONTENT_DISPOSITION);
    }

    /**
     * Downloads the given file and returns one of the response's headers.
     *
     * @param  idPath the parent entity's id path segment
     * @param  fileId the file id to download
     * @param  name   the header's name
     * @return        the header's first value, or {@code ""} when the response has none
     */
    private String downloadHeader(final String idPath, final String fileId, final String name) {

        final String value = requestClient().get()
            .uri(getBasePath() + fileByIdPath(), idPath, fileId)
            .exchange()
            .expectStatus()
            .isOk()
            .expectBody()
            .returnResult()
            .getResponseHeaders()
            .getFirst(name);

        if (value == null) {

            return "";
        }
        return value;
    }
}
