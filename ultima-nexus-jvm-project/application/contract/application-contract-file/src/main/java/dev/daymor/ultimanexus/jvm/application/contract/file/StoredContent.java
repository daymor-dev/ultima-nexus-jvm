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
 * Where an upload's bytes ended up once stored by content, and the checksum identifying them.
 *
 * {@snippet :
 *
 * StoredContent stored = writes.storeDeduplicated(storage, bucket, upload, blobs);
 * repository.save(new FileRow(stored.key(), stored.checksum()));
 * }
 *
 * @param  key      the key of the object holding the bytes, shared by every upload of the same content.
 * @param  checksum the SHA-256 of the bytes, as lower-case hexadecimal.
 * @author          Malcolm Rozé
 * @see             FileWrites#storeDeduplicated
 * @since           0.9.0
 */
public record StoredContent(String key, String checksum) {

    /**
     * Canonical constructor.
     *
     * @param key      the key of the object holding the bytes.
     * @param checksum the SHA-256 of the bytes.
     */
    public StoredContent {

        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(checksum, "checksum");
    }
}
