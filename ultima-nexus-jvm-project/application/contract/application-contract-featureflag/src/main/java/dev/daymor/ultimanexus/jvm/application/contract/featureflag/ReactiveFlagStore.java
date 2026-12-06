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
import java.util.concurrent.Flow;

/**
 * Persists the runtime overrides an operator puts over the configured flag
 * defaults, without blocking.
 *
 * <p>
 * The peer of {@link FlagStore} for the reactive stack: each operation
 * returns a publisher that does nothing until subscribed.
 * </p>
 *
 * {@snippet :
 *
 * Flow.Publisher<Void> done = store.set(new FlagOverride("ai-tagging", false));
 * }
 *
 * @author Malcolm Rozé
 * @see    FlagStore
 * @since  0.9.0
 */
public interface ReactiveFlagStore {

    /**
     * Returns every stored override.
     *
     * {@snippet :
     *
     * Flow.Publisher<Map<String, Boolean>> overrides = store.overrides();
     * }
     *
     * @return a publisher emitting the enabled state by flag name once.
     */
    Flow.Publisher<Map<String, Boolean>> overrides();

    /**
     * Stores an override, replacing the flag's earlier one.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> done = store.set(new FlagOverride("semantic-search", true));
     * }
     *
     * @param  override the flag and its new state.
     * @return          a publisher completing once the override is stored.
     */
    Flow.Publisher<Void> set(FlagOverride override);

    /**
     * Removes a flag's override, so the configured default applies again.
     *
     * {@snippet :
     *
     * Flow.Publisher<Void> done = store.clear("semantic-search");
     * }
     *
     * @param  name the flag name.
     * @return      a publisher completing once the override is removed.
     */
    Flow.Publisher<Void> clear(String name);
}
