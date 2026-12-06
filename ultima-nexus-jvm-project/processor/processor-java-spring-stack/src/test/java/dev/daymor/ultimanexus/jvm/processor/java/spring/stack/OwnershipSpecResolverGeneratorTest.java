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

import com.squareup.javapoet.ClassName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link OwnershipSpecResolverGenerator}, covering the write-side
 * lookups a persistence adapter narrows an owned entity's filtered writes through.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class OwnershipSpecResolverGeneratorTest {

    /** The package the generated bean lives in. */
    private static final String PACKAGE = "com.example";

    /** The processor name embedded in {@code @Generated}. */
    private static final String PROCESSOR = "test.Processor";

    /** The generated bean's source. */
    private final String code = OwnershipSpecResolverGenerator
        .generate(PACKAGE, "Note", ClassName.get(PACKAGE, "NoteEntity"), false, PROCESSOR)
        .toString();

    @Test
    void shouldNarrowFilteredWritesToWritableScope() {

        // The read scope includes shared rows a reader may not change, so a write narrowed by it would reach them.
        assertThat(code).contains("public Specification<NoteEntity> writable()")
            .contains(
                "return OwnershipSpecifications.scoped(TransitionScopes.writable(resolver.resolve(policy)), policy)");
    }

    @Test
    void shouldFailClosedWhenResolvingWriteScope() {

        // An undeclared policy must throw rather than hand a filtered write an unrestricted scope.
        assertThat(code).contains("public OwnershipScope writeScope()")
            .contains("return resolver.resolve(policy())")
            .contains("declares @OwnedBy but no ownership policy is registered for it");
    }

    // The stores narrowing without a Specification need the scopes themselves: the read one for lookups and
    // filtered reads, and only its writable part for a change or removal.
    @Test
    void shouldHandTheReadAndWritableScopesToStoresWithoutSpecifications() {

        assertThat(code)
            .contains("public OwnershipScope readScope() {\n"
                + "        return TransitionScopes.read(resolver.resolve(policy()));\n    }")
            .contains("public OwnershipScope writableScope() {\n"
                + "        return TransitionScopes.writable(resolver.resolve(policy()));\n    }");
    }

    // A write that references a row of this entity asks this bean, which owns the predicate, whether the caller
    // reads that row; the policy it answers by is the entity's own, so a stores adapter can narrow by it too.
    @Test
    void shouldAnswerWhetherReferencedRowIsReadableByItsOwnPolicy() {

        assertThat(code).contains("public boolean readableReference(")
            .contains("policy.grantedBy(writerType, writerKey) ? TransitionScopes.writable(resolver.resolve(policy))")
            .contains("OwnedTargetRows.readable(entityManager, type, id, scope, policy)")
            .contains("public OwnershipPolicy policy()");
    }

    // A read that bypasses the repository (the controller's on-the-fly projection) is joined to this predicate. Unlike
    // resolveOwnershipSpec it must never hand back "no narrowing": a bean that has not started is a refusal.
    @Test
    void shouldHandReadOutsideTheRepositoryTheReadablePredicateAndRefuseWithoutIt() {

        assertThat(code).contains("public static Specification<NoteEntity> requireReadable() {\n"
            + "        final NoteOwnershipSpec current = holder;\n"
            + "        if (current == null) {\n"
            + "            throw new OwnershipUnavailableException("
            + "\"Note\");\n"
            + "        }\n"
            + "        return current.readable();\n    }");
    }

    @Test
    void shouldAskTheParentsOwnPredicateOnlyForAnEntityOwnedThroughIt() {

        final String derived = OwnershipSpecResolverGenerator
            .generate(PACKAGE, "Entry", ClassName.get(PACKAGE, "EntryEntity"), true, PROCESSOR)
            .toString();

        assertThat(derived).contains("public boolean writableParent(")
            .contains(
                "OwnedParentRows.writable(entityManager, parentType, parentId, resolver.resolve(policy), policy)");
        assertThat(code).doesNotContain("writableParent");
    }
}
