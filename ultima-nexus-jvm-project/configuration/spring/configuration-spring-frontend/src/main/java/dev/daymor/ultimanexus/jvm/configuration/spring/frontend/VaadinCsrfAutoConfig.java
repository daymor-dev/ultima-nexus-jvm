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

import com.vaadin.flow.spring.security.RequestUtil;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.context.annotation.Bean;
import org.springframework.security.web.util.matcher.RequestMatcher;

import dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain.HttpSecurityCustomizer;

/**
 * Spring Boot auto-configuration that keeps a Vaadin frontend working once the
 * security chain protects against cross-site request forgery.
 *
 * <p>
 * Vaadin's own requests — the UI round trips, heartbeats, push and uploads —
 * carry Vaadin's own anti-forgery token, which Vaadin checks itself, and never
 * the one Spring Security expects. Once the chain keeps a session and so asks
 * a state-changing request for its token, every such request would be refused
 * and the views would stop responding. They are exempted exactly as Vaadin's
 * own security configuration exempts them, by Vaadin's own recognition of its
 * internal requests; every other request stays protected.
 * </p>
 *
 * {@snippet :
 *
 * // No application code: present whenever Vaadin and the framework's chain are.
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpSecurityCustomizer
 * @since  0.9.0
 */
@AutoConfiguration(afterName = VaadinCsrfAutoConfig.VAADIN_SECURITY_AUTO_CONFIG)
@ConditionalOnClass({
    RequestUtil.class, HttpSecurityCustomizer.class
})
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnBean(RequestUtil.class)
public class VaadinCsrfAutoConfig {

    /**
     * Vaadin's auto-configuration registering {@link RequestUtil} once Spring
     * Security is present.
     */
    public static final String VAADIN_SECURITY_AUTO_CONFIG = "com.vaadin.flow.spring.SpringSecurityAutoConfiguration";

    /**
     * Exempts Vaadin's internal requests from the chain's anti-forgery check.
     *
     * @param  requestUtil Vaadin's recognition of its own internal requests.
     * @return             The customizer adding the exemption.
     */
    @Bean
    public HttpSecurityCustomizer ultimaNexusVaadinCsrfExemption(final RequestUtil requestUtil) {

        return exempting(requestUtil::isFrameworkInternalRequest);
    }

    /**
     * Builds the customizer exempting the requests the matcher recognises as
     * Vaadin's own.
     *
     * @param  frameworkInternal recognises Vaadin's internal requests.
     * @return                   The customizer adding the exemption.
     */
    static HttpSecurityCustomizer exempting(final RequestMatcher frameworkInternal) {

        return http -> http.csrf(csrf -> csrf.ignoringRequestMatchers(frameworkInternal));
    }
}
