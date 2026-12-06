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

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;

/**
 * Emits the statements seeding the traversal dataset of an entity persisted through JPA: related targets carrying
 * the chosen leaf values and the owners pointing at them, one shape per traversal kind.
 *
 * <p>
 * The owners and targets are persisted through the {@code em} entity manager the caller opened; a store that is
 * not JPA seeds through {@link RelationalTraversalSeed}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class JpaTraversalSeed {

    /** Codegen format building one varied target row into a named local. */
    private static final String BUILD_TARGET = "final var $L = $L.toBuilder().$N($S).build()";

    /** Codegen format persisting a named local. */
    private static final String PERSIST_LOCAL = "em.persist($L)";

    /** Codegen format persisting a target row that points back at an inverse owner. */
    private static final String PERSIST_INVERSE_TARGET = "em.persist($L.toBuilder().$N($S).$N($L).build())";

    /** Local name of the first matching collection element. */
    private static final String ELEMENT_MATCH_A = "elementMatchA";

    /** Local name of the second matching collection element on the same owner. */
    private static final String ELEMENT_MATCH_B = "elementMatchB";

    /** The {@code java.util.Set} type name — collection-owner seeding. */
    private static final ClassName SET_TYPE = ClassName.get("java.util", "Set");

    private JpaTraversalSeed() {

        throw new AssertionError("no instances");
    }

    static void inverse(final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan) {

        final SeedSequence rows = new SeedSequence();
        appendInverseOwner(method, plan, rows, "ownerMatchA",
            List.of(RelationshipTraversalAccessMethods.MATCH_VALUE, RelationshipTraversalAccessMethods.MATCH_VALUE));
        appendInverseOwner(method, plan, rows, "ownerMatchB", List.of(RelationshipTraversalAccessMethods.MATCH_VALUE));
        appendInverseOwner(method, plan, rows, "ownerOther", List.of(RelationshipTraversalAccessMethods.OTHER_VALUE));
    }

    private static void appendInverseOwner(
        final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan,
        final SeedSequence rows, final String owner, final List<String> leaves) {

        method.addStatement("final var $L = $L", owner, rows.next(plan.ownerBuilder(), plan.ownerSimpleName()))
            .addStatement(PERSIST_LOCAL, owner);

        for (final String leaf: leaves) {

            method.addStatement(PERSIST_INVERSE_TARGET, rows.next(plan.targetBuilder(), plan.targetSimpleName()),
                plan.leafField(), leaf, plan.mappedByField(), owner);
        }
    }

    static void singular(final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan) {

        final SeedSequence rows = new SeedSequence();
        appendSingularOwner(method, plan, rows, "targetMatchA", RelationshipTraversalAccessMethods.MATCH_VALUE);
        appendSingularOwner(method, plan, rows, "targetMatchB", RelationshipTraversalAccessMethods.MATCH_VALUE);
        appendSingularOwner(method, plan, rows, "targetOther", RelationshipTraversalAccessMethods.OTHER_VALUE);
    }

    private static void appendSingularOwner(
        final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan,
        final SeedSequence rows, final String local, final String value) {

        method
            .addStatement(BUILD_TARGET, local, rows.next(plan.targetBuilder(), plan.targetSimpleName()),
                plan.leafField(), value)
            .addStatement(PERSIST_LOCAL, local)
            .addStatement("em.persist($L.toBuilder().$N($L).build())",
                rows.next(plan.ownerBuilder(), plan.ownerSimpleName()), plan.relationshipField(), local);
    }

    static
        void collection(final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan) {

        final SeedSequence rows = new SeedSequence();
        method
            .addStatement(BUILD_TARGET, ELEMENT_MATCH_A, rows.next(plan.targetBuilder(), plan.targetSimpleName()),
                plan.leafField(), RelationshipTraversalAccessMethods.MATCH_VALUE)
            .addStatement(BUILD_TARGET, ELEMENT_MATCH_B, rows.next(plan.targetBuilder(), plan.targetSimpleName()),
                plan.leafField(), RelationshipTraversalAccessMethods.MATCH_VALUE)
            .addStatement(PERSIST_LOCAL, ELEMENT_MATCH_A)
            .addStatement(PERSIST_LOCAL, ELEMENT_MATCH_B)
            .addStatement("em.persist($L.toBuilder().$N($T.of($L, $L)).build())",
                rows.next(plan.ownerBuilder(), plan.ownerSimpleName()), plan.relationshipField(), SET_TYPE,
                ELEMENT_MATCH_A, ELEMENT_MATCH_B);
        appendCollectionOwner(method, plan, rows, "elementMatchC", RelationshipTraversalAccessMethods.MATCH_VALUE);
        appendCollectionOwner(method, plan, rows, "elementOther", RelationshipTraversalAccessMethods.OTHER_VALUE);
    }

    private static void appendCollectionOwner(
        final MethodSpec.Builder method, final RelationshipTraversalAccessMethods.TraversalPlan plan,
        final SeedSequence rows, final String local, final String value) {

        method
            .addStatement(BUILD_TARGET, local, rows.next(plan.targetBuilder(), plan.targetSimpleName()),
                plan.leafField(), value)
            .addStatement(PERSIST_LOCAL, local)
            .addStatement("em.persist($L.toBuilder().$N($T.of($L)).build())",
                rows.next(plan.ownerBuilder(), plan.ownerSimpleName()), plan.relationshipField(), SET_TYPE, local);
    }
}
