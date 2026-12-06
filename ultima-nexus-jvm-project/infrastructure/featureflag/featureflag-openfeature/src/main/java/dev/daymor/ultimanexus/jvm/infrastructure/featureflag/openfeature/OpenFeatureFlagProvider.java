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

package dev.daymor.ultimanexus.jvm.infrastructure.featureflag.openfeature;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

import dev.openfeature.sdk.Client;
import dev.openfeature.sdk.FlagEvaluationDetails;
import dev.openfeature.sdk.ImmutableContext;
import dev.openfeature.sdk.Value;
import dev.openfeature.sdk.exceptions.OpenFeatureError;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagDecision;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagReason;

/**
 * Evaluates flags through a managed platform reached over the
 * OpenFeature standard.
 *
 * <p>
 * The framework integrates the vendor-neutral OpenFeature client rather
 * than any one vendor's SDK, so every platform that ships an OpenFeature
 * provider — Unleash, LaunchDarkly, ConfigCat, GO Feature Flag, and
 * others — becomes a usable backend through this single adapter, and
 * switching between them is a configuration change rather than a
 * rewrite. Nothing above this class learns which platform is installed.
 * </p>
 *
 * <p>
 * The framework's neutral {@link FlagContext} maps onto OpenFeature's
 * evaluation context: the targeting key becomes the standard
 * {@code targetingKey} a platform buckets rollouts on, and the tenant
 * plus any attributes become context attributes targeting rules can
 * match. That mapping is what lets a rule authored in the platform's UI
 * see the same subject the configuration-backed backend would.
 * </p>
 *
 * <p>
 * An evaluation never propagates a backend failure: OpenFeature reports
 * an unreachable provider as an error-coded detail, which is translated
 * to {@link FlagReason#ERROR} carrying the caller's default, so a flag
 * platform outage degrades a gated capability rather than failing the
 * request that merely passes through it.
 * </p>
 *
 * {@snippet :
 *
 * FeatureFlagPort flags = new OpenFeatureFlagProvider(openFeatureClient);
 *
 * boolean enabled = flags.isEnabled("new-checkout", FlagContext.forTenant("acme"));
 * }
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagPort
 * @since  0.9.0
 */
public class OpenFeatureFlagProvider implements FeatureFlagPort {

    /** The evaluation-context attribute carrying the tenant. */
    public static final String TENANT_ATTRIBUTE = "tenant";

    /** Reports a backend that could not be consulted. */
    private static final Logger LOGGER = LoggerFactory.getLogger(OpenFeatureFlagProvider.class);

    /** The OpenFeature client evaluations are delegated to. */
    private final Client client;

    /** The decision applied when the backend cannot be consulted. */
    private final boolean fallback;

    /**
     * Creates a provider that closes a gated capability when the backend
     * cannot be consulted.
     *
     * @param client the OpenFeature client.
     */
    public OpenFeatureFlagProvider(final Client client) {

        this(client, false);
    }

    /**
     * Creates a provider over an OpenFeature client.
     *
     * @param client   the OpenFeature client.
     * @param fallback the decision applied when the backend cannot be
     *                 consulted.
     */
    public OpenFeatureFlagProvider(final Client client, final boolean fallback) {

        this.client = Objects.requireNonNull(client, "client");
        this.fallback = fallback;
    }

    @Override
    public FlagDecision evaluate(final String flag, final FlagContext context) {

        Objects.requireNonNull(flag, "flag");
        Objects.requireNonNull(context, "context");
        final FlagEvaluationDetails<Boolean> details = detailsOf(flag, context);

        if (details == null || details.getErrorCode() != null) {

            return FlagDecision.error(flag, fallback);
        }
        return decisionOf(flag, details);
    }

    private @Nullable FlagEvaluationDetails<Boolean> detailsOf(final String flag, final FlagContext context) {

        try {

            return client.getBooleanDetails(flag, fallback, evaluationContextOf(context));
        } catch (final OpenFeatureError exception) {

            LOGGER.warn("Feature flag '{}' could not be evaluated; applying the default ({}).", flag, fallback,
                exception);
            return null;
        }
    }

    private static FlagDecision decisionOf(final String flag, final FlagEvaluationDetails<Boolean> details) {

        if (Boolean.TRUE.equals(details.getValue())) {

            return FlagDecision.on(flag);
        }
        return FlagDecision.off(flag, FlagReason.DISABLED);
    }

    private static ImmutableContext evaluationContextOf(final FlagContext context) {

        final Map<String, Value> attributes = new HashMap<>();

        if (context.tenant() != null) {

            attributes.put(TENANT_ATTRIBUTE, new Value(context.tenant()));
        }
        context.attributes().forEach((name, value) -> attributes.put(name, new Value(value)));
        return new ImmutableContext(context.effectiveTargetingKey().orElse(""), attributes);
    }
}
