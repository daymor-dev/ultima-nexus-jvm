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

package dev.daymor.ultimanexus.jvm.configuration.spring.cache;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cache.CacheManager;
import org.springframework.cache.concurrent.ConcurrentMapCacheManager;
import org.springframework.cache.transaction.TransactionAwareCacheManagerProxy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import dev.daymor.ultimanexus.jvm.application.contract.cache.CacheKeyGenerator;
import dev.daymor.ultimanexus.jvm.application.contract.cache.TenantContextAccessor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.CacheRegionResolver;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.EntityCacheKeyGenerator;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.cache.TenantAwareCacheKeyGenerator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Slice tests for {@link CacheAutoConfig} verifying bean
 * registration, back-off behaviour, and properties binding.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class CacheAutoConfigTest {

    /** Property literal disabling the framework cache layer. */
    private static final String CACHE_DISABLED = "ultima-nexus.cache.enabled=false";

    /** Property literal explicitly enabling the framework cache layer. */
    private static final String CACHE_ENABLED = "ultima-nexus.cache.enabled=true";

    /** Default TTL Spring Boot's binder produces from the {@code 10m} {@code @DefaultValue}. */
    private static final long DEFAULT_TTL_MINUTES = 10L;

    /** Default per-region size cap matching the {@code 10000} {@code @DefaultValue}. */
    private static final long DEFAULT_MAX_SIZE = 10_000L;

    /** Overridden default TTL value used in the explicit-properties case. */
    private static final long OVERRIDE_DEFAULT_TTL_MINUTES = 60L;

    /** Overridden default size cap value used in the explicit-properties case. */
    private static final long OVERRIDE_DEFAULT_MAX_SIZE = 500L;

    /** Per-region TTL value used in the explicit-properties case. */
    private static final long REGION_TTL_MINUTES = 30L;

    /** Per-region size cap value used in the explicit-properties case. */
    private static final long REGION_MAX_SIZE = 200L;

    /** Region name used in the explicit-properties case. */
    private static final String COMPANY_REGION = "company";

    /** Property literal disabling the transaction-aware wrap. */
    private static final String TX_AWARE_DISABLED = "ultima-nexus.cache.transaction-aware=false";

    /** Property literal enabling the tenant-aware key generator. */
    private static final String TENANT_ENABLED = "ultima-nexus.cache.tenant.enabled=true";

    /** Stable tenant identifier used in the tenant-aware slice assertion. */
    private static final String STUB_TENANT = "acme-corp";

    /**
     * Application-context runner with the auto-config under test
     * and a stub {@code CacheManager} supplying the bean
     * {@code @EnableCaching} on {@link CacheAutoConfig} demands.
     * Per-test overrides chain a different cache manager when
     * the test exercises the tx-aware wrap or back-off behaviour.
     */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withUserConfiguration(StubCacheManagerConfig.class)
            .withConfiguration(AutoConfigurations.of(CacheAutoConfig.class));

    @Test
    void shouldRegisterDefaultKeyGeneratorAndRegionResolverWhenEnabled() {

        runner.withPropertyValues(CACHE_ENABLED).run(context -> {

            assertThat(context).hasSingleBean(CacheKeyGenerator.class);
            assertThat(context).hasSingleBean(CacheRegionResolver.class);
            assertThat(context).hasSingleBean(CacheProperties.class);
            assertThat(context.getBean(CacheKeyGenerator.class)).isInstanceOf(EntityCacheKeyGenerator.class);
        });
    }

    @Test
    void shouldRegisterBeansWhenPropertyAbsent() {

        runner.run(context -> {

            assertThat(context).hasSingleBean(CacheKeyGenerator.class);
            assertThat(context).hasSingleBean(CacheRegionResolver.class);
        });
    }

    @Test
    void shouldBackOffWhenCacheDisabled() {

        runner.withPropertyValues(CACHE_DISABLED).run(context -> {

            assertThat(context).doesNotHaveBean(CacheKeyGenerator.class);
            assertThat(context).doesNotHaveBean(CacheRegionResolver.class);
            assertThat(context).doesNotHaveBean(CacheProperties.class);
        });
    }

    @Test
    void shouldBindCachePropertiesDefaultsWhenAbsent() {

        runner.run(context -> {

            final CacheProperties properties = context.getBean(CacheProperties.class);
            assertThat(properties.enabled()).isTrue();
            assertThat(properties.defaultTtl().toMinutes()).isEqualTo(DEFAULT_TTL_MINUTES);
            assertThat(properties.defaultMaxSize()).isEqualTo(DEFAULT_MAX_SIZE);
            assertThat(properties.regions()).isEmpty();
        });
    }

    @Test
    void shouldWrapEveryCacheManagerInTransactionAwareProxyByDefault() {

        runner.withUserConfiguration(StubCacheManagerConfig.class).run(context -> {

            final CacheManager manager = context.getBean(CacheManager.class);
            assertThat(manager).isInstanceOf(TransactionAwareCacheManagerProxy.class);
            assertThat(manager.getCache(COMPANY_REGION)).isNotNull();
        });
    }

    @Test
    void shouldNotWrapCacheManagerWhenTransactionAwarePropertyIsFalse() {

        runner.withUserConfiguration(StubCacheManagerConfig.class)
            .withPropertyValues(TX_AWARE_DISABLED)
            .run(context -> {

                final CacheManager manager = context.getBean(CacheManager.class);
                assertThat(manager).isInstanceOf(ConcurrentMapCacheManager.class);
                assertThat(manager).isNotInstanceOf(TransactionAwareCacheManagerProxy.class);
            });
    }

    @Test
    void shouldKeepEntityCacheKeyGeneratorWhenTenantPropertyOffEvenIfAccessorPresent() {

        runner.withUserConfiguration(StubTenantAccessorConfig.class).run(context -> {

            assertThat(context.getBean(CacheKeyGenerator.class)).isInstanceOf(EntityCacheKeyGenerator.class);
        });
    }

    @Test
    void shouldKeepEntityCacheKeyGeneratorWhenTenantPropertyOnButNoAccessorBean() {

        runner.withPropertyValues(TENANT_ENABLED).run(context -> {

            assertThat(context.getBean(CacheKeyGenerator.class)).isInstanceOf(EntityCacheKeyGenerator.class);
        });
    }

    @Test
    void shouldPromoteTenantAwareKeyGeneratorWhenTenantPropertyOnAndAccessorPresent() {

        runner.withUserConfiguration(StubTenantAccessorConfig.class).withPropertyValues(TENANT_ENABLED).run(context -> {

            assertThat(context.getBean(CacheKeyGenerator.class)).isInstanceOf(TenantAwareCacheKeyGenerator.class);
        });
    }

    @Test
    void shouldBindExplicitProperties() {

        runner
            .withPropertyValues("ultima-nexus.cache.default-ttl=1h", "ultima-nexus.cache.default-max-size=500",
                "ultima-nexus.cache.regions.company.ttl=30m", "ultima-nexus.cache.regions.company.max-size=200")
            .run(context -> {

                final CacheProperties properties = context.getBean(CacheProperties.class);
                assertThat(properties.defaultTtl().toMinutes()).isEqualTo(OVERRIDE_DEFAULT_TTL_MINUTES);
                assertThat(properties.defaultMaxSize()).isEqualTo(OVERRIDE_DEFAULT_MAX_SIZE);
                assertThat(properties.regions()).containsKey(COMPANY_REGION);
                assertThat(properties.regions().get(COMPANY_REGION).ttl().toMinutes()).isEqualTo(REGION_TTL_MINUTES);
                assertThat(properties.regions().get(COMPANY_REGION).maxSize()).isEqualTo(REGION_MAX_SIZE);
            });
    }

    /** Stub configuration contributing a plain {@link ConcurrentMapCacheManager} the post-processor will wrap. */
    @Configuration
    static class StubCacheManagerConfig {

        @Bean
        CacheManager stubCacheManager() {

            return new ConcurrentMapCacheManager(COMPANY_REGION);
        }
    }

    /** Stub configuration supplying a {@link TenantContextAccessor} for the tenant-aware slice tests. */
    @Configuration
    static class StubTenantAccessorConfig {

        @Bean
        TenantContextAccessor stubTenantContextAccessor() {

            return () -> Optional.of(STUB_TENANT);
        }
    }
}
