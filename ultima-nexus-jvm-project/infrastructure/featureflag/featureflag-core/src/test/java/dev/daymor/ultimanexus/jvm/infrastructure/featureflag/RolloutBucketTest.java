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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RolloutBucket}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RolloutBucketTest {

    /** The flag under test. */
    private static final String FLAG = "new-checkout";

    /** A second flag used to prove per-flag independence. */
    private static final String OTHER_FLAG = "beta-search";

    /** The subject under test. */
    private static final String SUBJECT = "acme";

    /** Prefix of the synthetic subject identities. */
    private static final String USER_PREFIX = "user-";

    /** Repeat count proving the bucket is stable. */
    private static final int REPEATS = 100;

    /** Sample size for the in-range check. */
    private static final int RANGE_SAMPLE = 500;

    /** Sample size for the per-flag independence check. */
    private static final int INDEPENDENCE_SAMPLE = 200;

    /** Minimum subjects that must differ between two flags. */
    private static final int MIN_DIFFERING = 100;

    /** Sample size large enough to touch every bucket. */
    private static final int SPREAD_SAMPLE = 2000;

    @Test
    void shouldReturnTheSameBucketForTheSameFlagAndSubject() {

        final int first = RolloutBucket.of(FLAG, SUBJECT);

        for (int attempt = 0; attempt < REPEATS; attempt++) {

            assertThat(RolloutBucket.of(FLAG, SUBJECT)).isEqualTo(first);
        }
    }

    @Test
    void shouldKeepEveryBucketWithinRange() {

        for (int subject = 0; subject < RANGE_SAMPLE; subject++) {

            assertThat(RolloutBucket.of(FLAG, USER_PREFIX + subject)).isBetween(0, RolloutBucket.BUCKETS - 1);
        }
    }

    @Test
    void shouldNotAlwaysAssignTheSameSubjectTheSameBucketAcrossFlags() {

        int differing = 0;

        for (int subject = 0; subject < INDEPENDENCE_SAMPLE; subject++) {

            final String key = USER_PREFIX + subject;

            if (RolloutBucket.of(FLAG, key) != RolloutBucket.of(OTHER_FLAG, key)) {

                differing++;
            }
        }
        assertThat(differing).isGreaterThan(MIN_DIFFERING);
    }

    @Test
    void shouldSpreadSubjectsAcrossTheWholeRange() {

        final boolean[] seen = new boolean[RolloutBucket.BUCKETS];
        int distinct = 0;

        for (int subject = 0; subject < SPREAD_SAMPLE; subject++) {

            final int bucket = RolloutBucket.of(FLAG, USER_PREFIX + subject);

            if (!seen[bucket]) {

                seen[bucket] = true;
                distinct++;
            }
        }
        assertThat(distinct).isEqualTo(RolloutBucket.BUCKETS);
    }
}
