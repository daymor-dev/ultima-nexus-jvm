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

package dev.daymor.ultimanexus.jvm.processor.common.resolve;

import java.util.List;

import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.HttpCachePolicy;
import dev.daymor.ultimanexus.jvm.annotation.LogLevel;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyDirective;
import dev.daymor.ultimanexus.jvm.processor.common.persistence.PersistencePolicyReader;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitConfig;
import dev.daymor.ultimanexus.jvm.processor.common.ratelimit.RateLimitResolver;
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceDirective;
import dev.daymor.ultimanexus.jvm.processor.common.resilience.ResilienceReader;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for the directive readers consuming a language-neutral
 * declaration.
 *
 * <p>
 * Each case asserts both the absent-annotation default and a written
 * configuration, because the disabled default is what most entities actually
 * resolve to and a regression there is silent.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class NeutralDirectiveResolverTest {

    /** The declaring type used across the cases. */
    private static final String OWNER = "com.example.Voucher";

    /** The single state component the fake type declares. */
    private static final String CODE = "code";

    /** The cache annotation's fully qualified name. */
    private static final String CACHED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Cached";

    /** The nested per-operation cache annotation's fully qualified name. */
    private static final String CACHE_OPERATIONS_FQN = "dev.daymor.ultimanexus.jvm.annotation.CacheOperations";

    /** The logging annotation's fully qualified name. */
    private static final String LOGGED_FQN = "dev.daymor.ultimanexus.jvm.annotation.Logged";

    /** The resilience annotation's fully qualified name. */
    private static final String RESILIENCE_FQN = "dev.daymor.ultimanexus.jvm.annotation.Resilience";

    /** The persistence-policy annotation's fully qualified name. */
    private static final String PERSISTENCE_POLICY_FQN = "dev.daymor.ultimanexus.jvm.annotation.PersistencePolicy";

    /** A representative cache TTL. */
    private static final String TTL = "PT5M";

    /** A representative rate limit. */
    private static final String LIMIT = "100/1m";

    /** The default on-exceed behaviour a rate limit falls back to. */
    private static final String REJECT = "REJECT";

    /** A representative resilience policy name. */
    private static final String POLICY = "voucherPolicy";

    /** The nested per-operation cache attribute name. */
    private static final String OPERATIONS_ATTR = "operations";

    /** The single-valued attribute name shared by several annotations. */
    private static final String VALUE_ATTR = "value";

    /** A representative rate-limit tier. */
    private static final String FREE_TIER = "free";

    /** A representative burst allowance. */
    private static final int BURST = 10;

    private static FakeSourceType typeCarrying(final FakeSourceAnnotation... annotations) {

        FakeSourceType type = FakeSourceType.of(OWNER, SourceShape.RECORD, List.of(CODE), List.of());

        for (final FakeSourceAnnotation annotation: annotations) {

            type = type.withAnnotation(annotation);
        }
        return type;
    }

    @Test
    void shouldResolveCacheDisabledWhenAnnotationAbsent() {

        final CachedConfig config = CachedConfigResolver.resolve(typeCarrying());

        assertThat(config.enabled()).isFalse();
    }

    @Test
    void shouldDefaultCacheTiersToOnWhenAttributesUnset() {

        final CachedConfig config = CachedConfigResolver.resolve(typeCarrying(FakeSourceAnnotation.of(CACHED_FQN)));

        assertThat(config.enabled()).isTrue();
        assertThat(config.jpaEnabled()).isTrue();
        assertThat(config.serviceEnabled()).isTrue();
        assertThat(config.behaviour().httpCachePolicy()).isEqualTo(HttpCachePolicy.AUTO);
        assertThat(config.operations().findById()).isTrue();
    }

    @Test
    void shouldReadCacheTtlAndTiersWhenWritten() {

        final FakeSourceAnnotation cached = FakeSourceAnnotation.of(CACHED_FQN)
            .with("ttl", TTL)
            .with("jpa", "OFF")
            .with("httpCacheControl", "NO_STORE");

        final CachedConfig config = CachedConfigResolver.resolve(typeCarrying(cached));

        assertThat(config.ttl()).isEqualTo(TTL);
        assertThat(config.jpaEnabled()).isFalse();
        assertThat(config.serviceEnabled()).isTrue();
        assertThat(config.behaviour().httpCachePolicy()).isEqualTo(HttpCachePolicy.NO_STORE);
    }

    @Test
    void shouldReadNestedCacheOperationsWhenWritten() {

        final FakeSourceAnnotation operations
            = FakeSourceAnnotation.of(CACHE_OPERATIONS_FQN).with("findAll", "OFF").with("count", "OFF");
        final FakeSourceAnnotation cached = FakeSourceAnnotation.of(CACHED_FQN).with(OPERATIONS_ATTR, operations);

        final CachedConfig config = CachedConfigResolver.resolve(typeCarrying(cached));

        assertThat(config.operations().findAll()).isFalse();
        assertThat(config.operations().count()).isFalse();
        assertThat(config.operations().findById()).isTrue();
    }

    @Test
    void shouldResolveLoggingDisabledWhenAnnotationAbsent() {

        final LoggedConfig config = LoggedConfigResolver.resolve(typeCarrying());

        assertThat(config.enabled()).isFalse();
    }

    @Test
    void shouldReportUnsetLoggingAttributesWhenNothingWritten() {

        final LoggedConfig config = LoggedConfigResolver.resolve(typeCarrying(FakeSourceAnnotation.of(LOGGED_FQN)));

        assertThat(config.enabled()).isTrue();
        assertThat(config.level()).isEqualTo(LogLevel.DEBUG);
        assertThat(config.attributes().levelSet()).isFalse();
        assertThat(config.attributes().entry()).isTrue();
        assertThat(config.operationsSet()).isFalse();
    }

    @Test
    void shouldMapLoggedOperationsToGeneratedMethodNames() {

        final FakeSourceAnnotation logged = FakeSourceAnnotation.of(LOGGED_FQN)
            .with("level", "INFO")
            .with(OPERATIONS_ATTR, List.of("SAVE", "FIND_BY_ID", "PATCH_BY_ID"));

        final LoggedConfig config = LoggedConfigResolver.resolve(typeCarrying(logged));

        assertThat(config.level()).isEqualTo(LogLevel.INFO);
        assertThat(config.attributes().levelSet()).isTrue();
        assertThat(config.operationsSet()).isTrue();
        assertThat(config.operations()).containsExactly("save", "findById", "applyPatchById");
    }

    @Test
    void shouldResolveRateLimitDisabledWhenAnnotationAbsent() {

        final RateLimitConfig config = RateLimitResolver.resolve(typeCarrying());

        assertThat(config.enabled()).isFalse();
    }

    @Test
    void shouldResolveRateLimitDisabledWhenLimitBlank() {

        final FakeSourceAnnotation limited
            = FakeSourceAnnotation.of(RateLimitResolver.RATE_LIMIT_FQN).with(VALUE_ATTR, "   ");

        final RateLimitConfig config = RateLimitResolver.resolve(typeCarrying(limited));

        assertThat(config.enabled()).isFalse();
    }

    @Test
    void shouldReadRateLimitTiersAndBurstWhenWritten() {

        final FakeSourceAnnotation limited = FakeSourceAnnotation.of(RateLimitResolver.RATE_LIMIT_FQN)
            .with(VALUE_ATTR, LIMIT)
            .with("keyBy", "IP")
            .with("tier", List.of(FREE_TIER, "pro"))
            .with("burst", BURST);

        final RateLimitConfig config = RateLimitResolver.resolve(typeCarrying(limited));

        assertThat(config.enabled()).isTrue();
        assertThat(config.limit()).isEqualTo(LIMIT);
        assertThat(config.keyBy()).isEqualTo("IP");
        assertThat(config.tiers()).containsExactly(FREE_TIER, "pro");
        assertThat(config.burst()).isEqualTo(BURST);
        assertThat(config.onExceed()).isEqualTo(REJECT);
    }

    @Test
    void shouldResolveResilienceAbsentWhenAnnotationAbsent() {

        final ResilienceDirective directive = ResilienceReader.resolve(typeCarrying());

        assertThat(directive.present()).isFalse();
    }

    @Test
    void shouldReadResiliencePolicyWhenWritten() {

        final FakeSourceAnnotation resilience = FakeSourceAnnotation.of(RESILIENCE_FQN).with("policy", POLICY);

        final ResilienceDirective directive = ResilienceReader.resolve(typeCarrying(resilience));

        assertThat(directive.present()).isTrue();
        assertThat(directive.policyName()).isEqualTo(POLICY);
    }

    @Test
    void shouldResolvePersistencePolicyAbsentWhenAnnotationAbsent() {

        final PersistencePolicyDirective directive = PersistencePolicyReader.resolve(typeCarrying());

        assertThat(directive.present()).isFalse();
    }

    @Test
    void shouldReadPersistencePolicyFlagsWhenWritten() {

        final FakeSourceAnnotation policy = FakeSourceAnnotation.of(PERSISTENCE_POLICY_FQN)
            .with("retry", POLICY)
            .with("readReplica", true)
            .with("portMetrics", true);

        final PersistencePolicyDirective directive = PersistencePolicyReader.resolve(typeCarrying(policy));

        assertThat(directive.present()).isTrue();
        assertThat(directive.policyName()).isEqualTo(POLICY);
        assertThat(directive.readReplica()).isTrue();
        assertThat(directive.portMetrics()).isTrue();
    }

    @Test
    void shouldDefaultRateLimitKeyByAndOnExceedWhenOnlyLimitSet() {

        // Arrange
        final FakeSourceAnnotation limited
            = FakeSourceAnnotation.of(RateLimitResolver.RATE_LIMIT_FQN).with(VALUE_ATTR, LIMIT);

        // Act
        final RateLimitConfig config = RateLimitResolver.resolve(typeCarrying(limited));

        // Assert
        assertThat(config.enabled()).isTrue();
        assertThat(config.limit()).isEqualTo(LIMIT);
        assertThat(config.keyBy()).isEqualTo("USER");
        assertThat(config.onExceed()).isEqualTo(REJECT);
        assertThat(config.burst()).isZero();
        assertThat(config.tiers()).isEmpty();
    }
}
