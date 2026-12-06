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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link CliDirective}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CliDirectiveTest {

    /** The sample command-group name used across the cases. */
    private static final String COMMAND = "dispatch";

    /** The AssertJ description asserting the save operation is carried. */
    private static final String SAVE_CARRIED = "save carried";

    @Test
    void shouldCarryEveryOperationWhenScopeIsEmpty() {

        final CliDirective directive = new CliDirective(COMMAND, EnumSet.noneOf(CrudOperation.class));

        assertThat(directive.carriesOperation(CrudOperation.SAVE)).as(SAVE_CARRIED).isTrue();
        assertThat(directive.carriesOperation(CrudOperation.DELETE_BY_ID)).as("delete carried").isTrue();
    }

    @Test
    void shouldCarryOnlyTheNamedOperationsWhenScopeIsNonEmpty() {

        final CliDirective directive = new CliDirective("", EnumSet.of(CrudOperation.SAVE));

        assertThat(directive.carriesOperation(CrudOperation.SAVE)).as(SAVE_CARRIED).isTrue();
        assertThat(directive.carriesOperation(CrudOperation.UPDATE_BY_ID)).as("update scoped out").isFalse();
    }

    @Test
    void shouldDefensivelyCopyTheOperationScopeSoExternalMutationDoesNotLeak() {

        final Set<CrudOperation> mutable = EnumSet.of(CrudOperation.SAVE);
        final CliDirective directive = new CliDirective(COMMAND, mutable);

        mutable.add(CrudOperation.DELETE_BY_ID);

        assertThat(directive.carriesOperation(CrudOperation.DELETE_BY_ID)).as("external mutation does not leak")
            .isFalse();
    }

    @Test
    void shouldRejectMutationOfTheStoredOperationScope() {

        final CliDirective directive = new CliDirective(COMMAND, EnumSet.of(CrudOperation.SAVE));

        assertThatThrownBy(() -> directive.operations().add(CrudOperation.DELETE_BY_ID))
            .as("stored scope is unmodifiable")
            .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void shouldRejectNullCommand() {

        assertThatThrownBy(() -> new CliDirective(null, EnumSet.noneOf(CrudOperation.class)))
            .as("null command rejected")
            .isInstanceOf(NullPointerException.class);
    }
}
