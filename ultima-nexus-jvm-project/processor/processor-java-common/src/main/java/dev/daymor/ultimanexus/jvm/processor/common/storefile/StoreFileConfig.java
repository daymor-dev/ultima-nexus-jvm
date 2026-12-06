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

package dev.daymor.ultimanexus.jvm.processor.common.storefile;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;

/**
 * Resolved per-entity file-attachment configuration read from the
 * {@code @StoreFile} annotation.
 *
 * <p>
 * Drives whether the framework emits the {@code {Entity}FileEntity}
 * metadata table, its repository, and the file sub-resource endpoints.
 * Returns {@link #disabled()} when no {@code @StoreFile} annotation is
 * present on the source type — every file artefact emission is then
 * skipped.
 * </p>
 *
 * <p>
 * The {@link #bucket()} string is the raw annotation value (empty when the
 * user left it at default — the generator then derives it from the entity
 * name). The {@link #maxSize()} string is the raw annotation value (empty
 * for the servlet default). {@link #contentTypes()} is empty when any type
 * is accepted, iteration order preserved.
 * </p>
 *
 * {@snippet :
 * StoreFileConfig config = SourceStoreFileConfigReader.resolve(typeElement);
 *
 * if (config.enabled()) {
 *
 *     // emit {Entity}FileEntity, its repository, and the file endpoints
 * }
 * }
 *
 * @param  enabled      whether {@code @StoreFile} is present on the source
 *                      entity. When {@code false} every other field is
 *                      meaningless and no file artefact is emitted.
 * @param  name         the attachment's name, which is also its path
 *                      segment; {@code files} for a single unnamed
 *                      attachment, which is the path one has always used.
 * @param  bucket       the raw {@code bucket} annotation value; empty when
 *                      the user did not set it and the generator should
 *                      derive it from the entity name.
 * @param  maxSize      the raw {@code maxSize} annotation value; empty when
 *                      the user did not set it and the servlet default
 *                      applies.
 * @param  contentTypes the accepted content types; empty when any type is
 *                      accepted, iteration order preserved.
 * @param  disposition  how a download is presented to the client; defaults
 *                      to deciding per file from its stored content type.
 * @param  role         who writes the attachment's files and how many it
 *                      holds; {@link AttachmentRole#uploaded()} for a plain
 *                      attachment clients upload to.
 * @author              Malcolm Rozé
 * @see                 SourceStoreFileConfigReader
 * @see                 dev.daymor.ultimanexus.jvm.annotation.StoreFile
 * @since               0.9.0
 */
public record StoreFileConfig(
    boolean enabled, String name, String bucket, String maxSize, List<String> contentTypes, FileDisposition disposition,
    AttachmentRole role) {

    /** The path segment a single unnamed attachment has always used. */
    public static final String DEFAULT_NAME = "files";

    /**
     * Canonical constructor applying an order-preserving defensive copy of
     * the accepted content types.
     *
     * @param enabled      whether {@code @StoreFile} is present.
     * @param name         the attachment's name and path segment.
     * @param bucket       the raw bucket value.
     * @param maxSize      the raw max-size value.
     * @param contentTypes the accepted content types.
     * @param disposition  how a download is presented to the client.
     * @param role         who writes the attachment's files and how many it holds.
     */
    public StoreFileConfig {

        contentTypes = Collections.unmodifiableList(new ArrayList<>(contentTypes));

        if (name.isEmpty()) {

            name = DEFAULT_NAME;
        }
    }

    /**
     * Creates the configuration of a plain uploaded attachment.
     *
     * @param enabled      whether {@code @StoreFile} is present.
     * @param name         the attachment's name and path segment.
     * @param bucket       the raw bucket value.
     * @param maxSize      the raw max-size value.
     * @param contentTypes the accepted content types.
     * @param disposition  how a download is presented to the client.
     */
    public StoreFileConfig(
        final boolean enabled, final String name, final String bucket, final String maxSize,
        final List<String> contentTypes, final FileDisposition disposition) {

        this(enabled, name, bucket, maxSize, contentTypes, disposition, AttachmentRole.uploaded());
    }

    /**
     * Returns the disabled configuration used when the source entity carries
     * no {@code @StoreFile}.
     *
     * @return the disabled configuration, never {@code null}.
     */
    public static StoreFileConfig disabled() {

        return new StoreFileConfig(false, DEFAULT_NAME, "", "", List.of(), FileDisposition.AUTO);
    }

    /**
     * Returns the configuration for a single unnamed attachment.
     *
     * <p>
     * The shape an entity declaring one {@code @StoreFile} resolves to, and the one whose
     * artefacts carry no name suffix.
     * </p>
     *
     * @param  bucket       the raw bucket value.
     * @param  maxSize      the raw max-size value.
     * @param  contentTypes the accepted content types.
     * @param  disposition  how a download is presented to the client.
     * @return              the configuration.
     */
    public static StoreFileConfig single(
        final String bucket, final String maxSize, final List<String> contentTypes, final FileDisposition disposition) {

        return new StoreFileConfig(true, DEFAULT_NAME, bucket, maxSize, contentTypes, disposition);
    }

    /**
     * Whether this attachment is the single unnamed one.
     *
     * <p>
     * The emitters that still assume one attachment per entity use this to keep an existing
     * entity's artefacts byte-identical: a lone {@code files} attachment is named nowhere, so
     * no type name, bucket or path gains a suffix it did not have before.
     * </p>
     *
     * @return whether the attachment carries the default name.
     */
    public boolean isDefaultName() {

        return DEFAULT_NAME.equals(name);
    }

    /**
     * Whether clients upload this attachment's files.
     *
     * <p>
     * The opposite of a derived attachment, whose files only the server writes: it gets no upload and
     * no delete endpoint, and no client or screen offers either.
     * </p>
     *
     * @return {@code true} when the attachment is not derived from another one.
     */
    public boolean isUploadable() {

        return !role.isDerived();
    }
}
