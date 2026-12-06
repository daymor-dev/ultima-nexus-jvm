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

/**
 * Selects template fragments by a capability the entity does or does not
 * expose.
 *
 * <p>
 * The Compose generators gate whole fragments — an update function, an edit
 * intent, a route parameter — on the entity's operation set, and every one of
 * those gates reads the same way: this fragment, or nothing. Naming that
 * choice once keeps the sixteen call sites declarative.
 * </p>
 *
 * {@snippet :
 *
 * String updateFunction = GeneratedFragments.onlyIf(operations.hasUpdateById(), UPDATE_TEMPLATE);
 * }
 *
 * @author Malcolm Rozé
 * @see    ComposeStateGenerator
 * @since  0.9.0
 */
final class GeneratedFragments {

    private GeneratedFragments() {

        // Not instantiable
    }

    /**
     * Returns the fragment when the condition holds, and nothing otherwise.
     *
     * @param  condition whether the fragment applies.
     * @param  fragment  the template fragment.
     * @return           the fragment, or the empty string.
     */
    static String onlyIf(final boolean condition, final String fragment) {

        if (condition) {

            return fragment;
        }
        return "";
    }

    /**
     * Returns the first fragment when the condition holds, and the second
     * otherwise.
     *
     * @param  condition whether the first fragment applies.
     * @param  fragment  the fragment for a holding condition.
     * @param  otherwise the fragment for a failing one.
     * @return           the selected fragment.
     */
    static String either(final boolean condition, final String fragment, final String otherwise) {

        if (condition) {

            return fragment;
        }
        return otherwise;
    }
}
