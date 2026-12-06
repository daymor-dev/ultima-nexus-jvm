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
import java.util.Collections;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.annotation.MaskApplier;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;

/**
 * One field a principal without its roles reads masked, as a write surface must
 * guard it against being written back.
 *
 * <p>
 * The read-side half of a {@code @RestrictedField(onWrite = false)}: a caller
 * lacking the roles reads the field through its {@link MaskStrategy}, so a
 * read-model saved again by that caller carries the mask in place of the stored
 * value. Every mask this framework ships is a fixed point of itself (masking
 * {@code ***7890} again yields {@code ***7890}), which is how a value that is
 * the mask is told from a real one: the write is refused instead of
 * overwriting real data with its own shadow. A caller holding a role, or a
 * value that is not a mask, is unaffected.
 * </p>
 *
 * {@snippet :
 *
 * MaskedReadWrite taxId = new MaskedReadWrite("taxId", Set.of("ADMIN"), MaskStrategy.LAST_FOUR);
 *
 * boolean refused = taxId.echoedBy("***6789", RestrictedFieldWrites.heldBy(Set.of())); // true
 * }
 *
 * @param  field the field's name on the written model.
 * @param  roles the roles whose holder reads the field unmasked; never empty.
 * @param  mask  the strategy that masks the field for everyone else.
 * @author       Malcolm Rozé
 * @see          RestrictedFieldWrites
 * @since        0.9.0
 */
public record MaskedReadWrite(String field, Set<String> roles, MaskStrategy mask) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * Canonical constructor rejecting an unnamed field, an empty role set or a
     * strategy that never yields a mask, and copying the roles into a stable
     * order.
     *
     * @param field the field's name.
     * @param roles the roles reading the field unmasked.
     * @param mask  the masking strategy.
     */
    public MaskedReadWrite {

        Objects.requireNonNull(field, "field");
        Objects.requireNonNull(roles, "roles");
        Objects.requireNonNull(mask, "mask");

        if (field.isBlank() || roles.isEmpty()) {

            throw new IllegalArgumentException("A masked read names its field and at least one role");
        }

        if (mask == MaskStrategy.EXCLUDE) {

            throw new IllegalArgumentException("A field excluded on read has no mask to echo");
        }
        roles = Collections.unmodifiableSet(new TreeSet<>(roles));
    }

    /**
     * Returns whether a principal the given test accepts reads the field in
     * full rather than masked.
     *
     * {@snippet :
     *
     * boolean inFull = taxId.readableBy(RestrictedFieldWrites.heldBy(Set.of("ADMIN"))); // true
     * }
     *
     * @param  holdsAny tells whether the acting principal holds any of the roles
     *                  it is given.
     * @return          {@code true} when the principal reads the unmasked value.
     */
    public boolean readableBy(final RoleCheck holdsAny) {

        return holdsAny.holdsAnyOf(roles);
    }

    /**
     * Returns whether the value is the mask a principal the given test accepts
     * would read, so writing it back would store the mask.
     *
     * @param  value    the value the write supplies, {@code null} when absent.
     * @param  holdsAny tells whether the acting principal holds any of the roles
     *                  it is given.
     * @return          {@code true} when the principal reads the field masked and
     *                  the value is a mask.
     */
    public boolean echoedBy(final @Nullable Object value, final RoleCheck holdsAny) {

        if (!(value instanceof CharSequence) || holdsAny.holdsAnyOf(roles)) {

            return false;
        }
        final String text = value.toString();
        return text.equals(MaskApplier.apply(text, mask));
    }
}
