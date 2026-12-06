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
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import dev.daymor.ultimanexus.jvm.application.contract.readable.VersionedResult;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteAttempt;
import dev.daymor.ultimanexus.jvm.application.contract.writable.WriteGuard;
import dev.daymor.ultimanexus.jvm.application.exception.DomainInvariantException;
import dev.daymor.ultimanexus.jvm.application.port.output.readable.OutputPortExistsById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortDeleteById;
import dev.daymor.ultimanexus.jvm.application.port.output.writable.OutputPortSave;
import dev.daymor.ultimanexus.jvm.domain.identifiable.testing.TestIdentifiable;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;

/**
 * Unit tests for {@link ServiceWriteGuarded} as the blocking write services
 * consult it: every guard sees the attempt before the output port, and the
 * first refusal stops the write.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class ServiceWriteGuardedTest {

    /** The refusal message a guard raises. */
    private static final String REFUSED = "refused";

    /** The identifier of the row a delete targets. */
    private static final int ROW_ID = 7;

    /** Mock output port for save operations. */
    @Mock
    private OutputPortSave<TestIdentifiable<Integer>> outputPortSave;

    /** Mock output port for delete operations. */
    @Mock
    private OutputPortDeleteById<Integer> outputPortDelete;

    /** Mock existence check a delete runs first. */
    @Mock
    private OutputPortExistsById<Integer> outputPortExists;

    @Test
    void shouldSaveWhenEveryGuardAllowsTheCreate() {

        // Arrange
        final List<WriteAttempt<Integer, TestIdentifiable<Integer>>> seen = new ArrayList<>();
        final TestIdentifiable<Integer> model = new TestIdentifiable<>(null);
        final TestIdentifiable<Integer> saved = new TestIdentifiable<>(1);
        given(outputPortSave.saveVersioned(model)).willReturn(VersionedResult.of(saved));
        final GuardedService service = new GuardedService(List.of(seen::add));

        // Act
        final TestIdentifiable<Integer> result = service.save(model);

        // Assert
        assertThat(result).isSameAs(saved);
        assertThat(seen).containsExactly(new WriteAttempt.Create<>(model));
    }

    @Test
    void shouldNotSaveWhenGuardRefusesTheCreate() {

        // Arrange
        final GuardedService service = new GuardedService(List.of(attempt -> {

            throw new DomainInvariantException(REFUSED);
        }));

        // Act / Assert
        assertThatThrownBy(() -> service.save(new TestIdentifiable<>(null)))
            .isInstanceOf(DomainInvariantException.class)
            .hasMessage(REFUSED);
        then(outputPortSave).should(never()).saveVersioned(any());
    }

    @Test
    void shouldStopAtTheFirstRefusalWhenSeveralGuardsAreDeclared() {

        // Arrange
        final List<WriteAttempt<Integer, TestIdentifiable<Integer>>> later = new ArrayList<>();
        final GuardedService service = new GuardedService(List.of(attempt -> {

            throw new DomainInvariantException(REFUSED);
        }, later::add));

        // Act / Assert
        assertThatThrownBy(() -> service.deleteById(ROW_ID)).isInstanceOf(DomainInvariantException.class);
        assertThat(later).isEmpty();
        then(outputPortDelete).should(never()).deleteById(any());
    }

    @Test
    void shouldDeleteWhenTheGuardAllowsTheDelete() {

        // Arrange
        final List<WriteAttempt<Integer, TestIdentifiable<Integer>>> seen = new ArrayList<>();
        given(outputPortExists.existsById(ROW_ID)).willReturn(true);
        final GuardedService service = new GuardedService(List.of(seen::add));

        // Act
        service.deleteById(ROW_ID);

        // Assert
        assertThat(seen).containsExactly(new WriteAttempt.Delete<>(ROW_ID));
        then(outputPortDelete).should().deleteById(ROW_ID);
    }

    /**
     * A service carrying both a create and a delete, guarded by the given guards.
     */
    private final class GuardedService
        implements ServiceSave<Integer, TestIdentifiable<Integer>>,
        ServiceDeleteById<Integer, TestIdentifiable<Integer>> {

        /** The guards the service consults. */
        private final List<WriteGuard<Integer, TestIdentifiable<Integer>>> guards;

        GuardedService(final List<WriteGuard<Integer, TestIdentifiable<Integer>>> declared) {

            this.guards = declared;
        }

        @Override
        public List<WriteGuard<Integer, TestIdentifiable<Integer>>> getWriteGuards() {

            return guards;
        }

        @Override
        public OutputPortSave<TestIdentifiable<Integer>> getOutputPortSave() {

            return outputPortSave;
        }

        @Override
        public OutputPortDeleteById<Integer> getOutputPortDeleteById() {

            return outputPortDelete;
        }

        @Override
        public OutputPortExistsById<Integer> getOutputPortExistsById() {

            return outputPortExists;
        }

        @SuppressWarnings("unchecked")
        @Override
        public Class<TestIdentifiable<Integer>> getModelClass() {

            return (Class<TestIdentifiable<Integer>>) (Class<?>) TestIdentifiable.class;
        }
    }
}
