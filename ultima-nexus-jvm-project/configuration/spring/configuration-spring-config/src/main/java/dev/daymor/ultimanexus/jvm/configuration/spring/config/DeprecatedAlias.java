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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

/**
 * A deprecated {@code ultima-nexus.*} key and the key that replaces it.
 *
 * <p>
 * Declare one per alias and hand the list to {@link DeprecatedAliases#warn}. The same pair belongs in the module's
 * configuration metadata as a {@code deprecation.replacement}, so the IDE and the startup log name the same key.
 * </p>
 *
 * @param  oldKey the deprecated key.
 * @param  newKey the key that replaces it.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record DeprecatedAlias(String oldKey, String newKey) {

    /**
     * The warning logged when the deprecated key is set.
     *
     * @return the message naming both keys.
     */
    public String message() {

        return "Property '" + oldKey + "' is deprecated and will be removed; use '" + newKey + "' instead.";
    }
}
