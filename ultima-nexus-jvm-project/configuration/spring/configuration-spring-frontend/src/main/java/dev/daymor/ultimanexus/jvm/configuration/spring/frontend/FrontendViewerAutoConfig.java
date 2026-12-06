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

import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

import dev.daymor.ultimanexus.jvm.application.contract.security.SecurityContextAccessor;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewer;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiViewerSource;

/**
 * Spring Boot auto-configuration that tells the generated views who is looking at
 * them.
 *
 * <p>
 * The registered {@link UiViewerSource} reads the framework's
 * {@link SecurityContextAccessor} — the same principal the server stamps as a
 * row's owner — so a screen compares a row's owner with exactly the name the
 * server compares it with. With no accessor configured (no security on the
 * classpath, or security switched off) every viewer is anonymous, which grants
 * nothing: an owned entity's server narrows an anonymous request the same way.
 * An application that signs its viewers in some other way declares its own
 * {@link UiViewerSource} bean, and this one backs off.
 * </p>
 *
 * {@snippet :
 *
 * @Bean
 * UiViewerSource viewers(SessionUser session) {
 *
 *     return () -> UiViewer.signedIn(session.name(), session.roles());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    UiViewerSource
 * @since  0.9.0
 */
@AutoConfiguration
public class FrontendViewerAutoConfig {

    /**
     * Registers the source that tells a generated view who is looking at it.
     *
     * @param  accessor the principal accessor, asked per rendering so it is found
     *                  whichever auto-configuration registers it and however late.
     * @return          the viewer source.
     */
    @Bean
    @ConditionalOnMissingBean
    public UiViewerSource ultimaNexusUiViewerSource(final ObjectProvider<SecurityContextAccessor> accessor) {

        return () -> viewerOf(accessor.getIfAvailable());
    }

    private static UiViewer viewerOf(final @Nullable SecurityContextAccessor accessor) {

        if (accessor == null) {

            return UiViewer.anonymous();
        }
        return accessor.currentPrincipal()
            .map(principal -> UiViewer.signedIn(principal.name(), principal.roles()))
            .orElseGet(UiViewer::anonymous);
    }
}
