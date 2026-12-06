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

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;

/**
 * The neutral reading of an entity's {@code @ExposeCli}.
 *
 * <p>
 * Carried on {@link AdapterPlan} when the CLI input adapter is present, this
 * record holds the command-group {@code command} name the write subcommands
 * are nested under and the {@code operations} scope narrowing which write
 * operations the CLI adapter carries — mirroring {@code @ExposeCli}'s members.
 * An empty {@code command} defers to the generator's entity-name derivation;
 * an empty {@code operations} set carries every write operation the core
 * enables.
 * </p>
 *
 * {@snippet :
 * AdapterPlan plan = SourceAdapterPlanReader.resolve(typeElement);
 * CliDirective cli = plan.cliDirective();
 *
 * if (cli != null && cli.carriesOperation(CrudOperation.SAVE)) {
 *
 *     // emit the save subcommand
 * }
 * }
 *
 * @param  command    the command-group name, empty for entity-name
 *                    derivation.
 * @param  operations the write-operation scope, empty for all.
 * @author            Malcolm Rozé
 * @see               AdapterPlan
 * @since             0.9.0
 */
public record CliDirective(String command, Set<CrudOperation> operations) {

    /**
     * Canonical constructor copying the operation scope into an
     * iteration-stable, unmodifiable {@link EnumSet}.
     *
     * @param command    the command-group name.
     * @param operations the write-operation scope.
     */
    public CliDirective {

        Objects.requireNonNull(command, "command");

        if (operations.isEmpty()) {

            operations = Collections.unmodifiableSet(EnumSet.noneOf(CrudOperation.class));
        } else {

            operations = Collections.unmodifiableSet(EnumSet.copyOf(operations));
        }
    }

    /**
     * Returns the write-operation scope as an unmodifiable,
     * iteration-stable view that never exposes the stored set.
     *
     * @return the carried write operations, or empty for all.
     */
    @Override
    public Set<CrudOperation> operations() {

        if (operations.isEmpty()) {

            return Set.of();
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(operations));
    }

    /**
     * Returns whether the CLI adapter carries the given write operation,
     * honouring the {@link #operations()} scope.
     *
     * <p>
     * An empty scope (the default) carries every operation, so this returns
     * {@code true} for any operation; a non-empty scope carries only the
     * operations it names.
     * </p>
     *
     * @param  operation the write operation to test.
     * @return           {@code true} when the CLI adapter carries the
     *                   operation.
     */
    public boolean carriesOperation(final CrudOperation operation) {

        return operations.isEmpty() || operations.contains(operation);
    }
}
