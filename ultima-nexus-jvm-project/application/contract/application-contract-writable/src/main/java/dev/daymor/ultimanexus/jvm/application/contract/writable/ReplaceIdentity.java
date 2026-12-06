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

package dev.daymor.ultimanexus.jvm.application.contract.writable;

import java.util.Objects;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.application.exception.InvalidInputException;

/**
 * The one rule every front end applies to the identity of a full replacement.
 *
 * <p>
 * The target of a replacement is the identifier the caller addresses (the path of a {@code PUT}, the id argument of a
 * command, the envelope of a message), as RFC 9110 section 9.3.4 defines the target resource of a {@code PUT}.
 * That identifier is authoritative. The replacement representation may omit its own id, and the store then writes the
 * row the
 * addressed identifier names; a representation that carries an id must carry the addressed one, because a different id
 * says the caller means another resource, and the request is refused with an {@link InvalidInputException} (HTTP 400).
 * </p>
 *
 * {@snippet :
 *
 * ReplaceIdentity.require(pathId, body.getId(), "Company");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ReplaceIdentity {

    private ReplaceIdentity() {

        // Not instantiable
    }

    /**
     * Refuses a replacement whose representation names another resource than the one addressed.
     *
     * {@snippet :
     *
     * ReplaceIdentity.require(id, model.getId(), model.getClass().getSimpleName());
     * }
     *
     * @param  addressedId           the identifier the caller addressed, authoritative.
     * @param  representationId      the identifier the replacement representation carries, or {@code null} when it
     *                               omits it.
     * @param  entity                the simple name of the entity, for the message.
     * @throws InvalidInputException when the representation carries an identifier other than the addressed one.
     */
    public static void require(final Object addressedId, final @Nullable Object representationId, final String entity) {

        if (refuses(addressedId, representationId)) {

            throw new InvalidInputException("Can't update when different ID are provided : " + entity);
        }
    }

    /**
     * Returns whether a replacement representation names another resource than the one addressed.
     *
     * {@snippet :
     *
     * if (ReplaceIdentity.refuses(id, model.getId()) && !rowIsVisible(id)) {
     *
     *     return Optional.empty();
     * }
     * }
     *
     * @param  addressedId      the identifier the caller addressed, authoritative.
     * @param  representationId the identifier the representation carries, or {@code null} when it omits it.
     * @return                  {@code true} when the representation carries an identifier other than the addressed one.
     */
    public static boolean refuses(final Object addressedId, final @Nullable Object representationId) {

        return representationId != null && !Objects.equals(addressedId, representationId);
    }
}
