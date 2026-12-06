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

import java.util.Objects;

/**
 * One runtime override: a flag switched on or off over its configured default.
 *
 * {@snippet :
 *
 * store.set(new FlagOverride("ai-tagging", false));
 * }
 *
 * @param  name    the flag name.
 * @param  enabled whether the flag is on.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record FlagOverride(String name, boolean enabled) {

    /**
     * Canonical constructor enforcing the required name.
     *
     * @param name    the flag name.
     * @param enabled whether the flag is on.
     */
    public FlagOverride {

        Objects.requireNonNull(name, "name");
    }
}
