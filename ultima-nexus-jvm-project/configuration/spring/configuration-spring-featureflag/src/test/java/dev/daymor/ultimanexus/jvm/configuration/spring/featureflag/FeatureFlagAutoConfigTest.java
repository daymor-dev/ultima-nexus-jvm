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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.webflux.autoconfigure.WebFluxAutoConfiguration;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagContext;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagReason;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFeatureFlagPort;
import dev.daymor.ultimanexus.jvm.application.contract.ui.UiFlagEvaluatorHolder;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.TenantFlagContextFactory;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.featureflag.FeatureFlagInterceptor;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.featureflag.FeatureFlagWebMvcConfigurer;
import dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.featureflag.ReactiveFeatureFlagFilter;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration-style context tests for {@link FeatureFlagAutoConfig}.
 *
 * <p>
 * Uses {@link ApplicationContextRunner} rather than a full application
 * context: the wiring under test is the auto-configuration itself, and a
 * booted application would prove nothing extra while costing a context
 * per case.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FeatureFlagAutoConfigTest {

    /** The flag under test. */
    private static final String FLAG = "new-checkout";

    /** The property prefix rules are declared under. */
    private static final String FLAG_PREFIX = "ultima-nexus.feature-flags.flags." + FLAG;

    /** The property suffix switching a rule on. */
    private static final String ENABLED_SUFFIX = ".enabled=true";

    /** A flag name no rule defines. */
    private static final String UNDEFINED_FLAG = "absent";

    /** The runner the auto-configuration is exercised through. */
    private final ApplicationContextRunner runner
        = new ApplicationContextRunner().withConfiguration(AutoConfigurations.of(FeatureFlagAutoConfig.class));

    @Test
    void shouldRegisterTheConfigurationBackedPortByDefault() {

        runner.run(context -> {

            assertThat(context).hasSingleBean(FeatureFlagPort.class);
            assertThat(context).hasSingleBean(ReactiveFeatureFlagPort.class);
            assertThat(context).hasSingleBean(TenantFlagContextFactory.class);
        });
    }

    @Test
    void shouldBackOffEntirelyWhenDisabled() {

        runner.withPropertyValues("ultima-nexus.feature-flags.enabled=false")
            .run(context -> assertThat(context).doesNotHaveBean(FeatureFlagPort.class));
    }

    @Test
    void shouldEvaluateTheConfiguredRule() {

        runner.withPropertyValues(FLAG_PREFIX + ENABLED_SUFFIX)
            .run(context -> assertThat(context.getBean(FeatureFlagPort.class).isEnabled(FLAG)).isTrue());
    }

    @Test
    void shouldConfineTheFlagToItsConfiguredTenants() {

        runner.withPropertyValues(FLAG_PREFIX + ENABLED_SUFFIX, FLAG_PREFIX + ".tenants=acme").run(context -> {

            final FeatureFlagPort flags = context.getBean(FeatureFlagPort.class);

            assertThat(flags.isEnabled(FLAG, FlagContext.forTenant("acme"))).isTrue();
            assertThat(flags.isEnabled(FLAG, FlagContext.forTenant("globex"))).isFalse();
        });
    }

    @Test
    void shouldApplyTheConfiguredRolloutPercentage() {

        runner.withPropertyValues(FLAG_PREFIX + ENABLED_SUFFIX, FLAG_PREFIX + ".rollout-percentage=0")
            .run(context -> assertThat(
                context.getBean(FeatureFlagPort.class).isEnabled(FLAG, FlagContext.forKey("user-1"))).isFalse());
    }

    @Test
    void shouldCloseAnUndefinedFlagByDefault() {

        runner.run(context -> assertThat(
            context.getBean(FeatureFlagPort.class).evaluate(UNDEFINED_FLAG, FlagContext.EMPTY).reason())
            .isEqualTo(FlagReason.NOT_FOUND));
    }

    @Test
    void shouldHonourTheConfiguredDefaultForAnUndefinedFlag() {

        runner.withPropertyValues("ultima-nexus.feature-flags.default-when-undefined=true")
            .run(context -> assertThat(
                context.getBean(FeatureFlagPort.class).isEnabled(UNDEFINED_FLAG, FlagContext.EMPTY)).isTrue());
    }

    @Test
    void shouldRegisterTheServletGateInWebApplication() {

        new WebApplicationContextRunner().withConfiguration(AutoConfigurations.of(FeatureFlagAutoConfig.class))
            .run(context -> {

                assertThat(context).hasSingleBean(FeatureFlagInterceptor.class);
                assertThat(context).hasSingleBean(FeatureFlagWebMvcConfigurer.class);
            });
    }

    @Test
    void shouldNotRegisterTheServletGateOutsideWebApplication() {

        runner.run(context -> assertThat(context).doesNotHaveBean(FeatureFlagInterceptor.class));
    }

    @Test
    void shouldRegisterTheReactiveGateInReactiveApplication() {

        new ReactiveWebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(FeatureFlagAutoConfig.class, WebFluxAutoConfiguration.class))
            .run(context -> assertThat(context).hasSingleBean(ReactiveFeatureFlagFilter.class));
    }

    @Test
    void shouldNotRegisterTheReactiveGateOutsideReactiveApplication() {

        runner.run(context -> assertThat(context).doesNotHaveBean(ReactiveFeatureFlagFilter.class));
    }

    @Test
    void shouldNotRegisterTheServletGateInReactiveApplication() {

        new ReactiveWebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(FeatureFlagAutoConfig.class, WebFluxAutoConfiguration.class))
            .run(context -> assertThat(context).doesNotHaveBean(FeatureFlagInterceptor.class));
    }

    @Test
    void shouldPublishTheEvaluationTheFrontendsRead() {

        runner.withPropertyValues(FLAG_PREFIX + ENABLED_SUFFIX).run(context -> {

            assertThat(context).hasSingleBean(UiFlagEvaluatorHolder.class);
            assertThat(UiFlagEvaluatorHolder.current()).accepts(FLAG).rejects(UNDEFINED_FLAG);
        });
    }

    @Test
    void shouldBuildTenantLessSubjectWhenTenancyIsAbsent() {

        runner.run(context -> assertThat(context.getBean(TenantFlagContextFactory.class).current())
            .isEqualTo(FlagContext.EMPTY));
    }
}
