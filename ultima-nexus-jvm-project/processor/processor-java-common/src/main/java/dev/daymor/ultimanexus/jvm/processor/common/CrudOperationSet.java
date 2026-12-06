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

package dev.daymor.ultimanexus.jvm.processor.common;

import java.util.EnumSet;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * An immutable set of CRUD operations selected for code generation.
 *
 * <p>
 * This value type wraps an {@link EnumSet} of operation names and
 * provides convenience query methods for each operation. It is
 * typically constructed from the {@code operations} attribute of
 * a code-generation annotation during annotation processing.
 * </p>
 *
 * <p>
 * The operation names correspond to the values of the
 * {@code CrudOperation} enum defined in the annotation module:
 * {@code SAVE}, {@code FIND_BY_ID}, {@code FIND_ALL},
 * {@code COUNT}, {@code EXISTS_BY_ID}, {@code UPDATE_BY_ID},
 * {@code PATCH_BY_ID}, and {@code DELETE_BY_ID}.
 * </p>
 *
 * {@snippet :
 * CrudOperationSet ops = CrudOperationSet.of("SAVE", "FIND_BY_ID");
 *
 * ops.hasSave();      // true
 * ops.hasFindById();  // true
 * ops.hasDeleteById(); // false
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SuppressWarnings({
    "PMD.LooseCoupling", "PMD.TooManyMethods"
})
public final class CrudOperationSet {

    /**
     * Enum mirroring the annotation-module {@code CrudOperation}
     * so that this module does not depend on annotation-jvm at
     * compile time.
     */
    private enum Op {

        /**
         * Save operation.
         */
        SAVE,

        /**
         * Save operation reachable from inside the application only.
         */
        SAVE_INTERNAL,

        /**
         * Find by ID operation.
         */
        FIND_BY_ID,

        /**
         * Find all with pagination operation.
         */
        FIND_ALL,

        /**
         * Total row-count operation.
         */
        COUNT,

        /**
         * Filter-aware aggregation operation.
         */
        AGGREGATE,

        /**
         * Exists by ID operation.
         */
        EXISTS_BY_ID,

        /**
         * Update by ID operation.
         */
        UPDATE_BY_ID,

        /**
         * Patch by ID operation.
         */
        PATCH_BY_ID,

        /**
         * Delete by ID operation.
         */
        DELETE_BY_ID
    }

    /**
     * The backing set of operations.
     */
    private final EnumSet<Op> operations;

    private CrudOperationSet(final EnumSet<Op> operations) {

        this.operations = operations;
    }

    /**
     * Creates an operation set containing all CRUD operations.
     *
     * {@snippet :
     * CrudOperationSet all = CrudOperationSet.all();
     *
     * all.hasSave();      // true
     * all.hasDeleteById(); // true
     * }
     *
     * <p>
     * {@code SAVE_INTERNAL} is not part of it: the default save is exposed.
     * </p>
     *
     * @return a set with every operation included
     */
    public static CrudOperationSet all() {

        return new CrudOperationSet(EnumSet.complementOf(EnumSet.of(Op.SAVE_INTERNAL)));
    }

    /**
     * Creates an operation set from the given operation names.
     *
     * <p>
     * Each name must match one of the {@code CrudOperation} enum
     * constants: {@code SAVE}, {@code FIND_BY_ID},
     * {@code FIND_ALL}, {@code EXISTS_BY_ID},
     * {@code UPDATE_BY_ID}, {@code PATCH_BY_ID},
     * {@code DELETE_BY_ID}.
     * </p>
     *
     * {@snippet :
     *
     * CrudOperationSet ops = CrudOperationSet.of("SAVE", "FIND_BY_ID");
     * }
     *
     * @param  names the operation names
     * @return       an operation set containing the given operations
     */
    public static CrudOperationSet of(final String... names) {

        final EnumSet<Op> set = EnumSet.noneOf(Op.class);

        for (final String name: names) {

            set.add(Op.valueOf(name));
        }
        return new CrudOperationSet(set);
    }

    /**
     * Returns whether the service, input port, output port and
     * repository carry a save: requested as {@code SAVE} or as
     * {@code SAVE_INTERNAL}.
     *
     * @return {@code true} if save is present
     */
    public boolean hasSave() {

        return operations.contains(Op.SAVE) || operations.contains(Op.SAVE_INTERNAL);
    }

    /**
     * Returns whether a transport (REST, typed client, GraphQL, gRPC,
     * messaging, CLI) exposes the save: only an explicit {@code SAVE}
     * does, {@code SAVE_INTERNAL} keeps the save inside the application.
     *
     * {@snippet :
     *
     * CrudOperationSet ops = CrudOperationSet.of("SAVE_INTERNAL");
     * ops.hasSave();      // true
     * ops.exposesSave();  // false
     * }
     *
     * @return {@code true} if a transport exposes save
     */
    public boolean exposesSave() {

        return operations.contains(Op.SAVE);
    }

    /**
     * Returns whether the find-by-ID operation is included.
     *
     * @return {@code true} if find-by-ID is present
     */
    public boolean hasFindById() {

        return operations.contains(Op.FIND_BY_ID);
    }

    /**
     * Returns whether the find-all (paginated) operation is
     * included.
     *
     * @return {@code true} if find-all is present
     */
    public boolean hasFindAll() {

        return operations.contains(Op.FIND_ALL);
    }

    /**
     * Returns whether the row-count operation is included.
     *
     * @return {@code true} if count is present
     */
    public boolean hasCount() {

        return operations.contains(Op.COUNT);
    }

    /**
     * Returns whether the filter-aware aggregation operation is
     * included.
     *
     * @return {@code true} if aggregation is present
     */
    public boolean hasAggregate() {

        return operations.contains(Op.AGGREGATE);
    }

    /**
     * Returns whether the exists-by-ID operation is included.
     *
     * @return {@code true} if exists-by-ID is present
     */
    public boolean hasExistsById() {

        return operations.contains(Op.EXISTS_BY_ID);
    }

    /**
     * Returns whether the update-by-ID operation is included.
     *
     * @return {@code true} if update-by-ID is present
     */
    public boolean hasUpdateById() {

        return operations.contains(Op.UPDATE_BY_ID);
    }

    /**
     * Returns whether the patch-by-ID operation is included.
     *
     * @return {@code true} if patch-by-ID is present
     */
    public boolean hasPatchById() {

        return operations.contains(Op.PATCH_BY_ID);
    }

    /**
     * Returns whether the delete-by-ID operation is included.
     *
     * @return {@code true} if delete-by-ID is present
     */
    public boolean hasDeleteById() {

        return operations.contains(Op.DELETE_BY_ID);
    }

    /**
     * Returns a copy of this set with all write operations removed.
     *
     * <p>
     * Write operations are {@code SAVE}, {@code UPDATE_BY_ID},
     * {@code PATCH_BY_ID}, and {@code DELETE_BY_ID}. This is used
     * by the CRUD generator when the entity is annotated
     * {@code @Persistence(immutable = true)} — the registered
     * backend extension emits its read-only marker (for example
     * Hibernate's {@code @Immutable}), and the framework mirrors
     * that at the API surface by skipping the matching controller
     * and service methods.
     * </p>
     *
     * {@snippet :
     *
     * CrudOperationSet readOnly = ops.withoutWriteOps();
     * readOnly.hasSave();         // false
     * readOnly.hasFindById();     // preserved
     * }
     *
     * @return a new read-only operation set
     */
    public CrudOperationSet withoutWriteOps() {

        final EnumSet<Op> copy = EnumSet.copyOf(operations);
        copy.remove(Op.SAVE);
        copy.remove(Op.SAVE_INTERNAL);
        copy.remove(Op.UPDATE_BY_ID);
        copy.remove(Op.PATCH_BY_ID);
        copy.remove(Op.DELETE_BY_ID);
        return new CrudOperationSet(copy);
    }

    /**
     * Returns a copy of this set that also carries {@code SAVE} and
     * {@code UPDATE_BY_ID}: the persistence ports a state-machine transition
     * writes through.
     *
     * <p>
     * A transition loads a row and writes it back, so the output port and the
     * persistence adapter need the write ports even when the entity exposes no
     * write route. The result is for the persistence layer only — the routes,
     * services and input ports keep following the declared operations, so a
     * read-only entity stays read-only on the wire.
     * </p>
     *
     * {@snippet :
     *
     * CrudOperationSet persisted = CrudOperationSet.of("FIND_BY_ID").withTransitionWrites();
     * persisted.hasUpdateById(); // true
     * }
     *
     * @return a new operation set including the transition write ports
     */
    public CrudOperationSet withTransitionWrites() {

        final EnumSet<Op> copy = EnumSet.copyOf(operations);
        copy.add(Op.SAVE);
        copy.add(Op.UPDATE_BY_ID);
        return new CrudOperationSet(copy);
    }

    /**
     * Returns a copy of this set carrying the whole by-id write surface when it carries any part of it: update,
     * delete and exists.
     *
     * <p>
     * An owned entity's store fulfils one scope-taking port covering the three, because they must narrow on the
     * same scope. A state machine asks for the update alone and a listed delete for no update, yet the port still
     * carries all three, so the store has to implement them. Sets without a by-id write are returned unchanged.
     * </p>
     *
     * {@snippet :
     *
     * CrudOperationSet owned = CrudOperationSet.of("UPDATE_BY_ID").withOwnedWritePort();
     * owned.hasDeleteById(); // true
     * }
     *
     * @return a set with the full by-id write surface, or this one when it has none
     */
    public CrudOperationSet withOwnedWritePort() {

        if (!hasExistsById() && !hasUpdateById() && !hasPatchById() && !hasDeleteById()) {

            return this;
        }
        final EnumSet<Op> copy = EnumSet.copyOf(operations);
        copy.add(Op.EXISTS_BY_ID);
        copy.add(Op.UPDATE_BY_ID);
        copy.add(Op.DELETE_BY_ID);
        return new CrudOperationSet(copy);
    }

    /**
     * Returns a copy of this set keeping only the store-free write
     * operations {@code SAVE}, {@code UPDATE_BY_ID}, and
     * {@code DELETE_BY_ID}.
     *
     * <p>
     * Used by the messaging output adapter: a publish-instead-of-persist
     * write path has no store to read from, so read operations and
     * {@code PATCH_BY_ID} (which loads the current state) are dropped.
     * </p>
     *
     * {@snippet :
     *
     * CrudOperationSet writes = ops.writeOpsOnly();
     * writes.hasSave();     // preserved
     * writes.hasFindById(); // false
     * }
     *
     * @return a new write-only operation set
     */
    public CrudOperationSet writeOpsOnly() {

        final EnumSet<Op> copy = EnumSet.noneOf(Op.class);

        if (operations.contains(Op.SAVE)) {

            copy.add(Op.SAVE);
        }

        if (operations.contains(Op.SAVE_INTERNAL)) {

            copy.add(Op.SAVE_INTERNAL);
        }

        if (operations.contains(Op.UPDATE_BY_ID)) {

            copy.add(Op.UPDATE_BY_ID);
        }

        if (operations.contains(Op.DELETE_BY_ID)) {

            copy.add(Op.DELETE_BY_ID);
        }
        return new CrudOperationSet(copy);
    }

    /**
     * Returns whether any write operation is included.
     *
     * <p>
     * Write operations are {@code SAVE}, {@code UPDATE_BY_ID},
     * {@code PATCH_BY_ID}, and {@code DELETE_BY_ID}.
     * </p>
     *
     * @return {@code true} if any write operation is present
     */
    public boolean hasAnyWriteOp() {

        return hasSave() || hasUpdateById() || hasPatchById() || hasDeleteById();
    }

    /**
     * Returns whether any read-side operation that requires
     * find-by-ID repository support is included.
     *
     * <p>
     * This is true when {@code FIND_BY_ID}, {@code UPDATE_BY_ID},
     * or {@code PATCH_BY_ID} is present, since update and patch
     * operations depend on fetching the existing entity.
     * </p>
     *
     * @return {@code true} if repository find-by-ID is needed
     */
    public boolean needsRepositoryFindById() {

        return hasFindById() || hasUpdateById() || hasPatchById();
    }

    /**
     * Returns whether any operation that requires an exists-by-ID
     * repository check is included.
     *
     * <p>
     * This is true when {@code EXISTS_BY_ID},
     * {@code UPDATE_BY_ID}, {@code PATCH_BY_ID}, or
     * {@code DELETE_BY_ID} is present, since those operations
     * validate entity existence before proceeding.
     * </p>
     *
     * @return {@code true} if repository exists-by-ID is needed
     */
    public boolean needsRepositoryExistsById() {

        return hasExistsById() || hasUpdateById() || hasPatchById() || hasDeleteById();
    }

    /**
     * Returns an unmodifiable view of the operation names in this
     * set.
     *
     * {@snippet :
     *
     * Set<String> names = ops.operationNames();
     * // e.g. ["SAVE", "FIND_BY_ID"]
     * }
     *
     * @return the operation names
     */
    public Set<String> operationNames() {

        final EnumSet<Op> copy = EnumSet.copyOf(operations);
        final Set<String> names = new LinkedHashSet<>();

        for (final Op op: copy) {

            names.add(op.name());
        }
        return Set.copyOf(names);
    }

    @Override
    public boolean equals(final Object obj) {

        return this == obj || (obj instanceof final CrudOperationSet other && operations.equals(other.operations));
    }

    @Override
    public int hashCode() {

        return operations.hashCode();
    }

    @Override
    public String toString() {

        return "CrudOperationSet" + operations;
    }
}
