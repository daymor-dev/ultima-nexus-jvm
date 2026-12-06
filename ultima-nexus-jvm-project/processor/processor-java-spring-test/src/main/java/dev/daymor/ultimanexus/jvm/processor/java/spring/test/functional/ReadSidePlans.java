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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.RoundDeclarations;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.UniqueSeedFields;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Bundle of resolved read-side seed recipes threaded from the
 * test-emission orchestrator into {@link EntityFunctionalTestEmitter}.
 *
 * <p>
 * Read-side FT mixins that need entity-specific seed data the
 * structural surface flags cannot carry (aggregate group values,
 * searchable text fields, projection component names, ...) are resolved
 * once where the source declaration and environment are available, and
 * passed through as one parameter. Each component is
 * {@code null} when its capability does not apply to the entity.
 * </p>
 *
 * @param  aggregate     the aggregate seed recipe, or {@code null}
 * @param  search        the full-text-search seed recipe, or {@code null}
 * @param  projections   the named-projection seed recipe, or {@code null}
 * @param  relations     the seed recipes reaching another entity
 * @param  cors          the CORS preflight seed recipe, or {@code null}
 * @param  patchStrategy the PATCH-strategy enum / embeddable seed recipe
 * @param  splitDto      the SPLIT-DTO read-only-field seed recipe, or {@code null}
 * @author               Malcolm Rozé
 * @since                0.9.0
 */
public record ReadSidePlans(
    @Nullable AggregatePlan aggregate, @Nullable FullTextSearchPlan search, @Nullable ProjectionsPlan projections,
    RelationPlans relations, @Nullable CorsPlan cors, PatchStrategyPlan patchStrategy,
    @Nullable SplitDtoPlan splitDto) {

    /**
     * Resolves every read-side seed recipe for the entity, leaving each
     * component {@code null} when its capability does not apply.
     *
     * @param  element     the entity source element
     * @param  metadata    the resolved entity metadata
     * @param  queryConfig the resolved query block
     * @param  environment the neutral processing environment
     * @param  round       the round's declarations, the other entities a suite samples are resolved from
     * @return             the resolved read-side plan bundle
     */
    public static ReadSidePlans resolve(
        final SourceType element, final EntityMetadata metadata, final QueryConfig queryConfig,
        final SourceEnvironment environment, final RoundDeclarations round) {

        return new ReadSidePlans(
            AggregatePlanResolver.resolve(queryConfig, environment, UniqueSeedFields.fieldNames(metadata)),
            FullTextSearchPlanResolver.resolve(element),
            ProjectionsPlanResolver.resolve(element, metadata, queryConfig, environment),
            new RelationPlans(HateoasRelationshipLinkPlanResolver.resolve(metadata, environment),
                ChildrenCreationAccessMethods.resolve(metadata, round), distinctLeaves(metadata, round)),
            CorsPlanResolver.resolve(element, metadata, environment),
            PatchStrategyPlanResolver.resolve(metadata, environment), SplitDtoPlanResolver.resolve(metadata, element));
    }

    // A related entity's unique field takes a different value on every row its builder seeds, so a scenario needing
    // two related rows that share a value on that field cannot be seeded.
    private static Set<String> distinctLeaves(final EntityMetadata metadata, final RoundDeclarations round) {

        final Set<String> leaves = new LinkedHashSet<>();

        for (final PropertyDescriptor property: metadata.properties()) {

            final RelationshipDescriptor relationship = property.relationship();

            if (relationship == null) {

                continue;
            }
            round.metadataOf(relationship.targetSourceType())
                .ifPresent(target -> UniqueSeedFields.fieldNames(target)
                    .forEach(field -> leaves.add(property.fieldName() + '.' + field)));
        }
        return Collections.unmodifiableSet(leaves);
    }
}
