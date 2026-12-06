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

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoTypology;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedBehaviour;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveReadCache}: the {@code readCachePolicy()} a generated reactive controller declares
 * for an entity carrying {@code @Cached}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveReadCacheTest {

    /** The override of an entity whose replies are private to the caller, for the 30 minute TTL used below. */
    private static final String PRIVATE_POLICY = "return ReadCachePolicy.privateTo(1800L);";

    /** Persistence flags of an entity whose rows belong to nobody in particular. */
    private static final PersistenceFlags NOT_OWNED = PersistenceFlags.NONE;

    @Test
    void shouldDeclareNoReadCachePolicyWhenTheEntityIsNotCached() {

        assertThat(generateUncached()).doesNotContain("readCachePolicy").doesNotContain("ReadCachePolicy");
    }

    @Test
    void shouldDeclareSharedPolicyWhenUnsecuredEntityIsCachedWithTheDefaultPolicy() {

        final String code = collapseWhitespace(generate(HttpCachePolicy.AUTO, SecurityConfig.disabled(), NOT_OWNED));

        assertThat(code).contains("public ReadCachePolicy readCachePolicy() { return ReadCachePolicy.shared(1800L); }");
    }

    @Test
    void shouldDeclarePrivatePolicyWhenSecuredEntityIsCachedWithTheDefaultPolicy() {

        final String code = collapseWhitespace(generate(HttpCachePolicy.AUTO, SecurityConfig.bare(), NOT_OWNED));

        assertThat(code).contains(PRIVATE_POLICY);
    }

    @Test
    void shouldDeclarePrivatePolicyWhenRowsBelongToOneCallerSoNoSharedCacheServesThemToAnother() {

        final PersistenceFlags owned = PersistenceFlags.withOwnership(false, false, false,
            new OwnershipConfig(true, "owner", List.of(), true, "", ""));

        final String code = collapseWhitespace(generate(HttpCachePolicy.AUTO, SecurityConfig.disabled(), owned));

        assertThat(code).contains(PRIVATE_POLICY).doesNotContain("shared(");
    }

    @Test
    void shouldDeclareNoStoreWhenTheEntityAsksForIt() {

        final String code
            = collapseWhitespace(generate(HttpCachePolicy.NO_STORE, SecurityConfig.disabled(), NOT_OWNED));

        assertThat(code).contains("return ReadCachePolicy.noStore();");
    }

    @Test
    void shouldHonourExplicitPrivatePolicyOnUnsecuredEntity() {

        final String code = collapseWhitespace(generate(HttpCachePolicy.PRIVATE, SecurityConfig.disabled(), NOT_OWNED));

        assertThat(code).contains(PRIVATE_POLICY);
    }

    private static String generateUncached() {

        return new ReactiveControllerClassGenerator(
            ReactiveControllerFixtures.metadata(DtoTypology.SAME, DtoContext.DEFAULT, RateLimitConfig.disabled()),
            ReactiveControllerFixtures.PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString();
    }

    // JavaPoet wraps a long signature at an arbitrary column, so the code is compared on one line.
    private static String collapseWhitespace(final String code) {

        return code.replaceAll("\\s+", " ");
    }

    // The reactive stack has no service tier, so the entity declares the header alone: service and operations off.
    private static
        String generate(final HttpCachePolicy policy, final SecurityConfig security, final PersistenceFlags flags) {

        final CachedConfig cached = new CachedConfig(true, "30m", "", false, false, CacheOperationsConfig.none(),
            new CachedBehaviour(true, true, policy));
        final DtoContext context = new DtoContext(DtoConfig.DEFAULT, DtoNamingConfig.DEFAULT, security,
            ObservedConfig.disabled(), LoggedConfig.disabled(), cached, EventsConfig.disabled());
        final EntityMetadata entity
            = ReactiveControllerFixtures.metadata(DtoTypology.SAME, context, RateLimitConfig.disabled(), flags);

        return new ReactiveControllerClassGenerator(entity, ReactiveControllerFixtures.PROCESSOR_NAME,
            new ReactiveControllerClassGenerator.ReadSurfaces(true, false, false)).generate().toString();
    }
}
