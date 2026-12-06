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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.unit;

import com.squareup.javapoet.CodeBlock;

import dev.daymor.ultimanexus.jvm.processor.common.action.ActionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.statemachine.TransitionDescriptor;
import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactiveLinkClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;

/**
 * The scope proof of the blocking use-case test of a lifecycle transition on an {@code @OwnedBy} entity with a second
 * subject.
 *
 * <p>
 * The use case of such a transition runs inside {@code TransitionScopes.call(party, ...)}, which is what makes the
 * store's own scope the transition's. The store is a mock in the unit test, so the load and the compare-and-set write
 * assert the party in force from inside the call: they narrow a sampled caller's scope the way the store would and
 * require the party the transition is reserved to. A use case that ran outside the party sees the caller's own scope
 * and fails.
 * </p>
 *
 * {@snippet :
 *
 * CodeBlock answer = BlockingTransitionScope.answer(transition);
 * }
 *
 * @author Malcolm Rozé
 * @see    ActionUseCaseUnitTestEmitter
 * @since  0.9.0
 */
final class BlockingTransitionScope {

    /** The owner the sampled caller's scope is bound to. */
    private static final String OWNER_SAMPLE = "owner";

    /** The entity field the store answers with. */
    private static final String ENTITY_FIELD = "entity";

    private BlockingTransitionScope() {

        // Not instantiable
    }

    /**
     * Whether the action is a transition of an owned entity that has a second subject.
     *
     * @param  naming the test naming.
     * @param  action the action under test.
     * @return        {@code true} when the transition runs inside a party scope.
     */
    static boolean appliesTo(final ActionTestNaming naming, final ActionDescriptor action) {

        return naming.owned() && naming.twoParty() && naming.transitionFor(action) != null;
    }

    /**
     * The answer of a store call made inside the transition's party scope.
     *
     * @param  transition the transition the action backs.
     * @return            a lambda asserting the party in force, then answering the entity.
     */
    static CodeBlock answer(final TransitionDescriptor transition) {

        // A scope that reads shared rows read-only, so that every narrowing differs from the caller's own scope.
        final CodeBlock caller
            = CodeBlock.of("$T.ownedAndShared($S).withParty()", ReactiveLinkClassNames.OWNERSHIP_SCOPE, OWNER_SAMPLE);

        return CodeBlock.builder()
            .add("invocation -> {\n")
            .indent()
            .add("$T.assertThat($T.read($L)).isEqualTo($L.$L());\n", SpringTestClassNames.ASSERTJ_ASSERTIONS,
                SpringTestClassNames.TRANSITION_SCOPES, caller, caller, transition.scopeMethod())
            .add("return $T.of($N);\n", SpringTestClassNames.OPTIONAL, ENTITY_FIELD)
            .unindent()
            .add("}")
            .build();
    }
}
