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
 * The object a piece of content is kept in, as {@link ContentBlobs#claim} settled it.
 *
 * {@snippet :
 *
 * BlobClaim claim = blobs.claim(checksum, candidateKey);
 *
 * if (!claim.created()) {
 *
 *     storage.delete(new FileRef(bucket, candidateKey));
 * }
 * }
 *
 * @param  storageKey the key of the object holding the content: the candidate when this claim created the
 *                    blob, the existing object's otherwise.
 * @param  created    whether this claim created the blob, so the candidate object is the one kept.
 * @author            Malcolm Rozé
 * @since             0.9.0
 */
public record BlobClaim(String storageKey, boolean created) {

    /**
     * Canonical constructor.
     *
     * @param storageKey the key of the object holding the content.
     * @param created    whether this claim created the blob.
     */
    public BlobClaim {

        Objects.requireNonNull(storageKey, "storageKey");
    }
}
