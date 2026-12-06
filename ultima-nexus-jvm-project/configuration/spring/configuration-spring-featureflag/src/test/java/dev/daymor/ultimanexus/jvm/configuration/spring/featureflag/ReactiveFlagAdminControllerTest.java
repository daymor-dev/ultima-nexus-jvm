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
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Flow;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContextImpl;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;

import static org.assertj.core.api.Assertions.assertThat;

class ReactiveFlagAdminControllerTest {

    /** A fixture of the test. */
    private static final String ADMIN = "ROLE_ADMIN";

    /** A fixture of the test. */
    private static final int FULL = 100;

    /** A fixture of the test. */
    private static final String USER_ROLE = "ROLE_USER";

    /** A fixture of the test. */
    private static final String FLAG = "ai-tagging";

    /** A fixture of the test. */
    private final Map<String, Boolean> persisted = new HashMap<>();

    /** A fixture of the test. */
    private final FlagOverrides overrides = new FlagOverrides();

    /** A fixture of the test. */
    private ReactiveFlagAdminController controller;

    @BeforeEach
    void setUp() {

        final FeatureFlagProperties properties = new FeatureFlagProperties(true, false,
            Map.of(FLAG, new FeatureFlagProperties.FlagProperties(true, Set.of(), FULL)),
            new FeatureFlagProperties.StoreProperties(FeatureFlagProperties.StoreType.R2DBC, Duration.ofSeconds(15),
                true),
            new FeatureFlagProperties.AdminProperties(true, "/flags", "ADMIN"));
        controller = new ReactiveFlagAdminController(new MapStore(persisted), overrides, properties);
    }

    @Test
    void shouldAnswerUnauthorizedWhenNobodyIsSignedIn() {

        StepVerifier.create(controller.flags())
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED))
            .verifyComplete();
    }

    @Test
    void shouldAnswerForbiddenWhenCallerLacksTheRole() {

        StepVerifier.create(as(USER_ROLE, controller.switched(FLAG, new FlagSwitch(false))))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
        assertThat(persisted).isEmpty();
    }

    @Test
    void shouldPersistAndApplyTheOverrideWhenAdministratorSwitchesFlag() {

        StepVerifier.create(as(ADMIN, controller.switched(FLAG, new FlagSwitch(false))))
            .assertNext(
                response -> assertThat(response.getBody()).isEqualTo(new FlagView(FLAG, false, true, Set.of(), FULL)))
            .verifyComplete();
        assertThat(persisted).containsExactly(Map.entry(FLAG, false));
        assertThat(overrides.snapshot()).containsExactly(Map.entry(FLAG, false));
    }

    @Test
    void shouldRestoreTheConfiguredValueWhenTheOverrideIsDeleted() {

        StepVerifier.create(as(ADMIN, controller.switched(FLAG, new FlagSwitch(false)).then(controller.cleared(FLAG))))
            .assertNext(
                response -> assertThat(response.getBody()).isEqualTo(new FlagView(FLAG, true, false, Set.of(), FULL)))
            .verifyComplete();
        assertThat(persisted).isEmpty();
    }

    @Test
    void shouldAnswerNotFoundWhenNoRuleConfiguresTheFlag() {

        StepVerifier.create(as(ADMIN, controller.switched("typo", new FlagSwitch(true))))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND))
            .verifyComplete();
    }

    @Test
    void shouldListTheFlagsWhenCallerIsSignedInWithoutTheAdminRole() {

        StepVerifier.create(as(USER_ROLE, controller.flags())).assertNext(response -> {

            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).hasSize(1);
        }).verifyComplete();
    }

    @Test
    void shouldAnswerForbiddenToClearWhenCallerLacksTheRole() {

        StepVerifier.create(as(USER_ROLE, controller.cleared(FLAG)))
            .assertNext(response -> assertThat(response.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN))
            .verifyComplete();
    }

    @Test
    void shouldListTheFlagsWhenCallerIsAdministrator() {

        StepVerifier.create(as(ADMIN, controller.flags()))
            .assertNext(response -> assertThat(response.getBody()).hasSize(1))
            .verifyComplete();
    }

    private static <T> Mono<ResponseEntity<T>> as(final String authority, final Mono<ResponseEntity<T>> call) {

        return call.contextWrite(ReactiveSecurityContextHolder
            .withSecurityContext(Mono.just(new SecurityContextImpl(UsernamePasswordAuthenticationToken
                .authenticated("sam", "n/a", AuthorityUtils.createAuthorityList(authority))))));
    }

    /**
     * A store over a map.
     *
     * @param data the stored overrides.
     */
    record MapStore(Map<String, Boolean> data) implements ReactiveFlagStore {

        @Override
        public Flow.Publisher<Map<String, Boolean>> overrides() {

            return JdkFlowAdapter.publisherToFlowPublisher(Mono.fromSupplier(() -> Map.copyOf(data)));
        }

        @Override
        public Flow.Publisher<Void> set(final FlagOverride override) {

            return JdkFlowAdapter
                .publisherToFlowPublisher(Mono.<Void>fromRunnable(() -> data.put(override.name(), override.enabled())));
        }

        @Override
        public Flow.Publisher<Void> clear(final String name) {

            return JdkFlowAdapter.publisherToFlowPublisher(Mono.<Void>fromRunnable(() -> data.remove(name)));
        }
    }
}
