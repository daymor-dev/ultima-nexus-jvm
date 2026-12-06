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

import com.squareup.javapoet.TypeName;
import org.jspecify.annotations.Nullable;

/**
 * Carries the ID type in both its primitive-friendly and
 * reference-only (boxed) forms.
 *
 * <p>
 * {@code userSuppliedId} is {@code true} when the identifier is supplied
 * by the caller on create rather than generated server-side — the case for
 * composite keys, whose components are business data carried in the request
 * body. The generated service then skips the "create requires a null id"
 * guard for such entities.
 * </p>
 *
 * <p>
 * {@code boxedType} is the identifier type the hexagonal stack uses —
 * the domain model, DTOs, output port, service, input adapter and
 * controller path variable. {@code persistenceType} is the type the JPA
 * entity's {@code @EmbeddedId} and the Spring Data repository use. The two
 * are equal for an ordinary or composite-key entity. For a strongly-typed
 * identifier under a {@code SPLIT} / {@code SINGLE} DTO topology
 * {@code boxedType} is the caller's flat raw type (e.g. {@code UUID})
 * while {@code persistenceType} is the {@code @EmbeddedId} wrapper, and
 * the generated {@code {Entity}EntityMapper} bridges the two via
 * {@code idBridge}; under the {@code NONE} topology the entity is the wire
 * shape so both are the wrapper and no bridge is emitted.
 * </p>
 *
 * {@snippet :
 *
 * IdTypeInfo info = new IdTypeInfo(TypeName.get(long.class), TypeName.get(Long.class));
 * }
 *
 * @param  type            the ID type (may be primitive)
 * @param  boxedType       the boxed id type the hexagonal stack uses —
 *                         always a reference type
 * @param  userSuppliedId  whether the id is supplied by the caller on
 *                         create (composite / strongly-typed keys) rather
 *                         than generated
 * @param  persistenceType the id type the JPA entity {@code @EmbeddedId}
 *                         and repository use (equals {@code boxedType}
 *                         unless the id is strongly typed)
 * @param  idBridge        the strongly-typed id bridge descriptor, or
 *                         {@code null} when {@code boxedType} equals
 *                         {@code persistenceType} (no bridge needed)
 * @author                 Malcolm Rozé
 * @since                  0.9.0
 */
public record IdTypeInfo(
    TypeName type, TypeName boxedType, boolean userSuppliedId, TypeName persistenceType,
    @Nullable IdBridgeInfo idBridge) {

    /**
     * Creates id-type info for a server-generated identifier (the common
     * case): {@code userSuppliedId} is {@code false} and the persistence
     * type equals {@code boxedType}.
     *
     * @param type      the ID type (may be primitive).
     * @param boxedType the ID type in its boxed form.
     */
    public IdTypeInfo(final TypeName type, final TypeName boxedType) {

        this(type, boxedType, false, boxedType, null);
    }

    /**
     * Creates id-type info whose persistence type equals {@code boxedType}
     * (an ordinary or composite-key identifier — the entity uses the same
     * id type as the rest of the stack).
     *
     * @param type           the ID type (may be primitive).
     * @param boxedType      the ID type in its boxed form.
     * @param userSuppliedId whether the id is caller-supplied on create.
     */
    public IdTypeInfo(final TypeName type, final TypeName boxedType, final boolean userSuppliedId) {

        this(type, boxedType, userSuppliedId, boxedType, null);
    }

    /**
     * Creates id-type info with a distinct persistence type but no id
     * bridge.
     *
     * @param type            the ID type (may be primitive).
     * @param boxedType       the stack-facing boxed id type.
     * @param userSuppliedId  whether the id is caller-supplied on create.
     * @param persistenceType the entity / repository id type.
     */
    public IdTypeInfo(
        final TypeName type, final TypeName boxedType, final boolean userSuppliedId, final TypeName persistenceType) {

        this(type, boxedType, userSuppliedId, persistenceType, null);
    }
}
