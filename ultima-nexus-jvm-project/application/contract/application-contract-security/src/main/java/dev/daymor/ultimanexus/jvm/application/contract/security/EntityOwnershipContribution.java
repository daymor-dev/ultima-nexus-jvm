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

/**
 * Declares that an entity's rows belong to a subject, so the generated stack
 * narrows every read and write to the ones the caller owns.
 *
 * <p>
 * The peer of {@link EntitySecurityContribution}: that one carries which role
 * may reach the endpoint, this one carries whose rows the caller may see. An
 * entity with per-person data needs both — the role matrix alone lets every
 * subject holding the role reach every other subject's rows.
 * </p>
 *
 * {@snippet :
 *
 * @Component
 * public class PlaylistEntityOwnershipContribution implements EntityOwnershipContribution {
 *
 *     @Override
 *     public String entityName() {
 *
 *         return "Playlist";
 *     }
 *
 *     @Override
 *     public OwnershipPolicy policy() {
 *
 *         return OwnershipPolicy.direct("account", "account.id", List.of(), false, "");
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    OwnershipPolicy
 * @see    EntitySecurityContribution
 * @since  0.9.0
 */
public interface EntityOwnershipContribution {

    /**
     * The simple name of the entity this contribution covers.
     *
     * @return the entity's simple name.
     */
    String entityName();

    /**
     * What the entity declared about ownership.
     *
     * @return the resolved policy.
     */
    OwnershipPolicy policy();
}
