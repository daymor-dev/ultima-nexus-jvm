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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Marks the field of an entity that holds the data subject's identifier as a plain value, with no relationship.
 *
 * <p>
 * An entity holding {@link PersonalData} reaches the data subject through a field typed as the subject entity, and
 * the privacy routes follow it. Some tables carry only the subject's identifier — a session or refresh-token table
 * keyed by an account's {@code UUID}, a row written by another service — and have no relationship to declare. Mark
 * that column with {@code @SubjectId} and the entity joins the subject's graph exactly as a related one does: the
 * export reads the rows whose column equals the subject's identifier, and the erasure clears them.
 * </p>
 *
 * <p>
 * The column's type must be the subject's identifier type; a column of another type fails the build rather than
 * comparing the wrong values at erasure. The entity must also declare at least one {@link PersonalData} field, as any
 * participant must, and may carry at most one {@code @SubjectId}.
 * </p>
 *
 * {@snippet :
 * // A token table keyed by the account's identifier alone.
 * @GenerateStack
 * @PersistJpa
 * public record RefreshToken(@Nullable UUID id, @SubjectId UUID accountId, @PersonalData String deviceName)
 *     implements Identifiable<UUID> {}
 * }
 *
 * @author Malcolm Rozé
 * @see    PersonalData
 * @since  0.9.0
 */
@Target({
    ElementType.FIELD, ElementType.RECORD_COMPONENT
})
@Retention(RetentionPolicy.CLASS)
public @interface SubjectId {

    // Marker: the annotated field is the subject's identifier; it takes no attributes.
}
