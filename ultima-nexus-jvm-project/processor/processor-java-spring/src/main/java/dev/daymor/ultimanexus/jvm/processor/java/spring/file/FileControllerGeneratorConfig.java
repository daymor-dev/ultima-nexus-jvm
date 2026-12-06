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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import java.util.List;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.annotation.FileDisposition;

/**
 * Configuration record for {@link FileSubResourceControllerGenerator}.
 *
 * {@snippet :
 *
 * var config = new FileControllerGeneratorConfig("com.example", "Invoice", "/invoices",
 *     RowScope.open(TypeName.get(UUID.class)), storage, types, "com.example.Processor");
 * }
 *
 * @param  packageName      the package for the generated controller.
 * @param  entitySimpleName the owning entity's simple name.
 * @param  path             the owning entity's REST path and the attachment's segment beneath it.
 * @param  rows             the owning entity's id type and which callers reach its rows.
 * @param  storage          where attachments are stored and how a download
 *                          is presented.
 * @param  types            the generated file entity and repository types.
 * @param  processorName    the processor name for {@code @Generated}.
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record FileControllerGeneratorConfig(
    String packageName, String entitySimpleName, AttachmentPath path, RowScope rows, StoragePolicy storage,
    FileTypes types, String processorName) {

    /** The segment a single unnamed attachment has always been served at. */
    public static final String DEFAULT_PATH_SEGMENT = "files";

    /**
     * Convenience constructor for a single unnamed attachment.
     *
     * @param packageName      the package for the generated controller.
     * @param entitySimpleName the owning entity's simple name.
     * @param parentRestPath   the owning entity's REST path.
     * @param rows             the owning entity's id type and which callers reach its rows.
     * @param storage          where attachments are stored and how a download is presented.
     * @param types            the generated file entity and repository types.
     * @param processorName    the processor name for {@code @Generated}.
     */
    public FileControllerGeneratorConfig(
        final String packageName, final String entitySimpleName, final String parentRestPath, final RowScope rows,
        final StoragePolicy storage, final FileTypes types, final String processorName) {

        this(packageName, entitySimpleName, new AttachmentPath(entitySimpleName, parentRestPath, DEFAULT_PATH_SEGMENT),
            rows, storage, types, processorName);
    }

    /**
     * Convenience accessor for the owning entity's boxed id type.
     *
     * @return the id type.
     */
    public TypeName ownerIdType() {

        return rows.idType();
    }

    /**
     * Convenience accessor for the owning entity's REST path.
     *
     * @return the parent REST path.
     */
    public String parentRestPath() {

        return path.parentRestPath();
    }

    /**
     * Convenience accessor for the attachment's path segment.
     *
     * @return the segment.
     */
    public String pathSegment() {

        return path.segment();
    }

    /**
     * Convenience accessor for the owning entity's simple name.
     *
     * @return the owner's name.
     */
    public String ownerName() {

        return path.owner();
    }

    /**
     * Convenience accessor for the generated file-metadata entity type.
     *
     * @return the {@code {Entity}FileEntity} type.
     */
    public ClassName fileEntityType() {

        return types.fileEntityType();
    }

    /**
     * Convenience accessor for the generated file repository type.
     *
     * @return the {@code {Entity}FileRepository} type.
     */
    public ClassName fileRepositoryType() {

        return types.fileRepositoryType();
    }

    /**
     * Convenience accessor for the storage bucket.
     *
     * @return the bucket attachments are written to.
     */
    public String bucket() {

        return storage.bucket();
    }

    /**
     * Convenience accessor for the accepted upload content types.
     *
     * @return the accepted types; empty when any type is accepted.
     */
    public List<String> contentTypes() {

        return storage.contentTypes();
    }

    /**
     * Convenience accessor for the upload ceiling.
     *
     * @return the ceiling in bytes; {@code 0} when unbounded.
     */
    public long maximumBytes() {

        return storage.maximumBytes();
    }

    /**
     * Convenience accessor for the download disposition.
     *
     * @return how a download is presented to the client.
     */
    public FileDisposition disposition() {

        return storage.disposition();
    }

    /**
     * Where attachments are stored and how a download is presented, bundled
     * to keep the enclosing record within the framework's component ceiling.
     *
     * @param  bucket       the storage bucket the controller writes to.
     * @param  disposition  how a download is presented to the client.
     * @param  contentTypes the accepted upload content types; empty accepts any.
     * @param  maximumBytes the upload ceiling in bytes; {@code 0} is unbounded.
     * @author              Malcolm Rozé
     * @since               0.9.0
     */
    public record StoragePolicy(
        String bucket, FileDisposition disposition, List<String> contentTypes, long maximumBytes) {

        /**
         * Copies the content types so the policy cannot be changed behind the
         * generator.
         *
         * @param bucket       the storage bucket.
         * @param disposition  the download disposition.
         * @param contentTypes the accepted content types.
         * @param maximumBytes the upload ceiling in bytes.
         */
        public StoragePolicy {

            contentTypes = List.copyOf(contentTypes);
        }
    }

    /**
     * The generated file entity and repository types, bundled to keep the
     * enclosing record within the framework's component ceiling.
     *
     * @param  fileEntityType     the generated {@code {Entity}FileEntity}
     *                            type.
     * @param  fileRepositoryType the generated {@code {Entity}FileRepository}
     *                            type.
     * @author                    Malcolm Rozé
     * @since                     0.9.0
     */
    public record FileTypes(ClassName fileEntityType, ClassName fileRepositoryType) {}

    /**
     * Where an attachment sits under its owner.
     *
     * <p>
     * The parent path and the segment beneath it travel together because neither means anything
     * alone: the endpoints are always the parent path, the owner id, then the segment — and an
     * entity declaring several attachments varies only the last. The owner's name is what a stored
     * file is announced under.
     * </p>
     *
     * @param  owner          the owning entity's simple name (e.g. {@code "Invoice"}).
     * @param  parentRestPath the owning entity's REST path (e.g. {@code "/invoices"}).
     * @param  segment        the segment the attachment's endpoints sit under; {@code files} for a
     *                        single unnamed attachment.
     * @author                Malcolm Rozé
     * @since                 0.9.0
     */
    public record AttachmentPath(String owner, String parentRestPath, String segment) {

        /**
         * Canonical constructor defaulting the segment.
         *
         * @param owner          the owning entity's simple name.
         * @param parentRestPath the owning entity's REST path.
         * @param segment        the attachment's path segment.
         */
        public AttachmentPath {

            if (segment.isEmpty()) {

                segment = DEFAULT_PATH_SEGMENT;
            }
        }
    }
}
