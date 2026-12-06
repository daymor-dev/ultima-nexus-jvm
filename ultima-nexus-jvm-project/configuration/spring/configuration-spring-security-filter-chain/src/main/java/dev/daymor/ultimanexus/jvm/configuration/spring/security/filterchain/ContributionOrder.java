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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import dev.daymor.ultimanexus.jvm.application.contract.security.EntitySecurityContribution;

/**
 * Orders entity security contributions so a nested path is matched before the path
 * it is nested under.
 *
 * <p>
 * Spring Security applies the first rule whose path matches, and every entity's rule
 * covers its whole subtree. A contribution for a surface below an entity's path — the
 * link {@code /tracks/*}{@code /tags}, guarded by the linked type's roles — would never
 * be reached if the entity's own {@code /tracks/**} were registered first, and the
 * contributions arrive in bean order, which says nothing about paths. Deeper paths are
 * therefore registered first; contributions at the same depth keep their order.
 * </p>
 *
 * {@snippet :
 *
 * for (EntitySecurityContribution contribution: ContributionOrder.mostSpecificFirst(contributions)) {
 *
 *     applySingleEntityRules(registry, contribution, apiPrefix);
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    EntitySecurityRulesApplier
 * @since  0.9.0
 */
final class ContributionOrder {

    private ContributionOrder() {

        // Not instantiable
    }

    /**
     * Returns the contributions with the deepest paths first.
     *
     * @param  contributions the contributions in bean order.
     * @return               a new list, deepest path first, stable within a depth.
     */
    static List<EntitySecurityContribution> mostSpecificFirst(final List<EntitySecurityContribution> contributions) {

        final List<EntitySecurityContribution> ordered = new ArrayList<>(contributions);
        ordered.sort(Comparator.comparingLong(ContributionOrder::depth).reversed());
        return ordered;
    }

    private static long depth(final EntitySecurityContribution contribution) {

        return contribution.basePath().chars().filter(character -> character == '/').count();
    }
}
