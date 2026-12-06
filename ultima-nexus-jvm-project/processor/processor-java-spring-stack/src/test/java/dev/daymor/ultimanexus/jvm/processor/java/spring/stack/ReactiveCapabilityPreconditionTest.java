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

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheOperationsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedBehaviour;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.OwnershipConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link ReactiveCapabilityPrecondition} verifying that a
 * reactive entity is refused the capabilities only the blocking stack
 * implements, and that the check stays inert everywhere else.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class ReactiveCapabilityPreconditionTest {

    /** Qualified name of the declaration under test. */
    private static final String SUBJECT_FQN = "com.example.Subject";

    /** Fragment of the message the cache rejection carries. */
    private static final String CACHE_MESSAGE = "@Cached cannot be applied to a reactive entity";

    /** Fragment of the message the observation rejection carries. */
    private static final String OBSERVED_MESSAGE = "@Observed cannot be applied to a reactive entity";

    /** The opening words of the per-field authorization rejection. */
    private static final String FIELD_ACCESS_MESSAGE
        = "@Secured(fieldAccess = true) cannot be applied to a reactive entity";

    @Test
    @DisplayName("Should reject @Cached on a reactive entity")
    void shouldRejectCachedWhenEntityIsReactive() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported
            = ReactiveCapabilityPrecondition.check(reactivePlan(), capabilities(cached()), subject(), environment);

        // Assert
        assertThat(supported).as("a cached reactive entity is refused").isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(CACHE_MESSAGE);
    }

    @Test
    @DisplayName("Should name the switch that keeps only the HTTP half of @Cached")
    void shouldNameTheHeaderOnlySwitchWhenCachedIsRefusedOnReactiveEntity() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        ReactiveCapabilityPrecondition.check(reactivePlan(), capabilities(cached()), subject(), environment);

        // Assert
        assertThat(environment.recorded().errors()).singleElement()
            .asString()
            .contains("service = CacheTier.OFF")
            .contains("Cache-Control");
    }

    @Test
    @DisplayName("Should accept @Cached on a reactive entity when only the HTTP header is asked for")
    void shouldAcceptCachedWhenTheServiceTierIsOffOnReactiveEntity() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final CachedConfig headerOnly
            = new CachedConfig(true, "30m", "", false, false, CacheOperationsConfig.none(), CachedBehaviour.disabled());

        // Act
        final boolean supported
            = ReactiveCapabilityPrecondition.check(reactivePlan(), capabilities(headerOnly), subject(), environment);

        // Assert
        assertThat(supported).as("the response header needs no stored value").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should reject @Observed on a reactive entity")
    void shouldRejectObservedWhenEntityIsReactive() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final ReactiveCapabilityPrecondition.BlockingOnlyCapabilities declared
            = new ReactiveCapabilityPrecondition.BlockingOnlyCapabilities(CachedConfig.disabled(), observed(),
                SecurityConfig.disabled(), OwnershipConfig.none(), false);

        // Act
        final boolean supported
            = ReactiveCapabilityPrecondition.check(reactivePlan(), declared, subject(), environment);

        // Assert
        assertThat(supported).as("an observed reactive entity is refused").isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(OBSERVED_MESSAGE);
    }

    @Test
    @DisplayName("Should report every unsupported capability rather than only the first")
    void shouldReportEveryUnsupportedCapabilityWhenSeveralAreDeclared() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = ReactiveCapabilityPrecondition.check(reactivePlan(), capabilitiesObserved(cached()),
            subject(), environment);

        // Assert
        assertThat(supported).as("the entity is refused").isFalse();
        assertThat(environment.recorded().errors()).hasSize(2);
    }

    @Test
    @DisplayName("Should stay inert for a blocking entity declaring both capabilities")
    void shouldStayInertWhenEntityIsBlocking() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = ReactiveCapabilityPrecondition.check(blockingPlan(), capabilitiesObserved(cached()),
            subject(), environment);

        // Assert
        assertThat(supported).as("the blocking stack implements both").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should accept a reactive entity declaring neither capability")
    void shouldAcceptReactiveEntityWhenNeitherCapabilityIsDeclared() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();

        // Act
        final boolean supported = ReactiveCapabilityPrecondition.check(reactivePlan(),
            capabilities(CachedConfig.disabled()), subject(), environment);

        // Assert
        assertThat(supported).as("nothing unsupported was declared").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should reject @Secured(fieldAccess = true) on a reactive entity")
    void shouldRejectFieldAccessWhenEntityIsReactive() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final ReactiveCapabilityPrecondition.BlockingOnlyCapabilities declared
            = new ReactiveCapabilityPrecondition.BlockingOnlyCapabilities(CachedConfig.disabled(),
                ObservedConfig.disabled(), fieldRestricted(), OwnershipConfig.none(), false);

        // Act
        final boolean supported
            = ReactiveCapabilityPrecondition.check(reactivePlan(), declared, subject(), environment);

        // Assert
        assertThat(supported).as("a field-restricted reactive entity is refused").isFalse();
        assertThat(environment.recorded().errors()).singleElement().asString().contains(FIELD_ACCESS_MESSAGE);
    }

    @Test
    @DisplayName("Should accept entity-wide @Secured roles on a reactive entity")
    void shouldAcceptEntityWideRolesWhenEntityIsReactive() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final ReactiveCapabilityPrecondition.BlockingOnlyCapabilities declared
            = new ReactiveCapabilityPrecondition.BlockingOnlyCapabilities(CachedConfig.disabled(),
                ObservedConfig.disabled(), SecurityConfig.bare(), OwnershipConfig.none(), false);

        // Act
        final boolean supported
            = ReactiveCapabilityPrecondition.check(reactivePlan(), declared, subject(), environment);

        // Assert
        assertThat(supported).as("the reactive filter chain enforces entity-wide roles").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    @Test
    @DisplayName("Should stay inert for a blocking entity declaring field access")
    void shouldAcceptFieldAccessWhenEntityIsBlocking() {

        // Arrange
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final ReactiveCapabilityPrecondition.BlockingOnlyCapabilities declared
            = new ReactiveCapabilityPrecondition.BlockingOnlyCapabilities(CachedConfig.disabled(),
                ObservedConfig.disabled(), fieldRestricted(), OwnershipConfig.none(), false);

        // Act
        final boolean supported
            = ReactiveCapabilityPrecondition.check(blockingPlan(), declared, subject(), environment);

        // Assert
        assertThat(supported).as("the blocking stack serializes the DTO that carries the restriction").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }

    private static SecurityConfig fieldRestricted() {

        final SecurityConfig bare = SecurityConfig.bare();
        return new SecurityConfig(bare.enabled(), bare.roleMatrix(), bare.preAuth(), true, bare.csrfMode(), bare.cors(),
            bare.restrictedFields());
    }

    private static ReactiveCapabilityPrecondition.BlockingOnlyCapabilities capabilities(final CachedConfig cached) {

        return new ReactiveCapabilityPrecondition.BlockingOnlyCapabilities(cached, ObservedConfig.disabled(),
            SecurityConfig.disabled(), OwnershipConfig.none(), false);
    }

    private static
        ReactiveCapabilityPrecondition.BlockingOnlyCapabilities capabilitiesObserved(final CachedConfig cached) {

        return new ReactiveCapabilityPrecondition.BlockingOnlyCapabilities(cached, observed(),
            SecurityConfig.disabled(), OwnershipConfig.none(), false);
    }

    private static FakeSourceType subject() {

        return FakeSourceType.of(SUBJECT_FQN, SourceShape.RECORD, List.of(), List.of());
    }

    private static AdapterPlan reactivePlan() {

        return planOf(Set.of(InputAdapterKind.REACTIVE_REST), Set.of(OutputAdapterKind.R2DBC));
    }

    private static AdapterPlan blockingPlan() {

        return planOf(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA));
    }

    private static AdapterPlan planOf(final Set<InputAdapterKind> inputs, final Set<OutputAdapterKind> outputs) {

        return new AdapterPlan(inputs, outputs, EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null,
            null);
    }

    private static CachedConfig cached() {

        return new CachedConfig(true, "", "", false, true, CacheOperationsConfig.all(), CachedBehaviour.disabled());
    }

    private static ObservedConfig observed() {

        return new ObservedConfig(true, "", Set.of());
    }

    @Test
    @DisplayName("Should accept a reactive entity that declares no blocking-only capability")
    void shouldAcceptReactiveEntityWithoutBlockingOnlyCapabilities() {

        // Arrange — @RateLimit used to be refused here, because the only enforcement was a servlet
        // HandlerInterceptor. A WebFilter now enforces the same policy on the reactive stack, so the
        // capability is real on both and the refusal would be wrong.
        final FakeSourceEnvironment environment = new FakeSourceEnvironment();
        final ReactiveCapabilityPrecondition.BlockingOnlyCapabilities declared
            = new ReactiveCapabilityPrecondition.BlockingOnlyCapabilities(CachedConfig.disabled(),
                ObservedConfig.disabled(), SecurityConfig.disabled(), OwnershipConfig.none(), false);

        // Act
        final boolean supported
            = ReactiveCapabilityPrecondition.check(reactivePlan(), declared, subject(), environment);

        // Assert
        assertThat(supported).as("a reactive entity declaring nothing blocking-only is accepted").isTrue();
        assertThat(environment.recorded().errors()).isEmpty();
    }
}
