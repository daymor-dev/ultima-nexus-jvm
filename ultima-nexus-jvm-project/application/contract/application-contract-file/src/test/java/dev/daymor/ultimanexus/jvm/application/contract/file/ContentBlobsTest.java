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

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the claim and release rules {@link ContentBlobs} builds from its primitives.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ContentBlobsTest {

    /** The checksum the probes share. */
    private static final String CHECKSUM = "c0ffee";

    /** The key the first object is stored under. */
    private static final String FIRST_KEY = "first-key";

    /** The key a duplicate object is stored under. */
    private static final String SECOND_KEY = "second-key";

    @Test
    void shouldCreateTheBlobWhenTheContentIsNew() {

        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();

        final BlobClaim claim = blobs.claim(CHECKSUM, FIRST_KEY);

        assertThat(claim).isEqualTo(new BlobClaim(FIRST_KEY, true));
        assertThat(blobs.referencesTo(CHECKSUM)).isEqualTo(1);
    }

    @Test
    void shouldShareTheExistingObjectWhenTheContentIsKnown() {

        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();
        blobs.claim(CHECKSUM, FIRST_KEY);

        final BlobClaim claim = blobs.claim(CHECKSUM, SECOND_KEY);

        assertThat(claim).isEqualTo(new BlobClaim(FIRST_KEY, false));
        assertThat(blobs.referencesTo(CHECKSUM)).isEqualTo(2);
    }

    @Test
    void shouldCreateAgainWhenTheBlobWasDroppedBetweenTheTwoAttempts() {

        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();
        blobs.claim(CHECKSUM, FIRST_KEY);
        blobs.refuseNextAcquisitions(1);
        blobs.decrement(CHECKSUM);
        blobs.dropIfUnreferenced(CHECKSUM);

        final BlobClaim claim = blobs.claim(CHECKSUM, SECOND_KEY);

        assertThat(claim).isEqualTo(new BlobClaim(SECOND_KEY, true));
    }

    @Test
    void shouldKeepTheObjectWhileAnotherReferenceRemains() {

        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();
        blobs.claim(CHECKSUM, FIRST_KEY);
        blobs.claim(CHECKSUM, SECOND_KEY);

        final boolean unused = blobs.release(CHECKSUM);

        assertThat(unused).isFalse();
        assertThat(blobs.referencesTo(CHECKSUM)).isEqualTo(1);
    }

    @Test
    void shouldReportTheObjectUnusedWhenTheLastReferenceGoes() {

        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();
        blobs.claim(CHECKSUM, FIRST_KEY);

        final boolean unused = blobs.release(CHECKSUM);

        assertThat(unused).isTrue();
        assertThat(blobs.storageKeyOf(CHECKSUM)).isEmpty();
    }

    @Test
    void shouldReportFileWithoutChecksumUnusedBecauseItNeverSharedItsObject() {

        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();

        assertThat(blobs.release(null)).isTrue();
    }

    @Test
    void shouldLeaveOneBlobAndAsManyReferencesAsClaimsWhenClaimedConcurrently()
        throws InterruptedException, ExecutionException {

        final int claimants = 16;
        final InMemoryContentBlobs blobs = new InMemoryContentBlobs();
        final CountDownLatch start = new CountDownLatch(1);
        final List<Future<BlobClaim>> claims = new ArrayList<>();

        try (ExecutorService pool = Executors.newFixedThreadPool(claimants)) {

            for (int index = 0; index < claimants; index++) {

                final String key = "key-" + index;
                final Callable<BlobClaim> claim = () -> {

                    start.await();

                    return blobs.claim(CHECKSUM, key);
                };
                claims.add(pool.submit(claim));
            }
            start.countDown();

            long created = 0;

            for (final Future<BlobClaim> claim: claims) {

                if (claim.get().created()) {

                    created++;
                }
            }

            assertThat(created).as("exactly one claimant stored the object").isEqualTo(1L);
        }
        assertThat(blobs.referencesTo(CHECKSUM)).isEqualTo(claimants);
    }
}
