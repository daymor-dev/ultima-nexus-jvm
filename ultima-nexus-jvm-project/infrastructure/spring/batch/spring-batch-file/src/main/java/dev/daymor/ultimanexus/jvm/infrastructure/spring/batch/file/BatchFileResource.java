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

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import java.util.UUID;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.WritableResource;
import org.springframework.web.multipart.MultipartFile;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileContent;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileRef;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;

/**
 * Bridges a generated batch file job to the vendor-neutral
 * {@link FileStoragePort}, staging a stored object to a local {@link Resource}
 * for a reader and exposing an upload-on-close {@link WritableResource} for a
 * writer.
 *
 * <p>
 * A batch import stages its multipart upload through {@link #stage(MultipartFile)}
 * — the bytes are stored under the configured bucket and the returned key flows
 * to the job as a parameter; the generated reader then resolves the staged file
 * with {@link #readable(String)}, which spools the stored object to a temp file
 * (never the heap, per the streaming contract) and hands the reader a
 * {@link FileSystemResource}. A batch export mints an output key with
 * {@link #mintKey()} and writes through {@link #writable(String)}, whose
 * writable resource uploads the completed temp file back through the port when
 * the writer closes its output stream — so no completion listener is needed.
 * This bridge is the only component that depends on both the batch job backend
 * and the file-storage contract, keeping either usable on its own.
 * </p>
 *
 * {@snippet :
 *
 * String key = batchFileResource.stage(upload);
 *
 * Resource staged = batchFileResource.readable(key);
 * }
 *
 * @author Malcolm Rozé
 * @see    FileStoragePort
 * @since  0.9.0
 */
public class BatchFileResource {

    /** The content type stored for an exported file. */
    private static final String OCTET_STREAM = "application/octet-stream";

    /** The vendor-neutral storage port. */
    private final FileStoragePort fileStoragePort;

    /** The bucket batch files are stored under. */
    private final String bucket;

    /** The local directory staged temp files live in. */
    private final Path stagingDirectory;

    /**
     * Creates the bridge over the storage port, staging bucket, and local
     * staging directory.
     *
     * @param fileStoragePort  the vendor-neutral storage port.
     * @param bucket           the bucket batch files are stored under.
     * @param stagingDirectory the local directory staged temp files live in.
     */
    public BatchFileResource(final FileStoragePort fileStoragePort, final String bucket, final Path stagingDirectory) {

        this.fileStoragePort = Objects.requireNonNull(fileStoragePort, "fileStoragePort");
        this.bucket = Objects.requireNonNull(bucket, "bucket");
        this.stagingDirectory = Objects.requireNonNull(stagingDirectory, "stagingDirectory");
    }

    /**
     * Stores a batch import upload under the configured bucket and returns its
     * storage key.
     *
     * @param  file the multipart upload to stage.
     * @return      the storage key the job runs against.
     */
    public String stage(final MultipartFile file) {

        final String key = mintKey();
        final String contentType = contentTypeOf(file);

        try (InputStream content = file.getInputStream()) {

            fileStoragePort.store(FileStorageRequest.of(bucket, key, contentType, content));
        } catch (final IOException exception) {

            throw new FileStorageException("Failed to stage batch import upload under key " + key, exception);
        }
        return key;
    }

    /**
     * Mints a fresh, unique storage key for a batch export output.
     *
     * @return the minted storage key.
     */
    public String mintKey() {

        return UUID.randomUUID().toString();
    }

    /**
     * Resolves a stored object to a readable local resource, spooling the
     * object to a temp file so a batch reader streams from disk.
     *
     * @param  key the storage key to resolve.
     * @return     the staged readable resource.
     */
    public Resource readable(final String key) {

        final Path staged = stagedPath(key);

        try (FileContent content = fileStoragePort.retrieve(new FileRef(bucket, key))) {

            ensureStagingDirectory();
            Files.copy(content.content(), staged);
        } catch (final IOException exception) {

            throw new FileStorageException("Failed to stage batch file for key " + key, exception);
        }
        return new FileSystemResource(staged);
    }

    /**
     * Provides a writable resource a batch writer writes an export to; the
     * completed temp file is uploaded through the storage port when the
     * writer closes its output stream.
     *
     * @param  key the storage key the export is stored under.
     * @return     the upload-on-close writable resource.
     */
    public WritableResource writable(final String key) {

        ensureStagingDirectory();
        return new UploadOnCloseResource(stagedPath(key), fileStoragePort, bucket, key);
    }

    private static String contentTypeOf(final MultipartFile file) {

        final String contentType = file.getContentType();

        if (contentType == null) {

            return OCTET_STREAM;
        }
        return contentType;
    }

    private Path stagedPath(final String key) {

        return stagingDirectory.resolve(key);
    }

    private void ensureStagingDirectory() {

        try {

            Files.createDirectories(stagingDirectory);
        } catch (final IOException exception) {

            throw new FileStorageException("Failed to create batch staging directory " + stagingDirectory, exception);
        }
    }
}
