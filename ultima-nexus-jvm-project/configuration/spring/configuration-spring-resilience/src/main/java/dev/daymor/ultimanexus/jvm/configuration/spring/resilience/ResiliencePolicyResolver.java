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

package dev.daymor.ultimanexus.jvm.configuration.spring.resilience;

import java.util.Objects;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.resilience.ResiliencePolicy;
import dev.daymor.ultimanexus.jvm.configuration.spring.resilience.ResilienceProperties.PolicyProperties;

/**
 * Merges an entity's {@code @Resilience} selection (a policy name) with the
 * operator's {@link ResilienceProperties} values into a ready-to-apply
 * {@link ResiliencePolicy} — the point where "which policy" meets "what the
 * policy's values are".
 *
 * <p>
 * An empty name selects the {@code default} entry, and a name absent from
 * configuration degrades to {@code default} with a single warning that names
 * the missing policy — a typo never fails the boot. When the runtime is
 * disabled, or when neither the named nor the {@code default} policy is
 * configured, the resolver returns an inert policy and the guarded service runs
 * unbounded: opting in with {@code @Resilience} but setting no values is a
 * no-op, not an accidental limit of one.
 * </p>
 *
 * {@snippet :
 *
 * ResiliencePolicyResolver resolver = new ResiliencePolicyResolver(properties);
 *
 * ResiliencePolicy resolved = resolver.resolve("strict");
 * }
 *
 * @author Malcolm Rozé
 * @see    ResiliencePolicy
 * @since  0.9.0
 */
public final class ResiliencePolicyResolver {

    /** Logs the fall-back warning when a named policy is undefined. */
    private static final Logger LOG = LoggerFactory.getLogger(ResiliencePolicyResolver.class);

    /** The operator-tuned resilience values. */
    private final ResilienceProperties properties;

    /**
     * Creates a resolver over the given resilience properties.
     *
     * @param properties the operator-tuned {@code ultima-nexus.resilience.*}
     *                   values.
     */
    public ResiliencePolicyResolver(final ResilienceProperties properties) {

        this.properties = Objects.requireNonNull(properties, "properties");
    }

    /**
     * Resolves the effective policy for one guarded service.
     *
     * @param  requestedName the policy name the entity selected, possibly
     *                       empty.
     * @return               the resolved policy; inert when nothing applies.
     */
    public ResiliencePolicy resolve(final String requestedName) {

        Objects.requireNonNull(requestedName, "requestedName");

        if (!properties.enabled()) {

            return ResiliencePolicy.inert();
        }
        final PolicyProperties configured = lookup(requestedName);

        if (configured == null) {

            return ResiliencePolicy.inert();
        }
        return configured.toPolicy(effectiveName(requestedName));
    }

    private @Nullable PolicyProperties lookup(final String requestedName) {

        if (requestedName.isBlank()) {

            return properties.policy().get(ResiliencePolicy.DEFAULT_NAME);
        }
        final PolicyProperties named = properties.policy().get(requestedName);

        if (named == null) {

            LOG.warn("Resilience policy '{}' is not defined under ultima-nexus.resilience.policy.*;"
                + " falling back to the 'default' policy.", requestedName);
            return properties.policy().get(ResiliencePolicy.DEFAULT_NAME);
        }
        return named;
    }

    private String effectiveName(final String requestedName) {

        if (requestedName.isBlank() || !properties.policy().containsKey(requestedName)) {

            return ResiliencePolicy.DEFAULT_NAME;
        }
        return requestedName;
    }
}
