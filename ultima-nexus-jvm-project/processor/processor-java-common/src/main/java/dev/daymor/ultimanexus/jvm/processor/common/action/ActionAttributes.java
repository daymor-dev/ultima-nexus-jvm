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

package dev.daymor.ultimanexus.jvm.processor.common.action;

import java.util.List;

/**
 * The action-annotation attributes endpoint resolution reads.
 *
 * <p>
 * Both the element-based and the language-neutral readers satisfy this, so the
 * endpoint rules are written once and apply to every input language.
 * </p>
 *
 * {@snippet :
 *
 * String path = attributes.string("path");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
interface ActionAttributes {

    /**
     * Reads a {@code String} attribute.
     *
     * @param  name the attribute name
     * @return      the value, or the empty string when absent
     */
    String string(String name);

    /**
     * Reads a {@code boolean} attribute.
     *
     * @param  name the attribute name
     * @return      the value, or {@code false} when absent
     */
    boolean bool(String name);

    /**
     * Reads a {@code String[]} attribute.
     *
     * @param  name the attribute name
     * @return      the values, empty when absent
     */
    List<String> stringArray(String name);
}
