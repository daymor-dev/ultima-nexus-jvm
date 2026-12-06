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

import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;
import dev.daymor.ultimanexus.jvm.application.exception.RestrictedFieldWriteException;

/**
 * The fields of one entity that only some principals may write, and the check
 * every write surface applies to them.
 *
 * <p>
 * A REST body is checked by the serializer's write guard. The other surfaces —
 * the command line, broker messages, the server-side forms — hand the model
 * straight to the input ports, so no serializer stands between the caller and
 * a restricted field. They run this check instead, with the principal the
 * surface acts for, so every surface refuses the same writes:
 * </p>
 * <ul>
 * <li>a field supplied by a principal holding none of its roles is refused,
 * whether the write creates or replaces the row;</li>
 * <li>a field a create must carry and the create left out is reported as
 * missing, naming the field — so a create no principal of this surface could
 * complete fails with a reason rather than at the database.</li>
 * </ul>
 *
 * <p>
 * A {@code null} value is an absent one. A surface whose inputs arrive as text
 * maps a blank input to {@code null} before asking.
 * </p>
 *
 * {@snippet :
 *
 * RestrictedFieldWrites writes
 *     = RestrictedFieldWrites.of(List.of(new RestrictedFieldWrite("salary", Set.of("PAYROLL"), true)));
 *
 * // Throws RestrictedFieldWriteException: the operator does not hold PAYROLL.
 * writes.enforce(field -> payroll.salary(), WriteKind.CREATE, RestrictedFieldWrites.heldBy(Set.of("CLERK")));
 * }
 *
 * @param  writes      the restricted fields, in declaration order.
 * @param  maskedReads the fields a principal without their roles reads masked,
 *                     whose mask may not be written back.
 * @author             Malcolm Rozé
 * @see                RestrictedFieldWrite
 * @since              0.9.0
 */
