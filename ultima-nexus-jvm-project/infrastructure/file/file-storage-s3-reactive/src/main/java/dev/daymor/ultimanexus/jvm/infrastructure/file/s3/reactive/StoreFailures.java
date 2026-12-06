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

package dev.daymor.ultimanexus.jvm.infrastructure.file.s3.reactive;

import dev.daymor.ultimanexus.jvm.application.contract.file.FileStorageException;
import dev.daymor.ultimanexus.jvm.application.contract.file.StoredObjectNotFoundException;

/**
 * Builds the vendor-neutral failures the reactive S3 storage raises, naming the bucket and key involved.
 *
 * {@snippet :
 *
 * FileStorageException failure = StoreFailures.failed("Failed to read object", "media", "a/b", cause);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StoreFailures {

    private StoreFailures() {

        // Not instantiable
    }

    /**
     * Builds the failure of an object that is missing in the store.
     *
     * @param  reason the failure's wording.
     * @param  bucket the bucket addressed.
     * @param  key    the key addressed.
     * @param  cause  the store's own failure.
     * @return        the missing-object failure.
     */
    static StoredObjectNotFoundException missing(
        final String reason, final String bucket, final String key, final Throwable cause) {

        return new StoredObjectNotFoundException(describe(reason, bucket, key), cause);
    }

    /**
     * Builds the failure of an operation the store could not complete.
     *
     * @param  reason the failure's wording.
     * @param  bucket the bucket addressed.
     * @param  key    the key addressed.
     * @param  cause  the store's own failure.
     * @return        the storage failure.
     */
    static
        FileStorageException failed(final String reason, final String bucket, final String key, final Throwable cause) {

        return new FileStorageException(describe(reason, bucket, key), cause);
    }

    private static String describe(final String reason, final String bucket, final String key) {

        return reason + " (bucket '" + bucket + "', key '" + key + "')";
    }
}
