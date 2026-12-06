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

package dev.daymor.ultimanexus.jvm.processor.common.querying;

/**
 * Builds the diagnostic a user sees when two inverse relationships claim the
 * same filter path.
 *
 * <p>
 * Every generator that scans an inverse graph reports the same situation, so the
 * wording lives here rather than being restated at each call site where the two
 * copies could drift apart.
 * </p>
 *
 * {@snippet :
 *
 * environment.error(InverseConflictMessage.of(conflict), conflict.ownerSource());
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class InverseConflictMessage {

    private InverseConflictMessage() {

        // Not instantiable
    }

    /**
     * Renders the conflict as a user-facing diagnostic naming both remedies.
     *
     * @param  conflict the path collision discovered during the scan
     * @return          the diagnostic message
     */
    public static String of(final SourceInverseRelationshipResolver.Conflict conflict) {

        return "Auto-derived inverse path '"
            + conflict.conflictingPath()
            + "' on '"
            + conflict.target().className().simpleName()
            + "' collides with a declared field or another inverse. Add"
            + " @Relationship(bidirectional = true, mappedBy = \"<unique>\")"
            + " on the owning side, or set @Filter(inverseRegister = false)"
            + " to opt out.";
    }
}
