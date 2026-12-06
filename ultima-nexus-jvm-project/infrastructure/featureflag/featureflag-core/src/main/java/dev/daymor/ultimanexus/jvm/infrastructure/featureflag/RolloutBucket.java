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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag;

import java.nio.charset.StandardCharsets;
import java.util.zip.CRC32;

/**
 * Assigns a subject a stable bucket in {@code 0..99} for percentage
 * rollouts.
 *
 * <p>
 * The bucket is derived from the flag name together with the subject's
 * targeting key, which gives two properties a rollout depends on. It is
 * <em>stable</em>: the same subject lands in the same bucket on every
 * request, so a user admitted to a 10% rollout stays admitted instead of
 * seeing the feature flicker between page loads. And it is
 * <em>independent per flag</em>: mixing the flag name into the hash
 * stops the same subjects from always being first into every rollout,
 * which would otherwise concentrate all early exposure on one unlucky
 * cohort.
 * </p>
 *
 * <p>
 * The hash is {@link CRC32} rather than a cryptographic digest because
 * this is a bucketing decision, not a security boundary — the input is
 * not secret and the output only has to be uniform and reproducible
 * across JVMs. {@link String#hashCode()} would not do: it is not
 * specified to remain stable across releases in the way this
 * assignment must.
 * </p>
 *
 * {@snippet :
 * int bucket = RolloutBucket.of("new-checkout", "acme");
 *
 * if (bucket < 25) {
 *
 *     // inside a 25% rollout
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RolloutBucket {

    /** The number of buckets — one per whole percentage point. */
    public static final int BUCKETS = 100;

    /** Separates the flag name from the targeting key in the hash input. */
    private static final char SEPARATOR = ':';

    private RolloutBucket() {

        // Not instantiable
    }

    /**
     * Returns the stable bucket a subject occupies for one flag.
     *
     * @param  flag      the flag name.
     * @param  targetKey the subject's stable targeting key.
     * @return           the bucket in {@code 0..99}.
     */
    public static int of(final String flag, final String targetKey) {

        final CRC32 digest = new CRC32();
        digest.update((flag + SEPARATOR + targetKey).getBytes(StandardCharsets.UTF_8));
        return (int) (digest.getValue() % BUCKETS);
    }
}
