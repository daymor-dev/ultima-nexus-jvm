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

import java.util.List;
import java.util.Optional;
import java.util.Set;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.contract.security.OwnershipScope;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteGuard;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RowOwnershipViolationException;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link ServiceUpdateByIdIf} and its owned peer
 * {@link ServiceUpdateByIdIfOwned}: the replacement is prepared, guarded and
 * — for an owned entity — claimed before the store decides the condition, and
 * the store's answer is returned as it is.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ServiceUpdateByIdIfTest {

    /** The identifier of the row every write addresses. */
    private static final Integer ROW_ID = 1;

    /** The caller. */
    private static final String ALICE = "alice";

    /** Somebody else. */
    private static final String BOB = "bob";

    /** The name a spending replacement carries. */
    private static final String SPENT = "spent";

    /** The name a prepared replacement carries. */
    private static final String PREPARED = "prepared";

    /** The message of a refusing guard. */
    private static final String REFUSED = "refused";

    /** The property the field writes name. */
    private static final String NAME_FIELD = "name";

    /** The condition every write carries. */
    private static final FilterRequest EXPECTED = FilterRequest.empty();

    /** Mock output port deciding the conditional write. */
    @Mock
    private OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> outputPort;

    @Test
    void shouldReturnWrittenModelWhenStoreMatchedRow() {

        // Arrange
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID, SPENT);
        given(outputPort.updateByIdIf(ROW_ID, EXPECTED, model)).willReturn(Optional.of(model));

        // Act
        final Optional<TestIdentifiable<Integer>> written
            = new PlainService(outputPort, List.of()).updateByIdIf(ROW_ID, EXPECTED, model);

        // Assert
        assertThat(written).containsSame(model);
    }

    @Test
    void shouldAnswerAbsentWithoutTouchingTheStoreForRowHiddenFromTheCallerWhenTheReplacementCarriesAnotherId() {

        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID + 1, SPENT);

        assertThat(new PlainService(outputPort, List.of(), false).updateByIdIf(ROW_ID, EXPECTED, model)).isEmpty();
        assertThat(new OwnedService(outputPort, false).updateByIdIf(ROW_ID, EXPECTED,
            new TestIdentifiable<>(ROW_ID + 1, ALICE))).isEmpty();
        then(outputPort).shouldHaveNoInteractions();
    }

    @Test
    void shouldRefuseTheOtherIdForRowTheCallerCanSee() {

        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID + 1, SPENT);
        final PlainService service = new PlainService(outputPort, List.of());

        assertThatThrownBy(() -> service.updateByIdIf(ROW_ID, EXPECTED, model))
            .isInstanceOf(InvalidInputException.class);
        then(outputPort).shouldHaveNoInteractions();
    }

    @Test
    void shouldReturnEmptyWhenStoreMatchedNoRow() {

        // Arrange
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID, SPENT);
        given(outputPort.updateByIdIf(ROW_ID, EXPECTED, model)).willReturn(Optional.empty());

        // Act
        final Optional<TestIdentifiable<Integer>> written
            = new PlainService(outputPort, List.of()).updateByIdIf(ROW_ID, EXPECTED, model);

        // Assert
        assertThat(written).isEmpty();
    }

    @Test
    void shouldHandStorePreparedReplacementWhenServiceCarriesServerManagedValuesOver() {

        // Arrange
        final TestIdentifiable<Integer> prepared = new TestIdentifiable<>(ROW_ID, PREPARED);
        given(outputPort.updateByIdIf(ROW_ID, EXPECTED, prepared)).willReturn(Optional.of(prepared));

        // Act
        final Optional<TestIdentifiable<Integer>> written = new PreparingService(outputPort, prepared)
            .updateByIdIf(ROW_ID, EXPECTED, new TestIdentifiable<>(ROW_ID, "requested"));

        // Assert
        assertThat(written).containsSame(prepared);
    }

    @Test
    void shouldNeverReachStoreWhenGuardRefusesReplacement() {

        // Arrange
        final WriteGuard<Integer, TestIdentifiable<Integer>> refusing = attempt -> {

            throw new DomainInvariantException(REFUSED);
        };
        final PlainService service = new PlainService(outputPort, List.of(refusing));
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID);

        // Act / Assert
        assertThatThrownBy(() -> service.updateByIdIf(ROW_ID, EXPECTED, model))
            .isInstanceOf(DomainInvariantException.class);
        then(outputPort).shouldHaveNoInteractions();
    }

    @Test
    void shouldHandStoreReplacementClaimedForCallerWhenEntityIsOwned() {

        // Arrange
        final TestIdentifiable<Integer> claimed = new TestIdentifiable<>(ROW_ID, ALICE);
        given(outputPort.updateByIdIf(ROW_ID, EXPECTED, claimed)).willReturn(Optional.of(claimed));

        // Act
        final Optional<TestIdentifiable<Integer>> written
            = new OwnedService(outputPort).updateByIdIf(ROW_ID, EXPECTED, new TestIdentifiable<>(ROW_ID));

        // Assert
        assertThat(written).contains(claimed);
    }

    @Test
    void shouldRefuseReplacementNamingAnotherOwnerWhenEntityIsOwned() {

        // Arrange
        final OwnedService service = new OwnedService(outputPort);
        final TestIdentifiable<Integer> foreign = new TestIdentifiable<>(ROW_ID, BOB);

        // Act / Assert
        assertThatThrownBy(() -> service.updateByIdIf(ROW_ID, EXPECTED, foreign))
            .isInstanceOf(RowOwnershipViolationException.class);
        then(outputPort).should(never()).updateByIdIf(any(), any(), any());
    }

    @Test
    void shouldHandStoreOnlyTheNamedFieldsWithoutPreparingWhenWritingByFieldName() {

        // Arrange
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID, SPENT);
        final Set<String> fields = Set.of(NAME_FIELD);
        given(outputPort.updateFieldsByIdIf(ROW_ID, EXPECTED, model, fields)).willReturn(Optional.of(model));

        // Act
        final Optional<TestIdentifiable<Integer>> written
            = new PreparingService(outputPort, new TestIdentifiable<>(ROW_ID, PREPARED)).updateFieldsByIdIf(ROW_ID,
                EXPECTED, model, fields);

        // Assert
        assertThat(written).as("a partial write is not a replacement: nothing is prepared over it").containsSame(model);
    }

    @Test
    void shouldReturnEmptyWhenStoreMatchedNoRowForFieldWrite() {

        // Arrange
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID, SPENT);
        final Set<String> fields = Set.of(NAME_FIELD);
        given(outputPort.updateFieldsByIdIf(ROW_ID, EXPECTED, model, fields)).willReturn(Optional.empty());

        // Act / Assert
        assertThat(new PlainService(outputPort, List.of()).updateFieldsByIdIf(ROW_ID, EXPECTED, model, fields))
            .isEmpty();
    }

    @Test
    void shouldNeverReachStoreWhenGuardRefusesFieldWrite() {

        // Arrange
        final WriteGuard<Integer, TestIdentifiable<Integer>> refusing = attempt -> {

            throw new DomainInvariantException(REFUSED);
        };
        final PlainService service = new PlainService(outputPort, List.of(refusing));
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID);
        final Set<String> fields = Set.of(NAME_FIELD);

        // Act / Assert
        assertThatThrownBy(() -> service.updateFieldsByIdIf(ROW_ID, EXPECTED, model, fields))
            .isInstanceOf(DomainInvariantException.class);
        then(outputPort).shouldHaveNoInteractions();
    }

    @Test
    void shouldRefuseFieldWriteNamingServerOwnedFieldWithoutReachingStore() {

        // Arrange
        final PlainService service = new PlainService(outputPort, List.of()) {

            @Override
            public Set<String> serverOwnedFields() {

                return Set.of(NAME_FIELD);
            }
        };
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID);
        final Set<String> fields = Set.of(NAME_FIELD);

        // Act / Assert
        assertThatThrownBy(() -> service.updateFieldsByIdIf(ROW_ID, EXPECTED, model, fields))
            .isInstanceOf(InvalidInputException.class);
        then(outputPort).shouldHaveNoInteractions();
    }

    @Test
    void shouldRefuseFieldWriteNamingNoField() {

        // Arrange
        final PlainService service = new PlainService(outputPort, List.of());
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(ROW_ID);
        final Set<String> none = Set.of();

        // Act / Assert
        assertThatThrownBy(() -> service.updateFieldsByIdIf(ROW_ID, EXPECTED, model, none))
            .isInstanceOf(InvalidInputException.class);
        then(outputPort).shouldHaveNoInteractions();
    }

    @Test
    void shouldHandStoreModelClaimedForCallerWhenOwnedFieldWrite() {

        // Arrange
        final TestIdentifiable<Integer> claimed = new TestIdentifiable<>(ROW_ID, ALICE);
        final Set<String> fields = Set.of(NAME_FIELD);
        given(outputPort.updateFieldsByIdIf(ROW_ID, EXPECTED, claimed, fields)).willReturn(Optional.of(claimed));

        // Act
        final Optional<TestIdentifiable<Integer>> written
            = new OwnedService(outputPort).updateFieldsByIdIf(ROW_ID, EXPECTED, new TestIdentifiable<>(ROW_ID), fields);

        // Assert
        assertThat(written).contains(claimed);
    }

    @Test
    void shouldRefuseFieldWriteNamingAnotherOwnerWhenEntityIsOwned() {

        // Arrange
        final OwnedService service = new OwnedService(outputPort);
        final TestIdentifiable<Integer> foreign = new TestIdentifiable<>(ROW_ID, BOB);
        final Set<String> fields = Set.of(NAME_FIELD);

        // Act / Assert
        assertThatThrownBy(() -> service.updateFieldsByIdIf(ROW_ID, EXPECTED, foreign, fields))
            .isInstanceOf(RowOwnershipViolationException.class);
        then(outputPort).should(never()).updateFieldsByIdIf(any(), any(), any(), any());
    }

    /**
     * An unowned service over the mocked port and a fixed guard list.
     */
    private static class PlainService implements ServiceUpdateByIdIf<Integer, TestIdentifiable<Integer>> {

        /** The port deciding the conditional write. */
        private final OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> port;

        /** The guards consulted before the write. */
        private final List<WriteGuard<Integer, TestIdentifiable<Integer>>> guards;

        /** Whether the addressed row is visible to the caller. */
        private final boolean visible;

        PlainService(
            final OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> outputPort,
            final List<WriteGuard<Integer, TestIdentifiable<Integer>>> writeGuards) {

            this(outputPort, writeGuards, true);
        }

        PlainService(
            final OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> outputPort,
            final List<WriteGuard<Integer, TestIdentifiable<Integer>>> writeGuards, final boolean rowVisible) {

            this.port = outputPort;
            this.guards = writeGuards;
            this.visible = rowVisible;
        }

        @Override
        public OutputPortExistsById<Integer> getOutputPortExistsById() {

            return id -> visible;
        }

        @Override
        public OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> getOutputPortUpdateByIdIf() {

            return port;
        }

        @Override
        public List<WriteGuard<Integer, TestIdentifiable<Integer>>> getWriteGuards() {

            return guards;
        }
    }

    /**
     * A service whose replacement stores a fixed prepared model.
     */
    private static final class PreparingService extends PlainService {

        /** The model every replacement is prepared into. */
        private final TestIdentifiable<Integer> prepared;

        PreparingService(
            final OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> outputPort,
            final TestIdentifiable<Integer> preparedModel) {

            super(outputPort, List.of());
            this.prepared = preparedModel;
        }

        @Override
        public TestIdentifiable<Integer> prepareUpdate(final Integer id, final TestIdentifiable<Integer> model) {

            return prepared;
        }
    }

    /**
     * An owned service whose caller owns their rows and reads shared ones; a
     * model's owner is its name.
     */
    private static final class OwnedService extends PlainService
        implements ServiceUpdateByIdIfOwned<Integer, TestIdentifiable<Integer>>,
        ServiceOwnerClaims<TestIdentifiable<Integer>> {

        OwnedService(final OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> outputPort) {

            this(outputPort, true);
        }

        OwnedService(
            final OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> outputPort, final boolean rowVisible) {

            super(outputPort, List.of(), rowVisible);
        }

        @Override
        public OwnershipScope ownershipScope() {

            return OwnershipScope.ownedAndShared(ALICE);
        }

        @Override
        public String getModelName() {

            return "TestIdentifiable";
        }

        @Override
        public @Nullable Object ownerOf(final TestIdentifiable<Integer> model) {

            return model.name();
        }

        @Override
        public TestIdentifiable<Integer> withOwner(final TestIdentifiable<Integer> model, final Object owner) {

            return new TestIdentifiable<>(model.id(), (String) owner);
        }
    }
}
