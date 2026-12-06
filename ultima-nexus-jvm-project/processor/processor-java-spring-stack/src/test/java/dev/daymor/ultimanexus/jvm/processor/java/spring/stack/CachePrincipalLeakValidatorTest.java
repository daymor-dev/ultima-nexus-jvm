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

import javax.tools.Diagnostic;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.CsrfMode;
import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;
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
 * Unit tests for {@link CachePrincipalLeakValidator} verifying that
 * the dangerous combination of {@code @Cached} +
 * per-principal-referencing {@code @PreAuth} SpEL produces an
 * {@link Diagnostic.Kind#ERROR}, while safe combinations
 * (role-only SpEL, no caching, no SpEL) are accepted silently.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CachePrincipalLeakValidatorTest {

    /** Token any error message contains so the test can confirm the leak diagnostic fired. */
    private static final String DIAGNOSTIC_HALLMARK = "@Cached cannot be combined with @PreAuth SpEL";

    /** Slot name the test pins SpEL into for the dangerous-token cases. */
    private static final String FIND_BY_ID = "findById";

    /** Slot name constant — extracted to satisfy checkstyle's {@code MultipleStringLiterals} rule. */
    private static final String FIND_ALL = "findAll";

    /** Slot name constant — extracted to satisfy checkstyle's {@code MultipleStringLiterals} rule. */
    private static final String SAVE = "save";

    /** Slot name constant — extracted to satisfy checkstyle's {@code MultipleStringLiterals} rule. */
    private static final String UPDATE_BY_ID = "updateById";

    /** Slot name constant — extracted to satisfy checkstyle's {@code MultipleStringLiterals} rule. */
    private static final String PATCH_BY_ID = "patchById";

    /** Slot name constant — extracted to satisfy checkstyle's {@code MultipleStringLiterals} rule. */
    private static final String DELETE_BY_ID = "deleteById";

    /** The declaration diagnostics are anchored to. */
    private FakeSourceType type;

    /** Records the diagnostics the validator reports — fresh per test. */
    private FakeSourceEnvironment environment;

    @BeforeEach
    void setUp() {

        type = FakeSourceType.of("com.example.Subject", SourceShape.RECORD, List.of(), List.of());
        environment = new FakeSourceEnvironment();
    }

    @Test
    void shouldEmitErrorWhenCachedCombinedWithAuthenticationSpel() {

        final SecurityConfig security = securityWithSlot(FIND_BY_ID, "hasRole('ADMIN') and authentication.name == 'x'");

        CachePrincipalLeakValidator.validate(enabledCache(), security, type, environment);

        assertSingleErrorContaining(DIAGNOSTIC_HALLMARK);
    }

    @Test
    void shouldEmitErrorWhenCachedCombinedWithPrincipalReference() {

        final SecurityConfig security = securityWithSlot(FIND_BY_ID, "#principal.id == #id");

        CachePrincipalLeakValidator.validate(enabledCache(), security, type, environment);

        assertSingleErrorContaining(DIAGNOSTIC_HALLMARK);
    }

    @Test
    void shouldEmitErrorWhenCachedCombinedWithRootAuthentication() {

        final SecurityConfig security = securityWithSlot(SAVE, "#root.authentication.name != null");

        CachePrincipalLeakValidator.validate(enabledCache(), security, type, environment);

        assertSingleErrorContaining(DIAGNOSTIC_HALLMARK);
    }

    @Test
    void shouldEmitErrorWhenCachedCombinedWithSecurityBeanReference() {

        final SecurityConfig security = securityWithSlot(UPDATE_BY_ID, "@security.canEdit(#id)");

        CachePrincipalLeakValidator.validate(enabledCache(), security, type, environment);

        assertSingleErrorContaining(DIAGNOSTIC_HALLMARK);
    }

    @Test
    void shouldEmitErrorWhenPrincipalTokenAppearsInDeleteSlot() {

        final SecurityConfig security = securityWithSlot(DELETE_BY_ID, "principal.tenantId == #id");

        CachePrincipalLeakValidator.validate(enabledCache(), security, type, environment);

        assertSingleErrorContaining(DIAGNOSTIC_HALLMARK);
    }

    @Test
    void shouldAcceptCachedWithRoleOnlySpel() {

        final SecurityConfig security = securityWithSlot(FIND_BY_ID, "hasRole('ADMIN')");

        CachePrincipalLeakValidator.validate(enabledCache(), security, type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptCachedWithRequestArgumentSpel() {

        final SecurityConfig security = securityWithSlot(FIND_BY_ID, "#body.tenantId == 42");

        CachePrincipalLeakValidator.validate(enabledCache(), security, type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptCachedWithNoPreAuthSpel() {

        CachePrincipalLeakValidator.validate(enabledCache(), SecurityConfig.bare(), type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptDisabledCacheRegardlessOfSpel() {

        final SecurityConfig security = securityWithSlot(FIND_BY_ID, "authentication.name == 'x'");

        CachePrincipalLeakValidator.validate(CachedConfig.disabled(), security, type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldAcceptIdentifiersThatMerelyContainTheTokenAsSubstring() {

        final SecurityConfig security = securityWithSlot(FIND_BY_ID, "#root.principalRoleName == 'editor'");

        CachePrincipalLeakValidator.validate(enabledCache(), security, type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    void shouldRefusePublicPolicyOnEntityWhoseRowsBelongToOneCaller() {

        final CachedConfig publicPolicy = cacheWith(HttpCachePolicy.PUBLIC);

        CachePrincipalLeakValidator.validateSharedScope(publicPolicy, true, type, environment);

        assertSingleErrorContaining("httpCacheControl = PUBLIC");
    }

    @Test
    void shouldAcceptPoliciesThatNeverLetSharedCacheKeepCallerRows() {

        CachePrincipalLeakValidator.validateSharedScope(cacheWith(HttpCachePolicy.AUTO), true, type, environment);
        CachePrincipalLeakValidator.validateSharedScope(cacheWith(HttpCachePolicy.PRIVATE), true, type, environment);
        CachePrincipalLeakValidator.validateSharedScope(cacheWith(HttpCachePolicy.NO_STORE), true, type, environment);
        CachePrincipalLeakValidator.validateSharedScope(cacheWith(HttpCachePolicy.PUBLIC), false, type, environment);

        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static CachedConfig cacheWith(final HttpCachePolicy policy) {

        return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(),
            new CachedBehaviour(true, true, policy));
    }

    private void assertSingleErrorContaining(final String fragment) {

        assertThat(environment.recorded().errors()).singleElement().asString().contains(fragment);
    }

    private static CachedConfig enabledCache() {

        return new CachedConfig(true, "", "", true, true, CacheOperationsConfig.all(), CachedBehaviour.defaults());
    }

    private static SecurityConfig securityWithSlot(final String slot, final String expression) {

        return new SecurityConfig(true, SecurityRoleMatrix.empty(), preAuthFor(slot, expression), false,
            CsrfMode.DISABLED, SecurityCorsConfig.inherit(), Collections.<String, RestrictedFieldConfig>emptyMap());
    }

    private static SecurityPreAuthConfig preAuthFor(final String slot, final String expression) {

        return switch (slot) {

            case FIND_BY_ID -> new SecurityPreAuthConfig(expression, "", "", "", "", "");
            case FIND_ALL -> new SecurityPreAuthConfig("", expression, "", "", "", "");
            case SAVE -> new SecurityPreAuthConfig("", "", expression, "", "", "");
            case UPDATE_BY_ID -> new SecurityPreAuthConfig("", "", "", expression, "", "");
            case PATCH_BY_ID -> new SecurityPreAuthConfig("", "", "", "", expression, "");
            case DELETE_BY_ID -> new SecurityPreAuthConfig("", "", "", "", "", expression);
            default -> throw new IllegalArgumentException("unknown slot: " + slot);
        };
    }
}
