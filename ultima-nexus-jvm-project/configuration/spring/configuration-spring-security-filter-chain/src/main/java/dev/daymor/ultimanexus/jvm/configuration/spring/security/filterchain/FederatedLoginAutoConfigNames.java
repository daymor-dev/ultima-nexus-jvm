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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

/**
 * Names of the auto-configurations that bind the OAuth2 client properties.
 *
 * <p>
 * Held as strings rather than class literals because they live in optional
 * modules: referencing the types would make the framework's own configuration
 * fail to load for every application that does not use federated sign-in.
 * </p>
 *
 * <p>
 * Ordering after them is what makes a {@code @ConditionalOnBean} on the client
 * registration repository work at all. Evaluated earlier it finds nothing, and
 * the entire sign-in flow stays silently off while appearing configured —
 * measured on a running application, where every route answered {@code 401}
 * with the library present and the providers bound.
 * </p>
 *
 * {@snippet :
 *
 * @AutoConfiguration(afterName = FederatedLoginAutoConfigNames.SERVLET_OAUTH2_CLIENT)
 * class MyFederatedConfig {}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class FederatedLoginAutoConfigNames {

    /** Spring Boot's servlet OAuth2 client auto-configuration. */
    public static final String SERVLET_OAUTH2_CLIENT
        = "org.springframework.boot.security.oauth2.client.autoconfigure.OAuth2ClientAutoConfiguration";

    /** Spring Boot's reactive OAuth2 client auto-configuration. */
    public static final String REACTIVE_OAUTH2_CLIENT
        = "org.springframework.boot.security.oauth2.client.autoconfigure.reactive."
            + "ReactiveOAuth2ClientAutoConfiguration";

    private FederatedLoginAutoConfigNames() {

        // Not instantiable
    }
}
