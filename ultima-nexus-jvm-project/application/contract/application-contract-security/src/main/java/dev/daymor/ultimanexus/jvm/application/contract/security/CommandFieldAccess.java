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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Objects;
import java.util.Set;
import java.util.function.BiFunction;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.contract.writable.CommandWriteCheck;

/**
 * The restricted-field check a command surface applies to each model it is
 * about to write, on behalf of the principal the surface acts for.
 *
 * <p>
 * A command line or a broker message carries no signed-in user, so the
 * surface acts for a principal its deployment configures explicitly — and
 * one configured with no roles may write no restricted field. The generated
 * command binding builds one of these from the entity's restricted fields, a
 * reader of those fields on its model, and the configured principal's roles;
 * the dispatcher calls {@link #checkCreate} before a save,
 * {@link #checkReplace} before an update and {@link #checkPatch} before a patch. It is one
 * {@link CommandWriteCheck}; the binding runs the entity's constraint check
 * after it.
 * </p>
 *
 * {@snippet :
 *
 * CommandFieldAccess<Payroll> access = new CommandFieldAccess<>(
 *     RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite("salary", Set.of("PAYROLL"), true))),
 *     (payroll, field) -> "salary".equals(field) ? payroll.salary() : null, principal.roles());
 *
 * access.checkCreate(payroll); // refuses a salary supplied without PAYROLL, or a missing one
 * }
 *
 * @param  <M>         the written model type.
 * @param  writes      the entity's restricted fields.
 * @param  reader      reads a restricted field's value from a model,
 *                     {@code null} when the model does not carry it.
 * @param  actingRoles the roles of the principal the surface acts for.
 * @author             Malcolm Rozé
 * @see                RestrictedFieldWrites
 * @since              0.9.0
 */
public record CommandFieldAccess<M>(
    RestrictedFieldWrites writes, BiFunction<M, String, @Nullable Object> reader, Set<String> actingRoles)
    implements CommandWriteCheck<M> {

    /**
     * Canonical constructor rejecting absent components and copying the
     * roles.
     *
     * @param writes      the restricted fields.
     * @param reader      the field reader.
     * @param actingRoles the acting principal's roles.
     */
    public CommandFieldAccess {

        Objects.requireNonNull(writes, "writes");
        Objects.requireNonNull(reader, "reader");
        actingRoles = Set.copyOf(actingRoles);
    }

    /**
     * Returns the access of an entity that restricts no field, which refuses
     * nothing.
     *
     * {@snippet :
     *
     * CommandFieldAccess<Order> open = CommandFieldAccess.none();
     * }
     *
     * @param  <M> the written model type.
     * @return     the unrestricted access.
     */
    public static <M> CommandFieldAccess<M> none() {

        return new CommandFieldAccess<>(RestrictedFieldWrites.none(), (model, field) -> null, Set.of());
    }

    /**
     * Refuses a create that supplies a field the principal may not write, or
     * leaves out a restricted field a create must carry.
     *
     * @param model the model about to be created.
     */
    @Override
    public void checkCreate(final M model) {

        check(model, WriteKind.CREATE);
    }

    /**
     * Refuses an update that supplies a field the principal may not write.
     * A field the update leaves out keeps its stored value, so its absence is
     * never refused.
     *
     * @param model the model about to be written over the stored row.
     */
    @Override
    public void checkReplace(final M model) {

        check(model, WriteKind.REPLACE);
    }

    /**
     * Refuses a patch that supplies a field the principal may not write. A
     * field the patch leaves out keeps its stored value, so its absence is
     * never refused.
     *
     * @param model the partial model about to be merged into the stored row.
     */
    @Override
    public void checkPatch(final M model) {

        check(model, WriteKind.REPLACE);
    }

    private void check(final M model, final WriteKind kind) {

        writes.enforce(field -> reader.apply(model, field), kind, RestrictedFieldWrites.heldBy(actingRoles));
    }
}
