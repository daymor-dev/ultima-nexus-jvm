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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagRule;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;

/**
 * Builds the admin endpoint's view of the flags from the configured rules and
 * the runtime overrides.
 *
 * {@snippet :
 *
 * List<FlagView> views = FlagViews.of(properties.toRules(), overrides);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class FlagViews {

    private FlagViews() {

        // Not instantiable
    }

    /**
     * Lists every configured or overridden flag, sorted by name.
     *
     * @param  configured the configured rules.
     * @param  overrides  the runtime overrides.
     * @return            one view per flag.
     */
    static List<FlagView> of(final Map<String, FlagRule> configured, final FlagOverrides overrides) {

        final Map<String, Boolean> overridden = overrides.snapshot();
        final List<FlagView> views = new ArrayList<>();
        overrides.mergedOver(configured)
            .forEach((name, rule) -> views.add(new FlagView(name, rule.enabled(), overridden.containsKey(name),
                rule.tenants(), rule.rolloutPercentage())));
        views.sort(Comparator.comparing(FlagView::name));
        return List.copyOf(views);
    }
}
