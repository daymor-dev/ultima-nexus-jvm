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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.persistence.routing;

import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceBehavior;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceCallable;
import dev.daymor.ultimanexus.jvm.application.contract.persistence.PersistenceOperationKind;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ReplicaRoutingPersistenceBehaviorTest {

    /** The stable bean-name tag passed to the behavior under test. */
    private static final String PORT = "companyOutputPort";

    /** A representative successful read result. */
    private static final String READ_RESULT = "result";

    /** A representative successful write result. */
    private static final String WRITE_RESULT = "written";

    /** The message carried by the read-path failure under test. */
    private static final String READ_FAILURE = "boom";

    /** The message carried by the write-path failure under test. */
    private static final String WRITE_FAILURE = "write failed";

    /** The read-replica routing behavior under test. */
    private final PersistenceBehavior behavior = new ReplicaRoutingPersistenceBehavior();

    @Test
    void shouldPreferReplicaDuringCallWhenRead() throws Exception {

        final AtomicBoolean preferredMidCall = new AtomicBoolean();
        final PersistenceCallable<String> call = () -> {

            preferredMidCall.set(ReplicaRoutingContext.isReplicaPreferred());
            return READ_RESULT;
        };

        final String result = behavior.around(PersistenceOperationKind.READ, PORT, call);

        assertThat(preferredMidCall).isTrue();
        assertThat(result).isEqualTo(READ_RESULT);
        assertThat(ReplicaRoutingContext.isReplicaPreferred()).isFalse();
    }

    @Test
    void shouldNotPreferReplicaDuringCallWhenWrite() throws Exception {

        final AtomicBoolean preferredMidCall = new AtomicBoolean(true);
        final PersistenceCallable<String> call = () -> {

            preferredMidCall.set(ReplicaRoutingContext.isReplicaPreferred());
            return WRITE_RESULT;
        };

        final String result = behavior.around(PersistenceOperationKind.WRITE, PORT, call);

        assertThat(preferredMidCall).isFalse();
        assertThat(result).isEqualTo(WRITE_RESULT);
        assertThat(ReplicaRoutingContext.isReplicaPreferred()).isFalse();
    }

    @Test
    void shouldClearReplicaPreferenceWhenReadFails() {

        final PersistenceCallable<String> call = () -> {

            throw new IllegalStateException(READ_FAILURE);
        };

        assertThatThrownBy(() -> behavior.around(PersistenceOperationKind.READ, PORT, call))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage(READ_FAILURE);
        assertThat(ReplicaRoutingContext.isReplicaPreferred()).isFalse();
    }

    @Test
    void shouldPropagateExceptionWhenWriteFails() {

        final PersistenceCallable<String> call = () -> {

            throw new IllegalStateException(WRITE_FAILURE);
        };

        assertThatThrownBy(() -> behavior.around(PersistenceOperationKind.WRITE, PORT, call))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage(WRITE_FAILURE);
    }
}
