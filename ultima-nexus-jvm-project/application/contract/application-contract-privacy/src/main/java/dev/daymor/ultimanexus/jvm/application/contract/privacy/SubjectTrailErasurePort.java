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

package dev.daymor.ultimanexus.jvm.application.contract.privacy;

/**
 * Erases a subject's recorded values from an audit trail, leaving the
 * trail's shape intact.
 *
 * <p>
 * An audit trail that records full snapshots holds every value an erasure
 * has just removed from the live rows. Leaving it untouched would mean the
 * erased data is still readable through the trail, so an erasure has to
 * reach it — but deleting the revisions outright would destroy the evidence
 * that the entity ever changed, and with it the trail's usefulness as an
 * audit record.
 * </p>
 *
 * <p>
 * The resolution is to erase the recorded <em>state</em> and keep the
 * revision: which entity changed, in what way, and when, all survive; what
 * the fields held does not. The trail still shows that three updates
 * happened and that an erasure followed, which is exactly what a compliance
 * review needs to see.
 * </p>
 *
 * <p>
 * This is deliberately a separate port rather than an operation on the
 * ordinary history writer. That writer is append-only by construction, and
 * an erasure capability sitting on it would weaken the guarantee for every
 * caller. Here, the only thing that can be erased is a subject's data, and
 * only as part of answering their erasure request.
 * </p>
 *
 * {@snippet :
 *
 * long clearedRevisions = subjectTrailErasure.eraseTrail(subject);
 * }
 *
 * @author Malcolm Rozé
 * @see    SubjectDataPort
 * @since  0.9.0
 */
@FunctionalInterface
public interface SubjectTrailErasurePort {

    /**
     * Clears the recorded state of every revision belonging to the
     * subject.
     *
     * <p>
     * Each affected revision keeps its entity, revision number, kind, and
     * instant, and loses its recorded field values. Returns zero when the
     * subject has no recorded revisions, which is not an error.
     * </p>
     *
     * @param  subject the data subject whose trail is being erased.
     * @return         how many revisions had their state cleared.
     */
    long eraseTrail(SubjectRef subject);
}
