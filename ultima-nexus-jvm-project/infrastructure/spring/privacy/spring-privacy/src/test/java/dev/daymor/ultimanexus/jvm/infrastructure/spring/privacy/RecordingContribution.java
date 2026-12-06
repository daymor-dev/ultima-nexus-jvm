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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.privacy;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.ErasureStrategy;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRecord;
import dev.daymor.ultimanexus.jvm.application.contract.privacy.SubjectRef;

/**
 * A contribution that records the calls made to it.
 *
 * <p>
 * Hand-written rather than mocked because the orchestrator tests assert on
 * the <em>order</em> in which contributions are erased, which a per-call
 * listener expresses more directly than an inOrder verifier over several
 * mocks.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RecordingContribution implements SubjectDataContribution {

    /** The entity type this contribution answers for. */
    private final String type;

    /** How far the entity sits from the subject. */
    private final int order;

    /** The row count an erasure reports. */
    private final long rows;

    /** Notified with the entity type each time an erasure runs. */
    private @Nullable Consumer<String> eraseListener;

    /** How many times an erasure ran. */
    private int eraseCount;

    /**
     * Creates a contribution reporting the supplied row count.
     *
     * @param entityType   the entity type.
     * @param erasureOrder the hop count from the subject.
     * @param rows         the row count an erasure reports.
     */
    RecordingContribution(final String entityType, final int erasureOrder, final long rows) {

        this.type = entityType;
        this.order = erasureOrder;
        this.rows = rows;
    }

    /**
     * Registers a listener notified on each erasure.
     *
     * @param listener the listener.
     */
    void onErase(final Consumer<String> listener) {

        this.eraseListener = listener;
    }

    /**
     * Returns how many times an erasure ran against this contribution.
     *
     * @return the erasure call count.
     */
    int erasedCalls() {

        return eraseCount;
    }

    @Override
    public String entityType() {

        return type;
    }

    @Override
    public int erasureOrder() {

        return order;
    }

    @Override
    public List<SubjectRecord> read(final SubjectRef subject) {

        return List.of(SubjectRecord.of(type, subject.subjectId(), Map.of("field", "value")));
    }

    @Override
    public long erase(final SubjectRef subject, final ErasureStrategy strategy) {

        eraseCount++;
        final Consumer<String> listener = eraseListener;

        if (listener != null) {

            listener.accept(type);
        }
        return rows;
    }
}
