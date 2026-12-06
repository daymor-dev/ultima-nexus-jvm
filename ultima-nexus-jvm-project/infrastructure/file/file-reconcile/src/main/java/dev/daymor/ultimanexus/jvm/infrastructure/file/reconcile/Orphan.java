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

package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import java.time.Instant;

import org.jspecify.annotations.Nullable;

/**
 * One stored file no row refers to, and what became of it.
 *
 * @param  bucket       the bucket it is stored in.
 * @param  key          its key inside the bucket.
 * @param  size         its length in bytes.
 * @param  lastModified when it was last written.
 * @param  outcome      what the reconciliation did with it.
 * @param  detail       the reason, for an outcome that needs one; {@code null} otherwise.
 * @author              Malcolm Rozé
 * @see                 ReconcileListener
 * @since               0.9.0
 */
public record Orphan(
    String bucket, String key, long size, Instant lastModified, Outcome outcome, @Nullable String detail) {

    /** What became of an orphan. */
    public enum Outcome {

        /** Found and left in place: a report, or a bucket that was refused. */
        REPORTED,

        /** Found and removed. */
        DELETED,

        /** Found, but changed before it could be removed (a row appeared, or it was written again); left in place. */
        CHANGED,

        /** Found, but removing it failed; left in place. */
        FAILED
    }
}
