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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.querying.QueryConfig;
import dev.daymor.ultimanexus.jvm.processor.source.SourceElement;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;

/**
 * Validates that any singular ({@code @ManyToOne},
 * {@code @OneToOne}) relationship requesting the {@code FIND}
 * read feature is hosted by an entity that opts in to filtering
 * via {@code @Queryable(filterable = true)}, and warns when a
 * singular relationship requests {@code COUNT} or {@code EXISTS}
 * (which produce no additional code beyond {@code FIND} on the
 * singular side).
 *
 * <p>
 * The relationship-finder REST endpoints are emitted by composing
 * a {@code FilterCriterion} on the auto-registered
 * {@code <relationship>.id} path and delegating to the entity's
 * filtered {@code findAll} chain. That chain only exists when
 * filtering is enabled, so {@code FIND} on a singular relationship
 * is unsatisfiable without {@code filterable = true}.
 * </p>
 *
 * <p>
 * On singular relationships, {@code COUNT} and {@code EXISTS}
 * generate no distinct code: a "count of departments belonging to
 * company X" is exactly {@code GET /departments/count?company.id=X}
 * served by the entity-level filter-aware count surface, and an
 * "exists at least one department for company X" is exactly the
 * same query with a result of {@code > 0}. Users who set them on
 * singular relationships get a warning instructing them to remove
 * the redundant flag and rely on the entity-level filter surface.
 * </p>
 *
 * {@snippet :
 *
 * if (!RelationshipFilterPrecondition.check(metadata, filterConfig, typeElement, messager)) {
 *
 *     return;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class RelationshipFilterPrecondition {

    /** Common message-prefix shared by both diagnostic kinds. */
    private static final String MESSAGE_PREFIX = "Relationship '";

    private RelationshipFilterPrecondition() {

        // Not instantiable
    }

    /**
     * Verifies that every singular relationship with the
     * {@code FIND} read feature has a backing filtered
     * {@code findAll} chain to compose against, and warns about
     * redundant {@code COUNT} or {@code EXISTS} flags on the
     * singular side.
     *
     * @param  metadata     the entity metadata being processed
     * @param  filterConfig the resolved filter configuration for
     *                      the entity
     * @param  origin       the annotated type element used as the
     *                      diagnostic location
     * @param  environment  the environment diagnostics are reported through.
     *                      precondition failures and warnings
     * @return              {@code true} when no precondition is
     *                      violated; {@code false} when at least
     *                      one error has been reported and
     *                      generation should be skipped
     */
    // PMD reads the compiler-diagnostic error(..)/note(..) call below as an unguarded logger call.
    @SuppressWarnings("PMD.GuardLogStatement")
    public static boolean check(
        final EntityMetadata metadata, final QueryConfig filterConfig, final SourceElement origin,
        final SourceEnvironment environment) {

        boolean ok = true;

        for (final PropertyDescriptor property: metadata.properties()) {

            if (!isSingularRelationship(property)) {

                continue;
            }
            final RelationshipDescriptor rel = property.relationship();

            if (rel.find() && !filterConfig.filterEnabled()) {

                environment.error(missingFilterMessage(property), origin);
                ok = false;
            }

            if (rel.count() || rel.exists()) {

                environment.error(redundantSingularFlagMessage(property, rel), origin);
            }
        }
        return ok;
    }

    private static boolean isSingularRelationship(final PropertyDescriptor property) {

        if (!property.isRelationship()) {

            return false;
        }
        final RelationshipDescriptor.Type type = property.relationship().type();
        return type == RelationshipDescriptor.Type.MANY_TO_ONE || type == RelationshipDescriptor.Type.ONE_TO_ONE;
    }

    private static String missingFilterMessage(final PropertyDescriptor property) {

        return MESSAGE_PREFIX
            + property.fieldName()
            + "' requests FIND, which requires the hosting entity to opt in to filtering via"
            + " @Queryable(filterable = true). Add @Queryable(filterable = true) to the entity, or remove FIND"
            + " from @Relationship(generate = ...).";
    }

    private static
        String redundantSingularFlagMessage(final PropertyDescriptor property, final RelationshipDescriptor rel) {

        final StringBuilder flags = new StringBuilder();

        if (rel.count()) {

            flags.append("COUNT");
        }

        if (rel.exists()) {

            if (!flags.isEmpty()) {

                flags.append(" / ");
            }
            flags.append("EXISTS");
        }
        return MESSAGE_PREFIX
            + property.fieldName()
            + "' is singular and declares "
            + flags
            + ", which produce no additional code on the singular side."
            + " The entity-level filter-aware count surface (@Queryable(count = true) plus the auto-registered"
            + " <relationship>.id path) already covers these cases — for example, GET /count?"
            + property.fieldName()
            + ".id=<X> answers 'how many host entities link to <X>'. Remove "
            + flags
            + " from @Relationship(generate = ...) on this field.";
    }
}
