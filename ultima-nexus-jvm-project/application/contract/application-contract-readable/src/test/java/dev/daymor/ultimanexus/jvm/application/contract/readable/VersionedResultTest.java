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

package dev.daymor.ultimanexus.jvm.application.contract.readable;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

/**
 * Unit tests for {@link VersionedResult}: canonical-constructor null
 * rejection and the {@link VersionedResult#of(Object)} factory that
 * pairs a body with the {@link VersionSnapshot#EMPTY} sentinel.
 *
 * <p>
 * Would regress if the canonical constructor ever stopped enforcing
 * non-null components or if the single-arg factory stopped wrapping
 * with the empty snapshot — both invariants the conditional-request
 * machinery relies on.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class VersionedResultTest {

    /** Sample body used in successful-construction tests. */
    private static final String BODY = "payload";

    /** Expected exception message naming the {@code body} component. */
    private static final String BODY_MESSAGE = "body";

    @Test
    void shouldThrowNullPointerExceptionWhenBodyIsNull() {

        final VersionSnapshot snapshot = new VersionSnapshot(1L, Instant.EPOCH);

        assertThatNullPointerException().isThrownBy(() -> new VersionedResult<>(null, snapshot))
            .withMessage(BODY_MESSAGE);
    }

    @Test
    void shouldThrowNullPointerExceptionWhenSnapshotIsNull() {

        assertThatNullPointerException().isThrownBy(() -> new VersionedResult<>(BODY, null)).withMessage("snapshot");
    }

    @Test
    void shouldExposeBodyAndSnapshotComponentsWhenConstructionSucceeds() {

        final VersionSnapshot snapshot = new VersionSnapshot(7L, Instant.EPOCH);

        final VersionedResult<String> result = new VersionedResult<>(BODY, snapshot);

        assertThat(result.body()).isEqualTo(BODY);
        assertThat(result.snapshot()).isSameAs(snapshot);
    }

    @Test
    void shouldWrapBodyWithEmptySnapshotWhenFactoryOfIsUsed() {

        final VersionedResult<String> result = VersionedResult.of(BODY);

        assertThat(result.body()).isEqualTo(BODY);
        assertThat(result.snapshot()).isSameAs(VersionSnapshot.EMPTY);
        assertThat(result.snapshot().version()).isNull();
        assertThat(result.snapshot().lastModifiedAt()).isNull();
    }

    @Test
    void shouldThrowNullPointerExceptionWhenFactoryOfReceivesNullBody() {

        assertThatNullPointerException().isThrownBy(() -> VersionedResult.of(null)).withMessage(BODY_MESSAGE);
    }
}
