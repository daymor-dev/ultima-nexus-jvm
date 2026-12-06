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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.MethodSpec;

import dev.daymor.ultimanexus.jvm.processor.common.RelationshipDescriptor;

/**
 * Emits the {@code seedTraversalDataset()} of the relationship-traversal suite for an entity kept in Spring Data
 * JDBC, jOOQ or R2DBC.
 *
 * <p>
 * The dataset is the one the JPA seed builds as an object graph — two owners reaching the matching leaf, one reaching
 * the distinct leaf, and for a collection one owner with two matching elements — written row by row through the
 * entity's own store: the target rows first, then each owner holding its reference, join-table rows or children.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec seed = RelationalTraversalSeed.method(plan, store);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RelationalTraversalSeed {

    /** The seed method's name. */
    private static final String SEED_METHOD = "seedTraversalDataset";

    /** The first matching collection element. */
    private static final String ELEMENT_MATCH_A = "elementMatchA";

    /** The second matching collection element. */
    private static final String ELEMENT_MATCH_B = "elementMatchB";

    /** The collection owner that links two matching elements. */
    private static final String ELEMENT_MATCH_C = "elementMatchC";

    /** The collection element carrying the distinct value. */
    private static final String ELEMENT_OTHER = "elementOther";

    /** The inverse owner holding two matching children. */
    private static final String OWNER_MATCH_A = "ownerMatchA";

    /** The inverse owner holding one matching child. */
    private static final String OWNER_MATCH_B = "ownerMatchB";

    /** The inverse owner holding the distinct child. */
    private static final String OWNER_OTHER = "ownerOther";

    private RelationalTraversalSeed() {

        // Not instantiable
    }

    /**
     * Returns the seed method for the entity's store.
     *
     * @param  plan  the resolved traversal.
     * @param  store the store the rows are written into.
     * @return       the {@code seedTraversalDataset()} override.
     */
    static MethodSpec method(
        final RelationshipTraversalAccessMethods.TraversalPlan plan, final FtStoreSeeding.Store store) {

        final MethodSpec.Builder method = MethodSpec.methodBuilder(SEED_METHOD)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class);
        final SeedSequence rows = new SeedSequence();

        if (plan.inverse() || plan.relationship().type() == RelationshipDescriptor.Type.ONE_TO_MANY) {

            inverseOwners(method, plan, store, rows);
        } else if (plan.collection()) {

            collectionOwners(method, plan, store, rows);
        } else {

            singularOwners(method, plan, store, rows);
        }
        return method.build();
    }

    private static CodeBlock targetRow(
        final RelationshipTraversalAccessMethods.TraversalPlan plan, final SeedSequence rows, final String value) {

        return CodeBlock.of("$L.toBuilder().$N($S).build()", rows.next(plan.targetBuilder(), plan.targetSimpleName()),
            plan.leafField(), value);
    }

    private static
        CodeBlock ownerRow(final RelationshipTraversalAccessMethods.TraversalPlan plan, final SeedSequence rows) {

        return rows.next(plan.ownerBuilder(), plan.ownerSimpleName());
    }

    private static void singularOwners(
        final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan,
        final FtStoreSeeding.Store store, final SeedSequence rows) {

        final String[] locals = {
            "targetMatchA", "targetMatchB", "targetOther"
        };
        final String[] values = {
            RelationshipTraversalAccessMethods.MATCH_VALUE, RelationshipTraversalAccessMethods.MATCH_VALUE,
            RelationshipTraversalAccessMethods.OTHER_VALUE
        };

        for (int index = 0; index < locals.length; index++) {

            FtStoreSeeding.storeAs(method, store, locals[index],
                FtStoreSeeding.Row.target(plan.relationship(), targetRow(plan, rows, values[index])));
            FtStoreSeeding.storeAll(method, store, List.of(FtRelationSeeding.referencing(store, plan.metadata(),
                plan.property(), ownerRow(plan, rows), locals[index])));
        }
    }

    private static void collectionOwners(
        final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan,
        final FtStoreSeeding.Store store, final SeedSequence rows) {

        final FtRelationSeeding.Links links = FtRelationSeeding.Links.joinTable(plan.metadata(), plan.relationship());
        final String[] targets = {
            ELEMENT_MATCH_A, ELEMENT_MATCH_B, ELEMENT_MATCH_C, ELEMENT_OTHER
        };
        final String[] values = {
            RelationshipTraversalAccessMethods.MATCH_VALUE, RelationshipTraversalAccessMethods.MATCH_VALUE,
            RelationshipTraversalAccessMethods.MATCH_VALUE, RelationshipTraversalAccessMethods.OTHER_VALUE
        };
        final List<List<String>> linked
            = List.of(List.of(ELEMENT_MATCH_A, ELEMENT_MATCH_B), List.of(ELEMENT_MATCH_C), List.of(ELEMENT_OTHER));

        for (int index = 0; index < targets.length; index++) {

            FtStoreSeeding.storeAs(method, store, targets[index],
                FtStoreSeeding.Row.target(plan.relationship(), targetRow(plan, rows, values[index])));
        }

        for (int index = 0; index < linked.size(); index++) {

            final String owner = "owner" + index;
            FtStoreSeeding.storeAs(method, store, owner, FtStoreSeeding.Row.of(plan.metadata(), ownerRow(plan, rows)));

            for (final String element: linked.get(index)) {

                FtRelationSeeding.link(method, store, links, owner, element);
            }
        }
    }

    private static void inverseOwners(
        final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan,
        final FtStoreSeeding.Store store, final SeedSequence rows) {

        final List<String> owners = List.of(OWNER_MATCH_A, OWNER_MATCH_B, OWNER_OTHER);
        final String match = RelationshipTraversalAccessMethods.MATCH_VALUE;
        final List<List<String>> leaves
            = List.of(List.of(match, match), List.of(match), List.of(RelationshipTraversalAccessMethods.OTHER_VALUE));

        for (int index = 0; index < owners.size(); index++) {

            FtStoreSeeding.storeAs(method, store, owners.get(index),
                FtStoreSeeding.Row.of(plan.metadata(), ownerRow(plan, rows)));

            for (final String leaf: leaves.get(index)) {

                FtStoreSeeding.storeAll(method, store, List.of(FtRelationSeeding.childOf(store, plan.relationship(),
                    targetRow(plan, rows, leaf), owners.get(index))));
            }
        }
    }
}
