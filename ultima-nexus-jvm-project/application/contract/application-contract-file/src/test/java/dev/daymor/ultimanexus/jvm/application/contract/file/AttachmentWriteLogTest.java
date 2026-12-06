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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for how {@link AttachmentWriteLog} records the references an upload takes on shared objects.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AttachmentWriteLogTest {

    /** The bucket the probes write into. */
    private static final String BUCKET = "track_audio";

    /** The key the probe upload wrote under. */
    private static final String CANDIDATE = "acme/candidate";

    /** The content's checksum. */
    private static final String CHECKSUM = "abc123";

    @Test
    void shouldHandTheCandidateOverToTheLedgerOnceTheClaimIsSettled() {

        final AttachmentWriteLog log = new AttachmentWriteLog();
        final FileRef candidate = log.object(BUCKET, CANDIDATE);
        final FileRef shared = new FileRef(BUCKET, "acme/shared");

        log.hold(CHECKSUM, shared, candidate);

        assertThat(log.objects()).as("the undo no longer deletes the candidate unconditionally").isEmpty();
        assertThat(log.references()).singleElement().satisfies(reference -> {

            assertThat(reference.checksum()).isEqualTo(CHECKSUM);
            assertThat(reference.object()).isEqualTo(shared);
        });
    }

    @Test
    void shouldKeepTheObjectsOfUnclaimedWrites() {

        final AttachmentWriteLog log = new AttachmentWriteLog();
        final FileRef other = log.object(BUCKET, "acme/other");
        final FileRef candidate = log.object(BUCKET, CANDIDATE);

        log.hold(CHECKSUM, candidate, candidate);

        assertThat(log.objects()).containsExactly(other);
    }
}
