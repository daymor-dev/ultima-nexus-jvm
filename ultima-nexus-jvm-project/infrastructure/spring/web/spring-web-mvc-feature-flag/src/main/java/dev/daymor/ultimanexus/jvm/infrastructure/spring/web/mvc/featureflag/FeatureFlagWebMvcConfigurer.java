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

import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureGated;

/**
 * Registers the {@link FeatureFlagInterceptor} against every request
 * path.
 *
 * <p>
 * The interceptor short-circuits when the resolved handler carries no
 * {@link FeatureGated} marker, so registering it globally costs an
 * annotation lookup per request and gates nothing else.
 * </p>
 *
 * <p>
 * Without this registration the marker the code generator stamps would
 * be inert and a gated endpoint would serve its data with the flag off —
 * so this is the piece that makes the gate real, not an optimisation.
 * </p>
 *
 * @author Malcolm Rozé
 * @see    FeatureFlagInterceptor
 * @since  0.9.0
 */
public final class FeatureFlagWebMvcConfigurer implements WebMvcConfigurer {

    /** The interceptor constructor-injected by the auto-config. */
    private final FeatureFlagInterceptor interceptor;

    /**
     * Creates a configurer wrapping the supplied interceptor.
     *
     * @param interceptor the interceptor to register.
     */
    public FeatureFlagWebMvcConfigurer(final FeatureFlagInterceptor interceptor) {

        this.interceptor = Objects.requireNonNull(interceptor, "interceptor");
    }

    @Override
    public void addInterceptors(final InterceptorRegistry registry) {

        registry.addInterceptor(interceptor).addPathPatterns("/**");
    }
}
