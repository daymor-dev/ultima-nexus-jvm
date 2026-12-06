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

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;

import static org.assertj.core.api.Assertions.assertThat;

class FlagAdminControllerTest {

    /** A fixture of the test. */
    private static final String TENANT = "acme";

    /** A fixture of the test. */
    private static final int HALF = 50;

    /** A fixture of the test. */
    private static final String USER_ROLE = "ROLE_USER";

    /** A fixture of the test. */
    private static final String FLAG = "ai-tagging";

    /** A fixture of the test. */
    private static final String ADMIN_ROLE = "ROLE_ADMIN";

    /** A fixture of the test. */
    private final Map<String, Boolean> persisted = new HashMap<>();

    /** A fixture of the test. */
    private final FlagOverrides overrides = new FlagOverrides();

    /** A fixture of the test. */
    private FlagAdminController controller;

    @BeforeEach
    void setUp() {

        final FeatureFlagProperties properties = new FeatureFlagProperties(true, false,
            Map.of(FLAG, new FeatureFlagProperties.FlagProperties(true, Set.of(TENANT), HALF)),
            new FeatureFlagProperties.StoreProperties(FeatureFlagProperties.StoreType.JDBC, Duration.ofSeconds(15),
                true),
            new FeatureFlagProperties.AdminProperties(true, "/flags", "ADMIN"));
        controller = new FlagAdminController(new MapStore(persisted), overrides, properties);
    }

    @AfterEach
    void clearContext() {

        SecurityContextHolder.clearContext();
    }

    @Test
    void shouldAnswerUnauthorizedWhenNobodyIsSignedIn() {

        assertThat(controller.flags().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldAnswerUnauthorizedWhenCallerIsAnonymous() {

        SecurityContextHolder.getContext()
            .setAuthentication(
                new AnonymousAuthenticationToken("key", "anon", AuthorityUtils.createAuthorityList("ROLE_ANONYMOUS")));

        assertThat(controller.flags().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    void shouldAnswerForbiddenWhenCallerLacksTheRole() {

        signIn(USER_ROLE);

        assertThat(controller.switched(FLAG, new FlagSwitch(false)).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(persisted).isEmpty();
    }

    @Test
    void shouldListTheFlagsWhenCallerIsSignedInWithoutTheAdminRole() {

        signIn(USER_ROLE);

        final ResponseEntity<List<FlagView>> response = controller.flags();

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(response.getBody()).containsExactly(new FlagView(FLAG, true, false, Set.of(TENANT), HALF));
    }

    @Test
    void shouldAnswerForbiddenToClearWhenCallerLacksTheRole() {

        signIn(USER_ROLE);

        assertThat(controller.cleared(FLAG).getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void shouldListTheConfiguredFlagsWhenCallerIsAdministrator() {

        signIn(ADMIN_ROLE);

        final ResponseEntity<List<FlagView>> response = controller.flags();

        assertThat(response.getBody()).containsExactly(new FlagView(FLAG, true, false, Set.of(TENANT), HALF));
    }

    @Test
    void shouldPersistAndApplyTheOverrideWhenAdministratorSwitchesFlag() {

        signIn(ADMIN_ROLE);

        final ResponseEntity<FlagView> response = controller.switched(FLAG, new FlagSwitch(false));

        assertThat(response.getBody()).isEqualTo(new FlagView(FLAG, false, true, Set.of(TENANT), HALF));
        assertThat(persisted).containsExactly(Map.entry(FLAG, false));
        assertThat(overrides.snapshot()).containsExactly(Map.entry(FLAG, false));
    }

    @Test
    void shouldRestoreTheConfiguredValueWhenTheOverrideIsDeleted() {

        signIn(ADMIN_ROLE);
        controller.switched(FLAG, new FlagSwitch(false));

        final ResponseEntity<FlagView> response = controller.cleared(FLAG);

        assertThat(response.getBody()).isEqualTo(new FlagView(FLAG, true, false, Set.of(TENANT), HALF));
        assertThat(persisted).isEmpty();
    }

    @Test
    void shouldAnswerNotFoundWhenNoRuleConfiguresTheFlag() {

        signIn(ADMIN_ROLE);

        assertThat(controller.switched("typo", new FlagSwitch(true)).getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(persisted).isEmpty();
    }

    private static void signIn(final String authority) {

        SecurityContextHolder.getContext()
            .setAuthentication(UsernamePasswordAuthenticationToken.authenticated("sam", "n/a",
                AuthorityUtils.createAuthorityList(authority)));
    }

    /**
     * A store over a map.
     *
     * @param data the stored overrides.
     */
    record MapStore(Map<String, Boolean> data) implements FlagStore {

        @Override
        public Map<String, Boolean> overrides() {

            return Map.copyOf(data);
        }

        @Override
        public void set(final FlagOverride override) {

            data.put(override.name(), override.enabled());
        }

        @Override
        public void clear(final String name) {

            data.remove(name);
        }
    }
}