public record RestrictedFieldWrites(List<RestrictedFieldWrite> writes, List<MaskedReadWrite> maskedReads)
    implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** The check of an entity that restricts no field. */
    private static final RestrictedFieldWrites NOTHING_RESTRICTED = new RestrictedFieldWrites(List.of(), List.of());

    /**
     * Canonical constructor copying the fields while keeping their order.
     *
     * @param writes      the restricted fields.
     * @param maskedReads the fields read masked by a principal without their
     *                    roles.
     */
    public RestrictedFieldWrites {

        writes = List.copyOf(writes);
        maskedReads = List.copyOf(maskedReads);
    }

    /**
     * Returns the check over the given restricted fields.
     *
     * {@snippet :
     *
     * RestrictedFieldWrites writes = RestrictedFieldWrites.of(List.of(salary));
     * }
     *
     * @param  writes the restricted fields.
     * @return        the check.
     */
    public static RestrictedFieldWrites of(final List<RestrictedFieldWrite> writes) {

        return new RestrictedFieldWrites(writes, List.of());
    }

    /**
     * Returns the check over the given restricted fields and the fields whose
     * mask may not be written back.
     *
     * {@snippet :
     *
     * RestrictedFieldWrites writes = RestrictedFieldWrites.of(List.of(salary), List.of(taxId));
     * }
     *
     * @param  writes      the restricted fields.
     * @param  maskedReads the fields a principal without their roles reads
     *                     masked.
     * @return             the check.
     */
    public static
        RestrictedFieldWrites of(final List<RestrictedFieldWrite> writes, final List<MaskedReadWrite> maskedReads) {

        return new RestrictedFieldWrites(writes, maskedReads);
    }

    /**
     * Returns the check of an entity that restricts no field, which refuses
     * nothing.
     *
     * {@snippet :
     *
     * RestrictedFieldWrites.none().enforce(field -> null, WriteKind.CREATE, roles -> false); // passes
     * }
     *
     * @return the empty check.
     */
    public static RestrictedFieldWrites none() {

        return NOTHING_RESTRICTED;
    }

    /**
     * Returns the role check of a principal holding exactly the given roles.
     *
     * {@snippet :
     *
     * RoleCheck operator = RestrictedFieldWrites.heldBy(Set.of("PAYROLL"));
     * }
     *
     * @param  actingRoles the roles the principal holds.
     * @return             the check admitting a write any one of these roles
     *                     is named for.
     */
    public static RoleCheck heldBy(final Collection<String> actingRoles) {

        final Set<String> held = Set.copyOf(actingRoles);
        return roles -> roles.stream().anyMatch(held::contains);
    }

    /**
     * Returns whether the entity restricts any field.
     *
     * @return {@code true} when no field is restricted or masked.
     */
    public boolean isEmpty() {

        return writes.isEmpty() && maskedReads.isEmpty();
    }

    /**
     * Returns whether the principal may supply the named field — always, for
     * a field this entity does not restrict.
     *
     * {@snippet :
     *
     * if (!writes.writable("salary", viewer::canPerform)) {
     *
     *     salaryInput.setVisible(false);
     * }
     * }
     *
     * @param  field    the field's name.
     * @param  holdsAny the acting principal's role check.
     * @return          {@code true} when the principal may write the field.
     */
    public boolean writable(final String field, final RoleCheck holdsAny) {

        return find(field).map(write -> write.writableBy(holdsAny)).orElse(true);
    }

    /**
     * Returns whether the principal is shown the named field masked, so a form
     * editing a stored row must neither offer it nor submit what it shows — the
     * stored value is kept instead.
     *
     * {@snippet :
     *
     * if (writes.readsMasked("taxId", viewer::canPerform)) {
     *
     *     taxIdInput.setVisible(false);
     * }
     * }
     *
     * @param  field    the field's name.
     * @param  holdsAny the acting principal's role check.
     * @return          {@code true} for a field this entity masks on read and the
     *                  principal does not read in full.
     */
    public boolean readsMasked(final String field, final RoleCheck holdsAny) {

        return maskedReads.stream().anyMatch(read -> read.field().equals(field) && !read.readableBy(holdsAny));
    }

    /**
     * Returns whether a create must carry the named field because it is
     * restricted and required.
     *
     * @param  field the field's name.
     * @return       {@code true} for a restricted field a create must carry.
     */
    public boolean requiredOnCreate(final String field) {

        return find(field).map(RestrictedFieldWrite::requiredOnCreate).orElse(false);
    }

    /**
     * Returns the fields a create must carry that the principal may not
     * write — a create by this principal can never succeed while this list is
     * not empty, so a form says so instead of offering one.
     *
     * {@snippet :
     *
     * List<String> blocking = writes.unwritableRequired(viewer::canPerform);
     * }
     *
     * @param  holdsAny the acting principal's role check.
     * @return          the blocking fields' names, in declaration order.
     */
    public List<String> unwritableRequired(final RoleCheck holdsAny) {

        return writes.stream()
            .filter(write -> write.requiredOnCreate() && !write.writableBy(holdsAny))
            .map(RestrictedFieldWrite::field)
            .toList();
    }

    /**
     * Returns why the write is refused, or empty when it may proceed.
     *
     * <p>
     * A field supplied without the role is reported before a missing one, so
     * a caller is never told to add a field it would then be refused.
     * </p>
     *
     * {@snippet :
     *
     * Optional<Refusal> refusal = writes.refusal(values::get, WriteKind.CREATE, viewer::canPerform);
     * }
     *
     * @param  supplied reads a field's value from the write, {@code null} when
     *                  the write does not carry it.
     * @param  kind     whether the write creates the row, so required fields
     *                  must be present, or replaces part of a stored one.
     * @param  holdsAny the acting principal's role check.
     * @return          the refusal, or empty.
     */
    public Optional<Refusal> refusal(
        final Function<String, @Nullable Object> supplied, final WriteKind kind, final RoleCheck holdsAny) {

        final Stream<Refusal> notPermitted = writes.stream()
            .filter(write -> supplied.apply(write.field()) != null && !write.writableBy(holdsAny))
            .map(write -> new Refusal(write.field(), Reason.NOT_PERMITTED));
        final Stream<Refusal> missing = writes.stream()
            .filter(write -> kind == WriteKind.CREATE && write.requiredOnCreate())
            .filter(write -> supplied.apply(write.field()) == null)
            .map(write -> new Refusal(write.field(), Reason.MISSING));

        final Stream<Refusal> masked = maskedReads.stream()
            .filter(read -> read.echoedBy(supplied.apply(read.field()), holdsAny))
            .map(read -> new Refusal(read.field(), Reason.MASKED_VALUE));

        return Stream.of(notPermitted, masked, missing).flatMap(refusals -> refusals).findFirst();
    }

    /**
     * Refuses the write when {@link #refusal} finds a reason to.
     *
     * {@snippet :
     *
     * writes.enforce(field -> model.salary(), WriteKind.CREATE, RestrictedFieldWrites.heldBy(principal.roles()));
     * }
     *
     * @param  supplied                      reads a field's value from the write,
     *                                       {@code null} when the write does not
     *                                       carry it.
     * @param  kind                          whether the write creates the row or
     *                                       replaces part of a stored one.
     * @param  holdsAny                      the acting principal's role check.
     * @throws RestrictedFieldWriteException when the write supplies a field the
     *                                       principal may not write.
     * @throws InvalidInputException         when a create leaves out a field it
     *                                       must carry, or a write supplies the
     *                                       mask the principal reads a field as.
     */
    public void enforce(
        final Function<String, @Nullable Object> supplied, final WriteKind kind, final RoleCheck holdsAny) {

        final Optional<Refusal> refusal = refusal(supplied, kind, holdsAny);

        if (refusal.isEmpty()) {

            return;
        }

        if (refusal.get().reason() == Reason.NOT_PERMITTED) {

            throw new RestrictedFieldWriteException(refusal.get().field());
        }
        throw new InvalidInputException(refusal.get().message());
    }

    private Optional<RestrictedFieldWrite> find(final String field) {

        return writes.stream().filter(write -> write.field().equals(field)).findFirst();
    }

    /**
     * Why a write touching a restricted field is refused.
     *
     * @author Malcolm Rozé
     * @since  0.9.0
     */
    public enum Reason {

        /** The write supplies the field and the principal holds none of its roles. */
        NOT_PERMITTED,

        /** The write supplies, for a field the principal reads masked, the mask itself. */
        MASKED_VALUE,

        /** A create leaves out a field it must carry. */
        MISSING
    }

    /**
     * A refused write: the field it is refused on and why.
     *
     * {@snippet :
     *
     * Refusal refusal = new Refusal("salary", Reason.MISSING);
     *
     * String sentence = refusal.message(); // "Field 'salary' is required"
     * }
     *
     * @param  field  the field the write is refused on.
     * @param  reason why it is refused.
     * @author        Malcolm Rozé
     * @since         0.9.0
     */
    public record Refusal(String field, Reason reason) {

        /** The opening every refusal sentence shares, before the field's name. */
        private static final String FIELD_OPENING = "Field '";

        /**
         * Canonical constructor rejecting absent components.
         *
         * @param field  the field.
         * @param reason the reason.
         */
        public Refusal {

            Objects.requireNonNull(field, "field");
            Objects.requireNonNull(reason, "reason");
        }

        /**
         * Returns the sentence naming the field, as the surface reports it.
         *
         * @return the refusal message.
         */
        public String message() {

            if (reason == Reason.NOT_PERMITTED) {

                return FIELD_OPENING + field + "' cannot be written by the current principal";
            }

            if (reason == Reason.MASKED_VALUE) {

                return FIELD_OPENING + field + "' holds the masked value the current principal reads, not a real one";
            }
            return FIELD_OPENING + field + "' is required";
        }
    }
}
