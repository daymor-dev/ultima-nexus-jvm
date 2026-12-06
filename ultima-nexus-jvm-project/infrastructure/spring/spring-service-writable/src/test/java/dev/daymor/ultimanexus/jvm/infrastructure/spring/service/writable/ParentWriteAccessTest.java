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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service.writable;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteGuard;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.exception.NotFoundException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link ParentWriteAccess}: a parent's service decides whether a caller may change the parent, by the
 * same ownership claim and write guards its own update uses.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ParentWriteAccessTest {

    /** The parent every case checks. */
    private static final String PARENT = "parent";

    @Test
    void shouldAllowServiceDecidingNothing() {

        assertThatCode(() -> ParentWriteAccess.require(new Object(), PARENT)).doesNotThrowAnyException();
    }

    @Test
    void shouldShowEveryGuardTheParentAsAnUpdate() {

        final List<WriteAttempt<Integer, String>> seen = new ArrayList<>();
        final Guarded service = new Guarded(List.of(seen::add));

        ParentWriteAccess.require(service, PARENT);

        assertThat(seen).containsExactly(new WriteAttempt.Update<>(PARENT));
    }

    @Test
    void shouldRefuseWhenGuardRefuses() {

        final Guarded service = new Guarded(List.of(attempt -> {

            throw new DomainInvariantException("refused");
        }));

        assertThatThrownBy(() -> ParentWriteAccess.require(service, PARENT))
            .isInstanceOf(DomainInvariantException.class);
    }

    @Test
    void shouldAnswerNotFoundWhenTheCallerMayNotWriteTheRow() {

        final Owned service = new Owned();

        assertThatThrownBy(() -> ParentWriteAccess.require(service, PARENT)).isInstanceOf(NotFoundException.class);
    }

    /**
     * A service with write guards.
     *
     * @param guards the guards it consults.
     */
    private record Guarded(List<WriteGuard<Integer, String>> guards) implements ServiceWriteGuarded<Integer, String> {

        @Override
        public List<WriteGuard<Integer, String>> getWriteGuards() {

            return guards;
        }
    }

    /** A service whose ownership refuses every row. */
    private static final class Owned implements ServiceOwnedWrites<String> {

        @Override
        public String claimed(final String model) {

            throw new RowOwnershipViolationException(getModelName());
        }

        @Override
        public boolean writable(final String row) {

            return false;
        }

        @Override
        public String getModelName() {

            return PARENT;
        }
    }
}
