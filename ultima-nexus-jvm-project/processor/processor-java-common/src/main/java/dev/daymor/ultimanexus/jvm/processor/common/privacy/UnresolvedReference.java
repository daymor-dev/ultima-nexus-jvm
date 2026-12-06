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

package dev.daymor.ultimanexus.jvm.processor.common.privacy;

import java.util.Objects;

import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * An entity holding personal data the scanner could not connect to the
 * data subject.
 *
 * <p>
 * This exists so the failure is loud. An entity marked with personal-data
 * fields but unreachable from the subject would be silently excluded from
 * every export and every erasure — the application would appear to answer
 * privacy requests correctly while leaving that entity's data untouched.
 * Rather than drop it, the scanner records it here and the generators fail
 * the build with the entity named.
 * </p>
 *
 * @param  owner  the entity holding personal data, never {@code null}.
 * @param  reason why it could not be connected to the subject, never
 *                {@code null} or blank.
 * @author        Malcolm Rozé
 * @see           SubjectGraph
 * @since         0.9.0
 */
public record UnresolvedReference(SourceType owner, String reason) {

    /**
     * Creates an unresolved reference, rejecting a {@code null} element or
     * blank reason.
     *
     * @param owner  the unreachable entity.
     * @param reason why it could not be connected.
     */
    public UnresolvedReference {

        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(reason, "reason");

        if (reason.isBlank()) {

            throw new IllegalArgumentException("reason must not be blank");
        }
    }

    /**
     * Returns the simple name of the unreachable entity.
     *
     * @return the owner's simple name.
     */
    public String ownerName() {

        return owner.simpleName();
    }
}
