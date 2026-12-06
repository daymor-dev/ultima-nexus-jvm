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

import java.util.Set;

import javax.lang.model.element.TypeElement;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.TriggeredTypes;

/**
 * The annotations the stack generator runs for, and the ones it owns.
 *
 * <p>
 * These are two different sets. The generator must be <em>invoked</em>
 * for every annotation, because a type declaring its stack through a
 * bundling annotation carries no named trigger — and an application's
 * own bundle lives in the application's package, which no fixed pattern
 * can name. It may only <em>claim</em> the triggers it actually owns:
 * claiming an annotation stops the compiler offering it to any later
 * processor, and the round also holds annotations other generators are
 * waiting to see.
 * </p>
 *
 * {@snippet :
 *
 * if (StackTriggers.claims(annotations)) {
 *
 *     return true;
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class StackTriggers {

    /** The annotations this generator owns and may claim. */
    private final Set<String> owned;

    /**
     * Creates the trigger set for a generator.
     *
     * @param owned the annotations the generator owns
     */
    StackTriggers(final Set<String> owned) {

        this.owned = Set.copyOf(owned);
    }

    /**
     * Returns the annotations the generator must be invoked for.
     *
     * @return the supported annotation pattern, matching every annotation
     */
    Set<String> supported() {

        return Set.of(TriggeredTypes.ANY_ANNOTATION);
    }

    /**
     * Reports whether every annotation offered this round is owned here.
     *
     * @param  annotations the annotations offered this round
     * @return             {@code true} when all of them may be claimed
     */
    boolean claims(final Set<? extends TypeElement> annotations) {

        return !annotations.isEmpty()
            && annotations.stream()
                .map(annotation -> annotation.getQualifiedName().toString())
                .allMatch(owned::contains);
    }
}
