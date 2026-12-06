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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Repeatable;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Opt-in file attachments for a generated CRUD entity.
 *
 * <p>
 * Presence of {@code @StoreFile} on the spec record (or class) wires the
 * generated stack with a file sub-resource: a generated
 * {@code {Entity}FileEntity} metadata table (id, owner id, storage key,
 * filename, content type, size), its Spring Data repository, and three
 * sub-resource endpoints on the entity's REST surface —
 * {@code POST /{id}/files} (multipart upload), {@code GET /{id}/files/{fileId}}
 * (streaming download), and {@code DELETE /{id}/files/{fileId}}. The bytes
 * themselves are streamed through the framework's
 * {@code FileStoragePort}; only the metadata is persisted alongside the
 * entity, so an entity keeps its full CRUD surface and gains attachments.
 * </p>
 *
 * <p>
 * The bare annotation ({@code @StoreFile} with no attributes) stores into a
 * bucket derived from the entity name, accepts any content type, and defers
 * the maximum upload size to {@code spring.servlet.multipart.max-file-size}.
 * The storage backend is chosen by the deployment, not by the annotation: the
 * default writes to the local filesystem under
 * {@code ultima-nexus.file.base-path}, and an S3-compatible object store takes
 * over by declaring its own {@code FileStoragePort} — the same entity is
 * therefore reusable across a filesystem-backed dev deployment and a
 * cloud-backed prod deployment without rebuild.
 * </p>
 *
 * <p>
 * <strong>An entity may declare several attachments</strong>, each with its own
 * {@link #name()}, content types and size limit. A track carrying both its audio
 * and its cover art needs two, of different kinds: one accepting a large audio
 * file, the other a small image. Declaring them separately is what lets each
 * carry its own rules — a single bucket holding both would have to accept the
 * looser of the two, so the image endpoint would accept a 200 MB upload and the
 * audio endpoint would accept a PNG.
 * </p>
 *
 * <p>
 * The name is the path segment, so {@code @StoreFile(name = "artwork")} is served
 * at {@code …/{id}/artwork}. It defaults to {@code files}, which is the path a
 * single unnamed attachment has always used — an entity declaring one
 * {@code @StoreFile} is unaffected by this.
 * </p>
 *
 * <p>
 * <strong>Server-computed attachments.</strong> An attachment declaring
 * {@link #derivedFrom()} is written by the server, never uploaded: whenever its
 * source attachment is stored, the {@link #derivation()} bean turns the source
 * into the derived files (the renditions of an image, a preview of a document),
 * and the framework stores them and records them against the same owner before
 * the upload is answered. It gets the read endpoints only — no upload, no delete
 * — and each derived file is read by its name at
 * {@code GET …/{id}/<name>/variants/{variant}}, so a screen asks for "this
 * record's small preview" without listing anything first. The commonest
 * derivation — resized copies of an image — needs no bean at all:
 * {@link #image()} declares the sizes, and the framework generates the
 * derivation and renders them. A derivation too slow for a client to wait for
 * declares {@code derive = Derive.IN_BACKGROUND}: the upload is answered once
 * the source is stored, and the derived files follow from a durable background
 * job whose progress is read at {@code GET …/{id}/<name>/derivation}.
 * </p>
 *
 * <p>
 * An uploaded attachment may name {@link #inspectors()}: beans that read the
 * upload before anything is stored, because a declared content type is only the
 * client's word. An inspector refusing the bytes answers {@code 415}, stores
 * nothing and inserts no row. {@link #single()} makes an attachment hold one
 * file — an upload replaces the previous one — served without a file id at
 * {@code GET …/{id}/<name>/current}.
 * </p>
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(bucket = "invoices")
 * public record Invoice(@Nullable UUID id, String number) {}
 * }
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(name = "audio", contentTypes = "audio/*", maxSize = "200MB")
 * @StoreFile(name = "artwork", contentTypes = "image/*", maxSize = "5MB")
 * public record Track(@Nullable UUID id, String title) {}
 * }
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(name = "artwork", maxSize = "5MB", single = true, inspectors = PngSignature.class)
 * @StoreFile(name = "artworkRendition", derivedFrom = "artwork", derivation = ArtworkRenditions.class)
 * public record Track(@Nullable UUID id, String title) {}
 * }
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(name = "photo", contentTypes = {
 *     "image/jpeg", "image/png"
 * }, maxSize = "20MB", single = true)
 * @StoreFile(name = "thumbnail", derivedFrom = "photo", image = @ImageRenditions(aspect = "1:1", sizes = 144))
 * public record Member(@Nullable UUID id, String name) {}
 * }
 *
 * {@snippet :
 * @GenerateStack
 * @StoreFile(name = "artwork", contentTypes = "image/png", maxSize = "5MB", single = true)
 * @StoreFile(
 *     name = "artworkBackdrop",
 *     derivedFrom = "artwork",
 *     derive = Derive.IN_BACKGROUND,
 *     image = @ImageRenditions(aspect = "16:9", sizes = 640))
 * public record Recording(@Nullable UUID id, String title) {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.CLASS)
@Repeatable(StoreFiles.class)
public @interface StoreFile {

    /**
     * The attachment's name, which is also its path segment.
     *
     * <p>
     * Defaults to {@code files}, the path a single unnamed attachment has always
     * used, so an entity declaring one {@code @StoreFile} keeps its existing
     * endpoints byte-identical. An entity declaring several must name each one:
     * two attachments resolving to the same segment would generate two endpoints
     * at one path, and the second would be unreachable.
     * </p>
     *
     * @return the attachment name and path segment
     */
    String name() default "files";

    /**
     * The logical bucket attachments are stored under.
     *
     * <p>
     * When empty (the default), the bucket is auto-derived from the entity
     * name (lower-snake-cased). The active {@code FileStoragePort} resolves
     * the bucket to a filesystem directory or a cloud container from
     * configuration; the annotation never names a path or a URL.
     * </p>
     *
     * @return the bucket name, or empty for auto-derivation
     */
    String bucket() default "";

    /**
     * The maximum accepted upload size, as a data-size string
     * (e.g. {@code "10MB"}).
     *
     * <p>
     * When empty (the default), no per-entity limit is emitted and the
     * effective ceiling is Spring's {@code spring.servlet.multipart.*}
     * configuration. A non-empty value rejects a larger upload with
     * {@code 413 Payload Too Large}.
     * </p>
     *
     * @return the maximum upload size, or empty for the servlet default
     */
    String maxSize() default "";

    /**
     * How a downloaded attachment is presented — rendered in place or saved
     * as a file.
     *
     * <p>
     * Defaults to {@link FileDisposition#AUTO}, which decides per file from
     * its stored content type: media and other browser-renderable types are
     * sent {@code inline}, everything else as an {@code attachment}. Set an
     * explicit value to override that for every file of this entity.
     * </p>
     *
     * @return the disposition policy for downloads
     */
    FileDisposition disposition() default FileDisposition.AUTO;

    /**
     * The accepted content types, as MIME strings
     * (e.g. {@code "application/pdf"}, {@code "image/*"}).
     *
     * <p>
     * When empty (the default), any content type is accepted. A non-empty
     * list rejects an upload whose type matches none of the entries with
     * {@code 415 Unsupported Media Type}.
     * </p>
     *
     * @return the accepted content types, or empty for any
     */
    String[] contentTypes() default {};

    /**
     * Whether the attachment holds one file.
     *
     * <p>
     * When {@code true}, storing a file replaces the one already attached — and the files derived from
     * it — so the owner always has exactly one, and the attachment gains a read that needs no file id,
     * {@code GET …/{id}/<name>/current}, answering with an {@code ETag} and {@code 304 Not Modified}
     * when the caller already holds that file. The replacement is recorded before the previous file is
     * removed, so a reader sees the old file or the new one and never neither. An attachment other
     * attachments are {@link #derivedFrom() derived from} must hold one file.
     * </p>
     *
     * @return whether an upload replaces the attached file.
     */
    boolean single() default false;

    /**
     * The name of the attachment this one is computed from, or empty for an uploaded attachment.
     *
     * <p>
     * A derived attachment is written by the server: whenever a file is stored in the source
     * attachment, the {@link #derivation()} — or, for {@link #image() image renditions}, the derivation
     * the framework generates — produces this attachment's files, which are stored and
     * recorded against the same owner before the upload is answered — or afterwards, when it
     * {@link #derive() derives in the background} — replacing the ones derived before. It has no
     * upload and no delete endpoint — the typed client and the generated screens offer none
     * either — and removing the source file removes them. Each derived file is read by its
     * name at {@code GET …/{id}/<name>/variants/{variant}}. The source must be declared on the same
     * entity and must hold one file.
     * </p>
     *
     * @return the source attachment's name, or empty when this attachment is uploaded.
     */
    String derivedFrom() default "";

    /**
     * When this derived attachment's files are computed: inside the upload of its source, or after it.
     *
     * <p>
     * {@link Derive#ON_UPLOAD}, the default, answers the upload once every derived file is stored, and
     * refuses a source the derivation cannot read with {@code 415}. {@link Derive#IN_BACKGROUND} answers
     * the upload as soon as the source is stored and current, then derives the files as a durable
     * background job — retried on failure, and superseded by a newer upload not yet derived. Until the job
     * has run, the derived files are simply absent: a read of one answers {@code 404}. The job's progress
     * is read at {@code GET …/{id}/<name>/derivation}, answering its state, attempts and last error. Valid
     * only with {@link #derivedFrom()}, and only when the application includes the framework's job queue.
     * </p>
     *
     * {@snippet :
     * @StoreFile(name = "poster", derivedFrom = "video", derive = Derive.IN_BACKGROUND,
     *     derivation = VideoPoster.class)
     * }
     *
     * @return when the derived files are computed.
     */
    Derive derive() default Derive.ON_UPLOAD;

    /**
     * The bean computing this attachment's files from its source.
     *
     * <p>
     * A derived attachment names either a derivation or {@link #image()}; neither is meaningful without
     * {@link #derivedFrom()}. The class must implement the framework's {@code FileDerivation} and be a
     * bean of the application. It runs before anything is stored, so a derivation that cannot read the
     * source refuses the upload with {@code 415 Unsupported Media Type} and nothing is kept — unless the
     * attachment {@link #derive() derives in the background}, where the same refusal fails the job
     * without a retry and leaves the stored source in place.
     * </p>
     *
     * @return the derivation bean type; {@code void.class} when the attachment is uploaded or renders
     *         {@link #image() image renditions}.
     */
    Class<?> derivation() default void.class;

    /**
     * Renders this derived attachment's files as resized copies of the image stored in its source.
     *
     * <p>
     * The alternative to a hand-written {@link #derivation()} for the commonest case: the framework
     * generates the derivation, and the deployment's image renderer decodes the source, crops it to the
     * declared aspect and encodes each size. Valid only with {@link #derivedFrom()}, whose source must
     * accept raster images only. See {@link ImageRenditions}.
     * </p>
     *
     * {@snippet :
     * // Declaration
     * @StoreFile(name = "thumb", derivedFrom = "cover", image = @ImageRenditions(sizes = {144, 512}))
     * }
     *
     * @return the renditions to render; the default, which lists no size, renders none.
     */
    ImageRenditions image() default @ImageRenditions(sizes = {});

    /**
     * The beans that check an upload's bytes before it is stored.
     *
     * <p>
     * Each class must implement the framework's {@code FileContentInspector} and be a bean of the
     * application. They run after the declared content type and size were accepted and before
     * anything is written: one refusing the bytes answers {@code 415 Unsupported Media Type}, stores
     * nothing and inserts no row. An inspected attachment, like one other attachments are derived
     * from, must declare {@link #maxSize()}, since its bytes are read whole.
     * </p>
     *
     * @return the inspector bean types, in the order they run; empty when none checks the bytes.
     */
    Class<?>[] inspectors() default {};

    /**
     * Whether files with identical bytes share one stored object.
     *
     * <p>
     * {@link Dedupe#CHECKSUM} hashes each upload with SHA-256 while it streams to the store, stores identical
     * content once, and counts the files referencing each object: deleting or replacing a file releases its
     * reference, and the object goes only with the last one. Two simultaneous uploads of the same bytes end
     * with one object and two references. The checksum is part of the file's metadata ({@code StoredFile}).
     * Renditions derived from a deduplicated source are derived per upload as before. An attachment gains a
     * ledger table and a nullable {@code content_hash} column in its file table, so an application enabling it
     * on existing data adds both and keeps its stored files, which simply are not shared. Valid only on an
     * uploaded attachment, on the blocking and the reactive stack alike.
     * </p>
     *
     * {@snippet :
     * // Declaration
     * @StoreFile(name = "audio", contentTypes = "audio/*", maxSize = "200MB", dedupe = Dedupe.CHECKSUM)
     * }
     *
     * @return whether identical content is stored once; {@link Dedupe#NONE} by default.
     */
    Dedupe dedupe() default Dedupe.NONE;
}
