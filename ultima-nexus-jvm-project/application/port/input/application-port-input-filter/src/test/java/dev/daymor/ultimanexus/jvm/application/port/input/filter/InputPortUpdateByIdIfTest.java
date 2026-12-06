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

package dev.daymor.ultimanexus.jvm.application.port.input.filter;

import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.application.contract.filter.FilterRequest;
import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.port.output.filter.OutputPortUpdateByIdIf;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link InputPortUpdateByIdIf}'s replacement: the addressed identifier is authoritative, as in every
 * other replacement by identifier.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class InputPortUpdateByIdIfTest {

    /** The identifier addressed. */
    private static final int ID = 7;

    /** An identifier other than the one addressed. */
    private static final int OTHER_ID = 8;

    /** The name every replacement carries. */
    private static final String NAME = "next";

    /** The port under test over a row the caller can see, writing through to an output port that echoes the model. */
    private final InputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> port = portOver(true);

    @Test
    void shouldWriteWhenTheReplacementOmitsItsId() {

        final Optional<TestIdentifiable<Integer>> written
            = port.updateByIdIf(ID, FilterRequest.empty(), new TestIdentifiable<>(null, NAME));

        assertThat(written).isPresent();
    }

    @Test
    void shouldWriteWhenTheReplacementCarriesTheAddressedId() {

        final Optional<TestIdentifiable<Integer>> written
            = port.updateByIdIf(ID, FilterRequest.empty(), new TestIdentifiable<>(ID, NAME));

        assertThat(written).isPresent();
    }

    @Test
    void shouldRefuseWhenTheReplacementCarriesAnotherId() {

        assertThatThrownBy(() -> port.updateByIdIf(ID, FilterRequest.empty(), new TestIdentifiable<>(OTHER_ID, NAME)))
            .isInstanceOf(InvalidInputException.class);
    }

    @Test
    void shouldAnswerAbsentNotRefusedWhenTheRowIsHiddenFromTheCallerAndTheReplacementCarriesAnotherId() {

        final InputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> hidden = portOver(false);

        assertThat(hidden.updateByIdIf(ID, FilterRequest.empty(), new TestIdentifiable<>(OTHER_ID, NAME))).isEmpty();
    }

    @Test
    void shouldWriteNothingForRowHiddenFromTheCallerWhoseReplacementCarriesAnotherId() {

        final EchoingOutputPort store = new EchoingOutputPort();
        final InputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> hidden = portOver(false, store);

        hidden.updateByIdIf(ID, FilterRequest.empty(), new TestIdentifiable<>(OTHER_ID, NAME));

        assertThat(store.writes).isZero();
    }

    private static InputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> portOver(final boolean visible) {

        return portOver(visible, new EchoingOutputPort());
    }

    private static InputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> portOver(
        final boolean visible, final EchoingOutputPort store) {

        return new InputPortUpdateByIdIf<>() {

            @Override
            public OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> getOutputPortUpdateByIdIf() {

                return store;
            }

            @Override
            public OutputPortExistsById<Integer> getOutputPortExistsById() {

                return id -> visible;
            }
        };
    }

    /** An output port that writes whatever it is given. */
    private static final class EchoingOutputPort implements OutputPortUpdateByIdIf<Integer, TestIdentifiable<Integer>> {

        /** How many writes reached the store. */
        private int writes;

        @Override
        public Optional<TestIdentifiable<Integer>> updateByIdIf(
            final Integer id, final FilterRequest expected, final TestIdentifiable<Integer> model) {

            writes++;
            return Optional.of(model);
        }

        @Override
        public Optional<TestIdentifiable<Integer>> updateFieldsByIdIf(
            final Integer id, final FilterRequest expected, final TestIdentifiable<Integer> model,
            final Set<String> fields) {

            return Optional.of(model);
        }
    }
}
