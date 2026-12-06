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

import java.util.Collections;
import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedBehaviour;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityCorsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityPreAuthConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityRoleMatrix;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Pins the remedies {@link CachePrincipalLeakValidator} offers for a per-principal {@code @PreAuth} expression on a
 * cached entity: each one must actually close the leak.
 *
 * <p>
 * A per-tenant cache key does not: two principals of one tenant still differ, so a value loaded for one would be
 * served to the other. Turning the service tier off does, because no value is then cached in front of the check.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachePrincipalLeakValidatorRemedyTest {

    @Test
    void shouldOfferTheServiceTierOffAndNoTenantKeyWhenPreAuthReferencesThePrincipal() {

        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final CachedConfig cached
            = new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
        final SecurityConfig security = new SecurityConfig(true, SecurityRoleMatrix.empty(),
            new SecurityPreAuthConfig("#principal.id == #id", "", "", "", "", ""), false, CsrfMode.DISABLED,
            SecurityCorsConfig.inherit(), Collections.<String, RestrictedFieldConfig>emptyMap());

        CachePrincipalLeakValidator.validate(cached, security,
            FakeSourceType.of("com.example.Memo", SourceShape.RECORD, List.of(), List.of()), environment);

        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("@Cached(service = CacheTier.OFF)")
            .doesNotContain("@TenantScoped");
    }
}
