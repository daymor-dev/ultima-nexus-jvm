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

import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;

import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import org.springframework.core.io.FileSystemResource;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStoragePort;
import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageRequest;

/**
 * A file-system {@code WritableResource} whose written temp file is uploaded
 * through the {@link FileStoragePort} when its output stream is closed.
 *
 * <p>
 * A batch file writer opens the resource's output stream, writes the export,
 * and closes it when the step finishes. Closing triggers the upload of the
 * completed temp file under the bridge's bucket and the export key, so the
 * exported object lands in storage without a separate completion listener. The
 * temp file is deleted after the upload succeeds.
 * </p>
 *
 * {@snippet :
 *
 * WritableResource resource = new UploadOnCloseResource(tempFile, fileStoragePort, bucket, key);
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchFileResource
 * @since  0.9.0
 */
@SuppressFBWarnings(
    value = "EQ_DOESNT_OVERRIDE_EQUALS",
    justification = "A one-shot write-then-upload target, never compared; the superclass path equality is sufficient.")
final class UploadOnCloseResource extends FileSystemResource {

    /** The content type stored for an exported file. */
    private static final String OCTET_STREAM = "application/octet-stream";

    /** The vendor-neutral storage port the completed export is stored through. */
    private final transient FileStoragePort fileStoragePort;

    /** The bucket the export is stored under. */
    private final String bucket;

    /** The storage key the export is stored under. */
    private final String key;

    /**
     * Creates the upload-on-close resource over its temp file and storage
     * coordinates.
     *
     * @param tempFile        the local temp file the writer writes.
     * @param fileStoragePort the vendor-neutral storage port.
     * @param bucket          the bucket the export is stored under.
     * @param key             the storage key the export is stored under.
     */
    UploadOnCloseResource(
        final Path tempFile, final FileStoragePort fileStoragePort, final String bucket, final String key) {

        super(tempFile);
        this.fileStoragePort = Objects.requireNonNull(fileStoragePort, "fileStoragePort");
        this.bucket = Objects.requireNonNull(bucket, "bucket");
        this.key = Objects.requireNonNull(key, "key");
    }

    @Override
    public OutputStream getOutputStream() throws IOException {

        final Path parent = getFile().toPath().getParent();

        if (parent != null) {

            Files.createDirectories(parent);
        }
        return new UploadingOutputStream(super.getOutputStream());
    }

    private void upload() {

        final Path tempFile = getFile().toPath();

        try (InputStream content = Files.newInputStream(tempFile)) {

            fileStoragePort.store(FileStorageRequest.of(bucket, key, OCTET_STREAM, content));
        } catch (final IOException exception) {

            throw new FileStorageException("Failed to store batch export for key " + key, exception);
        }

        try {

            Files.deleteIfExists(tempFile);
        } catch (final IOException exception) {

            throw new FileStorageException("Failed to delete staged batch export for key " + key, exception);
        }
    }

    /**
     * Wraps the temp-file output stream so closing it uploads the completed
     * file through the storage port.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    private final class UploadingOutputStream extends FilterOutputStream {

        UploadingOutputStream(final OutputStream delegate) {

            super(delegate);
        }

        @Override
        public void close() throws IOException {

            super.close();
            upload();
        }
    }
}
