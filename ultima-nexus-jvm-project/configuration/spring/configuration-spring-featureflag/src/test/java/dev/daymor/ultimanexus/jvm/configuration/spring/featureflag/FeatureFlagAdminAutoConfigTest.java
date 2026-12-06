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

package dev.daymor.ultimanexus.jvm.configuration.spring.featureflag;

import java.lang.reflect.Proxy;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webflux.autoconfigure.WebFluxAutoConfiguration;
import org.springframework.r2dbc.core.DatabaseClient;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagStore;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFlagStore;

import static org.assertj.core.api.Assertions.assertThat;

class FeatureFlagAdminAutoConfigTest {

    /** A fixture of the test. */
    private static final String ENABLED = "ultima-nexus.feature-flags.flags.new-checkout.enabled=true";

    /** A fixture of the test. */
    private static final String JDBC = "ultima-nexus.feature-flags.store.type=jdbc";

    /** A fixture of the test. */
    private static final String R2DBC = "ultima-nexus.feature-flags.store.type=r2dbc";

    /** A fixture of the test. */
    private static final String NO_SCHEMA = "ultima-nexus.feature-flags.store.initialize-schema=false";

    /** A fixture of the test. */
    private static final String ADMIN = "ultima-nexus.feature-flags.admin.enabled=true";

    /** A fixture of the test. */
    private final Map<String, Boolean> persisted = new HashMap<>();

    /** A fixture of the test. */
    private final FlagStore store = new FlagAdminControllerTest.MapStore(persisted);

    @Test
    void shouldNotRegisterTheAdminEndpointWhenItIsNotEnabled() {

        new WebApplicationContextRunner().withConfiguration(servlet())
            .withBean(FlagStore.class, () -> store)
            .withPropertyValues(ENABLED, JDBC)
            .run(context -> assertThat(context).doesNotHaveBean(FlagAdminController.class));
    }

    @Test
    void shouldRegisterTheServletAdminEndpointWhenEnabledWithStore() {

        new WebApplicationContextRunner().withConfiguration(servlet())
            .withBean(FlagStore.class, () -> store)
            .withPropertyValues(ENABLED, JDBC, ADMIN)
            .run(context -> assertThat(context).hasSingleBean(FlagAdminController.class));
    }

    @Test
    void shouldRegisterTheReactiveAdminEndpointWhenTheStoreIsSuppliedByTheApplication() {

        final ReactiveFlagStore reactive = new ReactiveFlagAdminControllerTest.MapStore(persisted);

        new ReactiveWebApplicationContextRunner().withConfiguration(reactive())
            .withBean(ReactiveFlagStore.class, () -> reactive)
            .withPropertyValues(ENABLED, R2DBC, ADMIN)
            .run(context -> assertThat(context).hasSingleBean(ReactiveFlagAdminController.class));
    }

    @Test
    void shouldRegisterTheReactiveAdminEndpointWhenTheStoreIsBuiltByTheAutoConfiguration() {

        new ReactiveWebApplicationContextRunner().withConfiguration(reactive())
            .withBean(DatabaseClient.class, FeatureFlagAdminAutoConfigTest::unusedClient)
            .withPropertyValues(ENABLED, R2DBC, NO_SCHEMA, ADMIN)
            .run(context -> assertThat(context).hasSingleBean(ReactiveFlagStore.class)
                .hasSingleBean(ReactiveFlagAdminController.class));
    }

    @Test
    void shouldNotRegisterTheReactiveAdminEndpointWhenItIsNotEnabled() {

        new ReactiveWebApplicationContextRunner().withConfiguration(reactive())
            .withBean(DatabaseClient.class, FeatureFlagAdminAutoConfigTest::unusedClient)
            .withPropertyValues(ENABLED, R2DBC, NO_SCHEMA)
            .run(context -> assertThat(context).doesNotHaveBean(ReactiveFlagAdminController.class));
    }

    private static AutoConfigurations servlet() {

        return AutoConfigurations.of(FeatureFlagStoreAutoConfig.class, FeatureFlagAdminAutoConfig.class,
            FeatureFlagAutoConfig.class);
    }

    private static AutoConfigurations reactive() {

        return AutoConfigurations.of(FeatureFlagStoreAutoConfig.class, FeatureFlagAdminAutoConfig.class,
            FeatureFlagAutoConfig.class, WebFluxAutoConfiguration.class);
    }

    private static DatabaseClient unusedClient() {

        return (DatabaseClient) Proxy.newProxyInstance(Thread.currentThread().getContextClassLoader(), new Class<?>[] {
            DatabaseClient.class
        }, (proxy, method, args) -> {

            throw new UnsupportedOperationException("No database in this test");
        });
    }
}
