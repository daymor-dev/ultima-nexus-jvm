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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the class-level markers {@link ReactiveControllerClassGenerator}
 * stamps from entity-level declarations — the same markers the blocking
 * controller carries, read by the reactive stack's own enforcement points.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveControllerClassGeneratorMarkersTest {

    @Test
    void shouldStampTheRateLimitMarkerWhenTheEntityDeclaresRateLimit() {

        final RateLimitConfig limit = new RateLimitConfig(true, "5/1m", "IP", List.of("probe=2/1m"), 0, "REJECT");

        final String code = ReactiveControllerFixtures
            .generateCollapsed(ReactiveControllerFixtures.metadata(DtoTypology.SAME, DtoContext.DEFAULT, limit));

        assertThat(code).as("the reactive web filter reads the same class-level marker the servlet interceptor does")
            .contains("import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.ratelimit.RateLimited;")
            .contains("@RateLimited( value = \"5/1m\", keyBy = \"IP\", tier = \"probe=2/1m\" )");
    }

    @Test
    void shouldStampCrossOriginWhenTheEntityOverridesCors() {

        final SecurityCorsConfig cors
            = new SecurityCorsConfig(List.of("https://app.example"), List.of(), List.of(), false);
        final SecurityConfig security = new SecurityConfig(true, SecurityRoleMatrix.empty(),
            SecurityPreAuthConfig.none(), false, CsrfMode.DISABLED, cors, Map.of());
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());

        final String code = ReactiveControllerFixtures.generateCollapsed(
            ReactiveControllerFixtures.metadata(DtoTypology.SAME, context, RateLimitConfig.disabled()));

        assertThat(code).as("WebFlux honours @CrossOrigin exactly as Spring MVC does")
            .contains("@CrossOrigin( origins = {\"https://app.example\"} )");
    }

    @Test
    void shouldStampNeitherMarkerWhenTheEntityDeclaresNeither() {

        final String code = ReactiveControllerFixtures.generateCollapsed(
            ReactiveControllerFixtures.metadata(DtoTypology.SAME, DtoContext.DEFAULT, RateLimitConfig.disabled()));

        assertThat(code).doesNotContain("@RateLimited").doesNotContain("@CrossOrigin");
    }
}
