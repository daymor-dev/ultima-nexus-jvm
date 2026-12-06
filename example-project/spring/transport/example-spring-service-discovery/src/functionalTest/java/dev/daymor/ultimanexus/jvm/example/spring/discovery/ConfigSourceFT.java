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

package dev.daymor.ultimanexus.jvm.example.spring.discovery;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import dev.daymor.ultimanexus.jvm.application.contract.config.CompositeConfigSource;
import dev.daymor.ultimanexus.jvm.application.contract.config.ConfigSourcePort;
import dev.daymor.ultimanexus.jvm.application.contract.config.EnvironmentConfigSource;
import dev.daymor.ultimanexus.jvm.application.contract.config.MissingConfigurationException;
import dev.daymor.ultimanexus.jvm.application.contract.config.PropertiesConfigSource;
import dev.daymor.ultimanexus.jvm.test.functional.spring.PostgresContainerTestConfig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Functional test proving externalized configuration is reachable through
 * the vendor-neutral port with the full application context wired.
 *
 * <p>
 * The point of the neutral port is that the same reading code works on and
 * off Spring. So this asserts both halves: the auto-wired port sees what
 * Spring resolved (which on a real deployment includes a Config Server or
 * ConfigMaps imported through {@code spring.config.import}), and the
 * vendor-free sources answer the same contract with no Spring involved at
 * all.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(PostgresContainerTestConfig.class)
@ActiveProfiles("test")
class ConfigSourceFT {

    /** A key this application actually configures. */
    private static final String CONFIGURED_KEY = "ultima-nexus.http.services.billing.base-url";

    /** A key no source sets. */
    private static final String UNSET_KEY = "ultima-nexus.example.absent";

    /** The value the vendor-free sources are given. */
    private static final String VALUE = "https://from-config-source.internal";

    /** The configuration port the application wired. */
    @Autowired
    private ConfigSourcePort configSource;

    @Test
    void shouldReadThroughTheNeutralPortWhatSpringResolved() {

        assertThat(configSource.get(CONFIGURED_KEY)).isPresent();
    }

    @Test
    void shouldReportNothingThroughTheNeutralPortWhenTheKeyIsUnset() {

        assertThat(configSource.get(UNSET_KEY)).isEmpty();
    }

    @Test
    void shouldUseTheFallbackWhenTheKeyIsUnset() {

        assertThat(configSource.getOrDefault(UNSET_KEY, VALUE)).isEqualTo(VALUE);
    }

    @Test
    void shouldFailNamingTheKeyWhenTheRequiredValueIsUnset() {

        assertThatThrownBy(() -> configSource.require(UNSET_KEY)).isInstanceOf(MissingConfigurationException.class)
            .hasMessageContaining(UNSET_KEY);
    }

    @Test
    void shouldReadTheSameContractFromTheVendorFreeSourcesWithoutSpring() {

        final ConfigSourcePort standalone = new CompositeConfigSource(
            List.of(new EnvironmentConfigSource(Map.of()), new PropertiesConfigSource(Map.of(CONFIGURED_KEY, VALUE))));

        assertThat(standalone.get(CONFIGURED_KEY)).contains(VALUE);
        assertThatCode(() -> standalone.require(CONFIGURED_KEY)).doesNotThrowAnyException();
    }
}
