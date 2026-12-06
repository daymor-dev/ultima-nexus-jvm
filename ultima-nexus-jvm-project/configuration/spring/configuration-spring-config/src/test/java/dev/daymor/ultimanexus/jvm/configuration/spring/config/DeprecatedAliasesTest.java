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

package dev.daymor.ultimanexus.jvm.configuration.spring.config;

import java.util.List;
import java.util.Map;

import org.apache.commons.logging.Log;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link DeprecatedAliases} and {@link DeprecatedAlias}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
// A mock Log is the subject here, not a logger in use.
@SuppressWarnings("PMD.GuardLogStatement")
class DeprecatedAliasesTest {

    /** A deprecated key. */
    private static final String OLD_KEY = "ultima-nexus.thing.old";

    /** Its replacement. */
    private static final String NEW_KEY = "ultima-nexus.thing.new";

    /** A second deprecated key, never set. */
    private static final String OTHER_OLD_KEY = "ultima-nexus.other.old";

    /** The alias list under test. */
    private static final List<DeprecatedAlias> ALIASES
        = List.of(new DeprecatedAlias(OLD_KEY, NEW_KEY), new DeprecatedAlias(OTHER_OLD_KEY, "ultima-nexus.other.new"));

    /** The capturing log. */
    private final Log log = mockLog();

    private static Log mockLog() {

        final Log mock = Mockito.mock(Log.class);
        Mockito.when(mock.isWarnEnabled()).thenReturn(true);
        return mock;
    }

    private MockEnvironment environment(final Map<String, Object> properties) {

        final MockEnvironment environment = new MockEnvironment();
        environment.getPropertySources().addFirst(new MapPropertySource("application", properties));
        return environment;
    }

    @Test
    void shouldWarnOnceNamingTheReplacementForEachAliasThatIsSet() {

        final List<DeprecatedAlias> warned = DeprecatedAliases.warn(environment(Map.of(OLD_KEY, "x")), log, ALIASES);

        Mockito.verify(log)
            .warn("Property 'ultima-nexus.thing.old' is deprecated and will be removed; use "
                + "'ultima-nexus.thing.new' instead.");
        assertThat(warned).containsExactly(ALIASES.getFirst());
    }

    @Test
    void shouldStaySilentWhenNoAliasIsSet() {

        final List<DeprecatedAlias> warned = DeprecatedAliases.warn(environment(Map.of()), log, ALIASES);

        Mockito.verifyNoInteractions(log);
        assertThat(warned).isEmpty();
    }

    @Test
    void shouldWarnOnlyOncePerEnvironmentWhenRunAgain() {

        final MockEnvironment environment = environment(Map.of(OLD_KEY, "x"));

        DeprecatedAliases.warn(environment, log, ALIASES);
        final List<DeprecatedAlias> second = DeprecatedAliases.warn(environment, log, ALIASES);

        Mockito.verify(log, Mockito.times(1)).warn(ALIASES.getFirst().message());
        assertThat(second).isEmpty();
    }

    @Test
    void shouldNotLeakTheMarkerIntoTheNamespace() {

        final MockEnvironment environment = environment(Map.of(OLD_KEY, "x"));

        DeprecatedAliases.warn(environment, log, ALIASES);

        assertThat(environment.getPropertySources().get(DeprecatedAliases.MARKER_SOURCE_NAME)).isNotNull();
        assertThat(environment.containsProperty(NEW_KEY)).isFalse();
    }
}
