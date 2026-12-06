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

package dev.daymor.ultimanexus.jvm.infrastructure.account;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.account.AccountErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedDataErasure;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnedEntityEraser;
import dev.daymor.ultimanexus.jvm.infrastructure.reactor.flow.ReactorFlow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests that the blocking owner erasure runs inside the transaction it is given: an eraser deletes rows through a
 * repository that refuses to run without one, so a bridge that ran it bare would fail every account deletion on the
 * servlet stack.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class AccountErasuresTest {

    /** What the eraser records, before the owner. */
    private static final String ERASE = "erase ";

    /** What the transaction records when it begins. */
    private static final String BEGIN = "begin";

    /** What the transaction records when it commits. */
    private static final String COMMIT = "commit";

    /** Why the failing transaction fails. */
    private static final String CANNOT_BEGIN = "cannot begin";

    /** What the transaction and the eraser did, in order. */
    private final List<String> events = new ArrayList<>();

    /** An owner erasure over one eraser that records the owner it erased. */
    private final OwnedDataErasure owned = new OwnedDataErasure(List.of(new OwnedEntityEraser() {

        @Override
        public String entityName() {

            return "Note";
        }

        @Override
        public long erase(final Object owner) {

            events.add(ERASE + owner);
            return 1;
        }
    }));

    /** A transaction that records when it begins and ends. */
    private final Consumer<Runnable> transaction = work -> {

        events.add(BEGIN);
        work.run();
        events.add(COMMIT);
    };

    private static void run(final AccountErasure erasure, final UUID account) {

        ReactorFlow.toMono(erasure.erase(account)).block();
    }

    @Test
    void shouldEraseWhatTheAccountOwnsInsideTheTransaction() {

        final UUID account = UUID.randomUUID();

        run(AccountErasures.ownedBy(owned, transaction), account);

        assertThat(events).containsExactly(BEGIN, ERASE + account, COMMIT);
    }

    @Test
    void shouldNotEraseOrStartTransactionBeforeTheDeletionSubscribes() {

        AccountErasures.ownedBy(owned, transaction).erase(UUID.randomUUID());

        assertThat(events).isEmpty();
    }

    @Test
    void shouldLetFailureOfTheTransactionReachTheDeletion() {

        final Consumer<Runnable> failing = work -> {

            throw new IllegalStateException(CANNOT_BEGIN);
        };

        assertThatThrownBy(() -> run(AccountErasures.ownedBy(owned, failing), UUID.randomUUID()))
            .isInstanceOf(IllegalStateException.class)
            .hasMessage(CANNOT_BEGIN);
        assertThat(events).isEmpty();
    }

    @Test
    void shouldEraseBareWhenTheApplicationWrapsTheDeletionItself() {

        final UUID account = UUID.randomUUID();

        run(AccountErasures.ownedBy(owned), account);

        assertThat(events).containsExactly(ERASE + account);
    }

    @Test
    void shouldRefuseMissingErasureOrTransaction() {

        assertThatThrownBy(() -> AccountErasures.ownedBy((OwnedDataErasure) null, transaction))
            .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> AccountErasures.ownedBy(owned, null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    void shouldCompleteAtOnceWhenThereIsNothingToErase() {

        assertThat(ReactorFlow.toMono(AccountErasures.none().erase(UUID.randomUUID())).then(Mono.just(1)).block())
            .isEqualTo(1);
    }
}
