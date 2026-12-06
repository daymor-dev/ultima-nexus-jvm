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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * The fields every seeded row varies so that no two rows of one seed break a
 * unique constraint.
 *
 * <p>
 * A suite that stores several rows from one test-data builder writes the same
 * sample into every row. On an entity with a unique field only the first insert
 * succeeds; every later one is refused, and the failure surfaces in whichever
 * assertion read the short collection, reported as a paging or filtering fault
 * when the cause is the fixture. Every unique rule the entity declares is
 * therefore satisfied here, once, for every store and every seeding suite: a
 * {@code @Unique} field alone or grouped, a {@code @Schema} unique constraint, a
 * unique index and the business key. A tenant-scoped entity's constraints lead
 * with the tenant column, which is not a property: the tenant is the same for
 * every row of a seed, so the property columns alone must differ.
 * </p>
 *
 * <p>
 * One column per rule is enough to make the rows distinct, so a compound rule
 * varies a single member: a text member when it has one (the last, by the
 * convention that leading columns are the scope), otherwise a number, a
 * {@code java.time} value or a {@code UUID}. An identifier member makes the rule
 * hold already. A rule whose members are all enums, booleans, references, the
 * owner or the state of a machine, or whose declared bounds leave no room for
 * {@value #CAPACITY} distinct values, cannot be made distinct at all; such a
 * rule is reported by {@link #unvariable(EntityMetadata)} so the generator can
 * refuse to write suites that would fail on their own fixtures.
 * </p>
 *
 * {@snippet :
 *
 * for (SeedVariation variation: UniqueSeedFields.of(metadata)) {
 *
 *     factory.add(".$N($L)", variation.fieldName(), variation.value(CodeBlock.of("index")));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    SeedVariation
 * @since  0.9.0
 */
public final class UniqueSeedFields {

    /**
     * How many distinct rows a variation guarantees: row indexes {@code 0} to
     * {@code CAPACITY - 1}. Every generated suite seeds far fewer rows of one
     * entity than this.
     */
    public static final int CAPACITY = 100;

    /** The identifier column, distinct on every row by construction. */
    private static final String ID_FIELD = "id";

    private UniqueSeedFields() {

        // Not instantiable
    }

    /**
     * The variations every seeded row applies.
     *
     * @param  metadata the entity metadata.
     * @return          one variation per varied field, in declaration order;
     *                  empty when the entity declares no unique rule.
     */
    public static List<SeedVariation> of(final EntityMetadata metadata) {

        return resolve(metadata).varied();
    }

    /**
     * The names of the fields every seeded row varies.
     *
     * @param  metadata the entity metadata.
     * @return          the field names, in declaration order.
     */
    public static Set<String> fieldNames(final EntityMetadata metadata) {

        final Set<String> names = new LinkedHashSet<>();
        of(metadata).forEach(variation -> names.add(variation.fieldName()));
        return Collections.unmodifiableSet(names);
    }

    /**
     * The unique rules no seed can make distinct.
     *
     * @param  metadata the entity metadata.
     * @return          the member fields of each such rule; empty when every
     *                  rule can be satisfied.
     */
    public static List<List<String>> unvariable(final EntityMetadata metadata) {

        return resolve(metadata).unvariable();
    }

    private static Resolution resolve(final EntityMetadata metadata) {

        final Map<String, PropertyDescriptor> properties = new LinkedHashMap<>();
        metadata.properties().forEach(property -> properties.put(property.fieldName(), property));
        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);
        final Map<String, SeedVariation> chosen = new LinkedHashMap<>();
        final List<List<String>> unvariable = new ArrayList<>();

        for (final List<String> rule: uniqueRules(metadata)) {

            if (rule.contains(ID_FIELD) || rule.stream().anyMatch(chosen::containsKey)) {

                continue;
            }
            final SeedVariation variation = pick(rule, properties, ownership, metadata);

            if (variation == null) {

                unvariable.add(rule);
            } else {

                chosen.put(variation.fieldName(), variation);
            }
        }
        final List<SeedVariation> varied = new ArrayList<>(chosen.size());
        properties.keySet().stream().filter(chosen::containsKey).forEach(name -> varied.add(chosen.get(name)));
        return new Resolution(List.copyOf(varied), List.copyOf(unvariable));
    }

    private static List<List<String>> uniqueRules(final EntityMetadata metadata) {

        final PersistenceConfig config = metadata.persistenceConfig();
        final List<List<String>> rules = new ArrayList<>();

        for (final PersistenceConfig.UniqueConstraintDefinition constraint: config.uniqueConstraints()) {

            addRule(rules, constraint.columns());
        }

        for (final PersistenceConfig.IndexDefinition index: config.indexes()) {

            if (index.unique()) {

                addRule(rules, index.columns());
            }
        }
        final List<String> businessKey = new ArrayList<>();
        metadata.businessKey().components().forEach(component -> businessKey.add(component.fieldName()));
        addRule(rules, businessKey);
        return rules;
    }

    private static void addRule(final List<List<String>> rules, final List<String> columns) {

        if (!columns.isEmpty() && !rules.contains(columns)) {

            rules.add(List.copyOf(columns));
        }
    }

    // The last text member wins, then the last member of any other variable type: the leading columns of a compound
    // rule are its scope (the owner, the parent), the trailing one the value that tells rows apart.
    private static @Nullable SeedVariation pick(
        final List<String> rule, final Map<String, PropertyDescriptor> properties, final OwnershipTestPlan ownership,
        final EntityMetadata metadata) {

        @Nullable
        SeedVariation fallback = null;
        final List<String> reversed = new ArrayList<>(rule);
        Collections.reverse(reversed);

        for (final String member: reversed) {

            final PropertyDescriptor property = properties.get(member);

            if (property == null || !variable(property, ownership, metadata)) {

                continue;
            }
            final SeedVariation variation = SeedVariations.of(property);

            if (variation instanceof SeedVariation.Text) {

                return variation;
            }

            if (fallback == null) {

                fallback = variation;
            }
        }
        return fallback;
    }

    private static boolean variable(
        final PropertyDescriptor property, final OwnershipTestPlan ownership, final EntityMetadata metadata) {

        return !property.isEnum()
            && !property.isEmbeddable()
            && !property.isAutoEmbeddable()
            && !property.isRelationship()
            && !ownership.ownsField(property.fieldName())
            && !metadata.stateMachine().isStateField(property.fieldName());
    }

    /**
     * The outcome for one entity.
     *
     * @param varied     the variations every row applies.
     * @param unvariable the rules no variation can satisfy.
     */
    private record Resolution(List<SeedVariation> varied, List<List<String>> unvariable) {}
}
