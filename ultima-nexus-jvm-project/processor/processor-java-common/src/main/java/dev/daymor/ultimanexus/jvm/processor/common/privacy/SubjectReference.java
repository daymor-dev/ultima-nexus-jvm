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
 * One entity's path to the data subject.
 *
 * <p>
 * Names the entity holding personal data, the field on it that leads
 * towards the subject, and how many hops away the subject is. A privacy
 * request resolves the subject's rows by walking these references, so a
 * reference missing from the graph is data an erasure would leave behind.
 * </p>
 *
 * @param  owner     the entity holding the reference, never {@code null}.
 * @param  fieldName the field on {@code owner} that points towards the
 *                   subject, never {@code null} or blank.
 * @param  target    the entity the field points at, never {@code null}.
 * @param  depth     how many hops separate {@code owner} from the subject —
 *                   1 when it references the subject directly.
 * @param  byKey     whether {@code fieldName} holds the subject's identifier as a plain value
 *                   (a {@code @SubjectId} field) rather than a reference typed as the subject.
 * @author           Malcolm Rozé
 * @see              SubjectGraph
 * @since            0.9.0
 */
public record SubjectReference(SourceType owner, String fieldName, SourceType target, int depth, boolean byKey) {

    /** The depth of an entity referencing the subject directly. */
    private static final int DIRECT_DEPTH = 1;

    /**
     * Creates a reference, rejecting a {@code null} element or blank field
     * name and a non-positive depth.
     *
     * @param owner     the referencing entity.
     * @param fieldName the referencing field.
     * @param target    the referenced entity.
     * @param depth     the hop count to the subject.
     * @param byKey     whether the field is a plain {@code @SubjectId} value.
     */
    public SubjectReference {

        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(fieldName, "fieldName");
        Objects.requireNonNull(target, "target");

        if (fieldName.isBlank()) {

            throw new IllegalArgumentException("fieldName must not be blank");
        }

        if (depth < DIRECT_DEPTH) {

            throw new IllegalArgumentException("depth must be at least " + DIRECT_DEPTH);
        }
    }

    /**
     * Creates a reference through a field typed as the subject, the form every relationship takes.
     *
     * @param owner     the referencing entity.
     * @param fieldName the referencing field.
     * @param target    the referenced entity.
     * @param depth     the hop count to the subject.
     */
    public SubjectReference(final SourceType owner, final String fieldName, final SourceType target, final int depth) {

        this(owner, fieldName, target, depth, false);
    }

    /**
     * Returns the simple name of the referencing entity.
     *
     * @return the owner's simple name.
     */
    public String ownerName() {

        return owner.simpleName();
    }
}
