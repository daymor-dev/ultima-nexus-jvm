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

package dev.daymor.ultimanexus.jvm.application.contract.file;

import java.util.Objects;

/**
 * A vendor-neutral handle to a stored object.
 *
 * <p>
 * The immutable coordinates the active {@link FileStoragePort} returns from
 * {@link FileStoragePort#store} and accepts back on
 * {@link FileStoragePort#retrieve} / {@link FileStoragePort#delete}. It names
 * a logical {@code bucket} (resolved to a filesystem directory or a cloud
 * container by the active backend, never a path hardcoded here) and the
 * {@code key} that uniquely identifies the object within that bucket. The
 * {@code key} is minted by the caller (typically {@code UUID} plus the
 * original filename), so a stored object is addressable without a second
 * round trip.
 * </p>
 *
 * {@snippet :
 *
 * FileRef ref = fileStoragePort.store(request);
 *
 * FileContent content = fileStoragePort.retrieve(ref);
 * }
 *
 * @param  bucket the logical bucket, resolved to a directory or cloud
 *                container by the active backend's configuration.
 * @param  key    the object key, unique within the bucket.
 * @author        Malcolm Rozé
 * @see           FileStoragePort
 * @since         0.9.0
 */
public record FileRef(String bucket, String key) {

    /**
     * Canonical constructor enforcing non-null coordinates.
     *
     * @param bucket the logical bucket.
     * @param key    the object key.
     */
    public FileRef {

        Objects.requireNonNull(bucket, "bucket");
        Objects.requireNonNull(key, "key");
    }
}
