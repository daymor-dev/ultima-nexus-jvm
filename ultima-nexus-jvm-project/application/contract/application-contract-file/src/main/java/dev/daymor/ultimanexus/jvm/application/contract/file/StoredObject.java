/*
 * Copyright (C) 2026 daymor.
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

import java.time.Instant;
import java.util.Objects;

/**
 * One object a store holds, as an inventory lists it.
 *
 * {@snippet :
 *
 * try (Stream<StoredObject> objects = inventory.list("invoices")) {
 *
 *     objects.forEach(object -> System.out.println(object.key() + " " + object.size()));
 * }
 * }
 *
 * @param  key          the object's key inside its bucket, with {@code /} as the separator.
 * @param  size         the object's length in bytes.
 * @param  lastModified when the object was last written.
 * @author              Malcolm Rozé
 * @see                 FileInventoryPort
 * @since               0.9.0
 */
public record StoredObject(String key, long size, Instant lastModified) {

    /**
     * Canonical constructor enforcing a described object.
     *
     * @param key          the object's key.
     * @param size         the object's length in bytes.
     * @param lastModified when the object was last written.
     */
    public StoredObject {

        Objects.requireNonNull(key, "key");
        Objects.requireNonNull(lastModified, "lastModified");

        if (size < 0) {

            throw new IllegalArgumentException("size must not be negative: " + size);
        }
    }
}
