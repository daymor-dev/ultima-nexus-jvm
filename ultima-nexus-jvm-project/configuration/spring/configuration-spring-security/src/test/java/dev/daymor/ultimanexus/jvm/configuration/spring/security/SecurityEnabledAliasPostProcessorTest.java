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

package dev.daymor.ultimanexus.jvm.configuration.spring.security;

import java.util.Map;

import org.apache.commons.logging.Log;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.context.properties.source.ConfigurationPropertySources;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link SecurityEnabledAliasPostProcessor}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class SecurityEnabledAliasPostProcessorTest {

    /** The literal {@code false}. */
    private static final String FALSE = "false";

    /** The literal {@code enforce}. */
    private static final String ENFORCE = "enforce";

    /** The literal {@code true}. */
    private static final String TRUE = "true";

    /** The literal {@code permit-all}. */
    private static final String PERMIT_ALL = "permit-all";

    /** The Spring auto-configuration exclusion key, which the alias must never touch. */
    private static final String EXCLUDE = "spring.autoconfigure.exclude";

    /** The captured log. */
    private final Log log = mockLog();

    /** A factory handing out the captured log. */
    private final DeferredLogFactory logFactory = supplier -> log;

    /** System under test. */
    private final SecurityEnabledAliasPostProcessor postProcessor = new SecurityEnabledAliasPostProcessor(logFactory);

    private static Log mockLog() {

        final Log mock = Mockito.mock(Log.class);
        Mockito.when(mock.isWarnEnabled()).thenReturn(true);
        return mock;
    }

    private MockEnvironment environment(final Map<String, Object> properties) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", properties));
        ConfigurationPropertySources.attach(environment);
        return environment;
    }

    @Test
    void shouldMapDisabledToPermitAllAndNoMethodSecurity() {

        final MockEnvironment environment
            = environment(Map.of(SecurityEnabledAliasPostProcessor.ENABLED_PROPERTY, FALSE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SecurityEnabledAliasPostProcessor.MODE_PROPERTY)).isEqualTo(PERMIT_ALL);
        assertThat(environment.getProperty(SecurityEnabledAliasPostProcessor.METHOD_SECURITY_PROPERTY))
            .isEqualTo(FALSE);
    }

    @Test
    void shouldNeverExcludeSpringAutoConfigurations() {

        final MockEnvironment environment
            = environment(Map.of(SecurityEnabledAliasPostProcessor.ENABLED_PROPERTY, FALSE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.containsProperty(EXCLUDE)).isFalse();
    }

    @Test
    void shouldLetExplicitPerConcernKeysWin() {

        final MockEnvironment environment = environment(Map.of(SecurityEnabledAliasPostProcessor.ENABLED_PROPERTY,
            FALSE, SecurityEnabledAliasPostProcessor.MODE_PROPERTY, ENFORCE,
            SecurityEnabledAliasPostProcessor.METHOD_SECURITY_PROPERTY, TRUE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        assertThat(environment.getProperty(SecurityEnabledAliasPostProcessor.MODE_PROPERTY)).isEqualTo(ENFORCE);
        assertThat(environment.getProperty(SecurityEnabledAliasPostProcessor.METHOD_SECURITY_PROPERTY)).isEqualTo(TRUE);
    }

    @Test
    void shouldDoNothingWhenEnabledOrUnset() {

        final MockEnvironment enabled = environment(Map.of(SecurityEnabledAliasPostProcessor.ENABLED_PROPERTY, TRUE));
        final MockEnvironment unset = environment(Map.of());

        postProcessor.postProcessEnvironment(enabled, new SpringApplication());
        postProcessor.postProcessEnvironment(unset, new SpringApplication());

        assertThat(enabled.containsProperty(SecurityEnabledAliasPostProcessor.MODE_PROPERTY)).isFalse();
        assertThat(unset.containsProperty(SecurityEnabledAliasPostProcessor.MODE_PROPERTY)).isFalse();
    }

    @Test
    void shouldWarnOnceNamingTheReplacementKeyWhenTheAliasIsSet() {

        final MockEnvironment environment
            = environment(Map.of(SecurityEnabledAliasPostProcessor.ENABLED_PROPERTY, FALSE));

        postProcessor.postProcessEnvironment(environment, new SpringApplication());
        postProcessor.postProcessEnvironment(environment, new SpringApplication());

        Mockito.verify(log, Mockito.times(1))
            .warn("Property 'ultima-nexus.security.enabled' is deprecated and will be removed; use "
                + "'ultima-nexus.security.filter-chain.mode' instead.");
    }

    @Test
    void shouldNotWarnWhenTheAliasIsUnset() {

        postProcessor.postProcessEnvironment(environment(Map.of()), new SpringApplication());

        Mockito.verifyNoInteractions(log);
    }
}
