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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.featureflag;

import java.util.Objects;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.jspecify.annotations.Nullable;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureGated;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.TenantFlagContextFactory;

/**
 * Closes a gated endpoint when its flag is off.
 *
 * <p>
 * Answers {@code 404 Not Found} rather than {@code 403 Forbidden}: a
 * disabled capability is not an authorisation failure, and a
 * {@code 403} would confirm to any caller that the endpoint exists —
 * disclosing unreleased work to exactly the people a dark launch is
 * meant to hide it from. The gated route is indistinguishable from one
 * that was never deployed.
 * </p>
 *
 * <p>
 * The marker is resolved method-first so a single gated action overrides
 * the entity-wide flag, matching how the generator emits the two levels.
 * </p>
 *
 * {@snippet :
 * registry.addInterceptor(new FeatureFlagInterceptor(featureFlags, contextFactory));
 * }
 *
 * @author Malcolm Rozé
 * @see    FeatureGated
 * @since  0.9.0
 */
public class FeatureFlagInterceptor implements HandlerInterceptor {

    /** The evaluation backend. */
    private final FeatureFlagPort featureFlags;

    /** Builds the evaluation subject for the current request. */
    private final TenantFlagContextFactory contextFactory;

    /**
     * Creates the interceptor.
     *
     * @param featureFlags   the evaluation backend.
     * @param contextFactory builds the evaluation subject.
     */
    public FeatureFlagInterceptor(final FeatureFlagPort featureFlags, final TenantFlagContextFactory contextFactory) {

        this.featureFlags = Objects.requireNonNull(featureFlags, "featureFlags");
        this.contextFactory = Objects.requireNonNull(contextFactory, "contextFactory");
    }

    @Override
    public
        boolean preHandle(final HttpServletRequest request, final HttpServletResponse response, final Object handler) {

        final FeatureGated marker = markerOf(handler);

        if (marker == null || isEnabled(marker)) {

            return true;
        }
        response.setStatus(HttpServletResponse.SC_NOT_FOUND);
        return false;
    }

    private boolean isEnabled(final FeatureGated marker) {

        return featureFlags.evaluate(marker.value(), subjectFor(marker)).enabled();
    }

    private FlagContext subjectFor(final FeatureGated marker) {

        if (marker.tenantAware()) {

            return contextFactory.current();
        }
        return FlagContext.EMPTY;
    }

    private static @Nullable FeatureGated markerOf(final Object handler) {

        if (!(handler instanceof final HandlerMethod handlerMethod)) {

            return null;
        }
        final FeatureGated onMethod = handlerMethod.getMethodAnnotation(FeatureGated.class);

        if (onMethod != null) {

            return onMethod;
        }
        return handlerMethod.getBeanType().getAnnotation(FeatureGated.class);
    }
}
