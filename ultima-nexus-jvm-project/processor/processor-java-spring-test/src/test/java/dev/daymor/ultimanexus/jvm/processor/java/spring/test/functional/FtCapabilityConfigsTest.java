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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.caching.CacheControlSpec;
import dev.daymor.ultimanexus.jvm.processor.common.openapi.ApiSecurityResolver;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceAnnotation;
import dev.daymor.ultimanexus.jvm.processor.common.testing.FakeSourceType;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that an entity is told whether the application it belongs to declares {@code @ApiSecurity}, which is what
 * decides whether its operations carry a security requirement in the OpenAPI document.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FtCapabilityConfigsTest {

    /** The application class. */
    private static final String APPLICATION = "com.example.Application";

    /** The entity declared inside it. */
    private static final String INNER_ENTITY = "com.example.Application.Widget";

    /** The cache annotation. */
    private static final String CACHED = "dev.daymor.ultimanexus.jvm.annotation.Cached";

    /** The ownership annotation. */
    private static final String OWNED_BY = "dev.daymor.ultimanexus.jvm.annotation.OwnedBy";

    /** The tenant-scope annotation. */
    private static final String TENANT_SCOPED = "dev.daymor.ultimanexus.jvm.annotation.TenantScoped";

    /** The attribute toggling the service tier of the cache. */
    private static final String SERVICE = "service";

    /** The value switching a cache tier off. */
    private static final String OFF = "OFF";

    /** The attribute naming the schemes. */
    private static final String SCHEMES = "schemes";

    /** The scheme the declaration names. */
    private static final String BEARER = "BEARER_JWT";

    private static FakeSourceType type(final String name) {

        return FakeSourceType.of(name, SourceShape.RECORD, List.of("name"), List.of());
    }

    @Test
    @DisplayName("Should find the declaration on the application an entity is nested in")
    void shouldFindTheDeclarationOnTheEnclosingApplication() {

        // Arrange
        final FakeSourceType entity = type(INNER_ENTITY);
        type(APPLICATION)
            .withAnnotation(
                FakeSourceAnnotation.of(ApiSecurityResolver.API_SECURITY_FQN).with(SCHEMES, List.of(BEARER)))
            .withNestedType(entity);

        // Act / Assert
        assertThat(FtCapabilityConfigs.apiSecurityDeclared(entity)).isTrue();
    }

    @Test
    @DisplayName("Should find the declaration on the entity itself")
    void shouldFindTheDeclarationOnTheEntity() {

        final FakeSourceType entity = type(INNER_ENTITY).withAnnotation(
            FakeSourceAnnotation.of(ApiSecurityResolver.API_SECURITY_FQN).with(SCHEMES, List.of(BEARER)));

        assertThat(FtCapabilityConfigs.apiSecurityDeclared(entity)).isTrue();
    }

    @Test
    @DisplayName("Should find no declaration for a nested entity whose application declares none")
    void shouldFindNoDeclarationWhenTheApplicationDeclaresNone() {

        final FakeSourceType entity = type(INNER_ENTITY);
        type(APPLICATION).withNestedType(entity);

        assertThat(FtCapabilityConfigs.apiSecurityDeclared(entity)).isFalse();
    }

    @Test
    @DisplayName("Should find no declaration for a top-level entity, which no application hands one down to")
    void shouldFindNoDeclarationForTopLevelEntity() {

        assertThat(FtCapabilityConfigs.apiSecurityDeclared(type("com.example.Widget"))).isFalse();
    }

    @Test
    @DisplayName("Should assert the header of a reactive entity that keeps only the HTTP half of @Cached")
    void shouldAssertTheHeaderWhenTheReactiveEntityDisablesTheServiceTier() {

        final FakeSourceType entity = type(INNER_ENTITY).withAnnotation(headerOnlyCached());

        final CacheControlSpec reactive = FtCapabilityConfigs.cacheControl(entity, true);

        assertThat(reactive.enabled()).isTrue();
        assertThat(reactive.scope()).isEqualTo(CacheControlSpec.SCOPE_PUBLIC);
        assertThat(FtCapabilityConfigs.cacheControl(entity, false).enabled())
            .as("a blocking entity emits the header only through its service tier")
            .isFalse();
    }

    @Test
    @DisplayName("Should expect a private header when the rows of the entity belong to a caller")
    void shouldExpectPrivateHeaderWhenRowsBelongToOneCaller() {

        final FakeSourceType entity = type(INNER_ENTITY).withAnnotation(headerOnlyCached()).withAnnotation(ownedBy());

        assertThat(FtCapabilityConfigs.cacheControl(entity, true).scope()).isEqualTo(CacheControlSpec.SCOPE_PRIVATE);
    }

    @Test
    @DisplayName("Should expect the private header of a blocking entity whose rows belong to a caller")
    void shouldExpectPrivateHeaderOnBlockingStackWhenRowsBelongToOneCaller() {

        final FakeSourceType entity = type(INNER_ENTITY).withAnnotation(headerOnlyCached()).withAnnotation(ownedBy());

        final CacheControlSpec blocking = FtCapabilityConfigs.cacheControl(entity, false);

        assertThat(blocking.enabled()).as("the service tier is never generated for owned rows").isTrue();
        assertThat(blocking.scope()).isEqualTo(CacheControlSpec.SCOPE_PRIVATE);
    }

    @Test
    @DisplayName("Should expect the private header of a blocking entity whose rows are confined to a tenant")
    void shouldExpectPrivateHeaderOnBlockingStackWhenRowsAreConfinedToTheTenant() {

        final FakeSourceType entity = type(INNER_ENTITY).withAnnotation(serviceOffCached())
            .withAnnotation(FakeSourceAnnotation.of(TENANT_SCOPED));

        final CacheControlSpec blocking = FtCapabilityConfigs.cacheControl(entity, false);

        assertThat(blocking.enabled()).as("the service tier is never generated for tenant-scoped rows").isTrue();
        assertThat(blocking.scope()).isEqualTo(CacheControlSpec.SCOPE_PRIVATE);
    }

    private static FakeSourceAnnotation serviceOffCached() {

        return FakeSourceAnnotation.of(CACHED).with(SERVICE, OFF);
    }

    private static FakeSourceAnnotation ownedBy() {

        return FakeSourceAnnotation.of(OWNED_BY).with("value", "owner");
    }

    private static FakeSourceAnnotation headerOnlyCached() {

        return FakeSourceAnnotation.of(CACHED).with(SERVICE, OFF).with("jpa", OFF);
    }
}
