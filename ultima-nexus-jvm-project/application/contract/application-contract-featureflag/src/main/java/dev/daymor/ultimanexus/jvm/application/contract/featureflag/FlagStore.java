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

package dev.daymor.ultimanexus.jvm.application.contract.featureflag;

import java.util.Map;

/**
 * Persists the runtime overrides an operator puts over the configured flag
 * defaults, on the blocking stack.
 *
 * <p>
 * An override switches one flag on or off without a restart or a deploy; it
 * keeps the flag's configured tenant allow-list and rollout percentage. The
 * store is optional: without one the flags stay read-only, as configured.
 * </p>
 *
 * {@snippet :
 *
 * store.set(new FlagOverride("ai-tagging", false));
 * Map<String, Boolean> overrides = store.overrides();
 * store.clear("ai-tagging");
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFlagStore
 * @since  0.9.0
 */
public interface FlagStore {

    /**
     * Returns every stored override.
     *
     * {@snippet :
     *
     * Map<String, Boolean> overrides = store.overrides();
     * }
     *
     * @return the enabled state by flag name.
     */
    Map<String, Boolean> overrides();

    /**
     * Stores an override, replacing the flag's earlier one.
     *
     * {@snippet :
     *
     * store.set(new FlagOverride("semantic-search", true));
     * }
     *
     * @param override the flag and its new state.
     */
    void set(FlagOverride override);

    /**
     * Removes a flag's override, so the configured default applies again.
     *
     * {@snippet :
     *
     * store.clear("semantic-search");
     * }
     *
     * @param name the flag name.
     */
    void clear(String name);
}
