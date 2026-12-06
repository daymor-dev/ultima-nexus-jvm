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

package dev.daymor.ultimanexus.jvm.configuration.spring.frontend;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.ui.UiLocaleSource;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiTextResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxAppearanceAdvice;
import dev.daymor.ultimanexus.jvm.infrastructure.frontend.htmx.HtmxAppearanceController;

/**
 * Wires the per-person light/dark appearance choice for the rendered frontend.
 *
 * <p>
 * Its own auto-configuration rather than another nested class inside the theme one,
 * because the choice is a different concern from the theme: a theme is what the
 * application ships, an appearance is what somebody picked on top of it. Keeping
 * them apart also means an application can replace one without inheriting the
 * other's beans.
 * </p>
 *
 * {@snippet :
 *
 * // Registered automatically; the shared layout reads the attributes it contributes.
 * }
 *
 * @author Malcolm Rozé
 * @see    HtmxAppearanceAdvice
 * @since  0.9.0
 */
@AutoConfiguration(after = FrontendAutoConfig.class)
@ConditionalOnClass(HtmxAppearanceController.class)
public class FrontendAppearanceAutoConfig {

    /**
     * Registers the advice supplying the appearance and language of the person being
     * rendered to.
     *
     * <p>
     * Registered explicitly rather than left to component scanning: the framework's
     * classes sit outside an application's scanned packages, so the
     * {@code @ControllerAdvice} stereotype alone never instantiates this — and without
     * it every page would silently fall back to the application's own default.
     * </p>
     *
     * @param  properties   the bound {@code ultima-nexus.frontend.*} properties.
     * @param  locales      where the rendered language is read from.
     * @param  textResolver resolves each option's name for the request locale.
     * @return              the htmx appearance advice.
     */
    @Bean
    @ConditionalOnMissingBean
    public HtmxAppearanceAdvice ultimaNexusHtmxAppearanceAdvice(
        final FrontendProperties properties, final UiLocaleSource locales, final UiTextResolver textResolver) {

        return new HtmxAppearanceAdvice(properties.resolveColorScheme(), locales, textResolver);
    }

    /**
     * Registers the endpoint a person's appearance choice is posted to.
     *
     * @return the htmx appearance controller.
     */
    @Bean
    @ConditionalOnMissingBean
    public HtmxAppearanceController ultimaNexusHtmxAppearanceController() {

        return new HtmxAppearanceController();
    }
}
