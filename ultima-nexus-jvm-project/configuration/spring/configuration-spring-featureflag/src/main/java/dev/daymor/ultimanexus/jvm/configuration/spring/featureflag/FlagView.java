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

package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import java.util.Set;

/**
 * What the admin endpoint reports for one flag.
 *
 * @param  name              the flag name.
 * @param  enabled           whether the flag is on, after any override.
 * @param  overridden        whether a runtime override decides {@code enabled}.
 * @param  tenants           the tenants the flag is confined to; empty means all.
 * @param  rolloutPercentage the share of subjects the flag reaches.
 * @author                   Malcolm Rozé
 * @since                    0.9.0
 */
public record FlagView(String name, boolean enabled, boolean overridden, Set<String> tenants, int rolloutPercentage) {

    /**
     * Copies the tenants so the view cannot change.
     *
     * @param name              the flag name.
     * @param enabled           whether the flag is on.
     * @param overridden        whether an override decides it.
     * @param tenants           the tenants the flag is confined to.
     * @param rolloutPercentage the share of subjects the flag reaches.
     */
    public FlagView {

        tenants = Set.copyOf(tenants);
    }
}
