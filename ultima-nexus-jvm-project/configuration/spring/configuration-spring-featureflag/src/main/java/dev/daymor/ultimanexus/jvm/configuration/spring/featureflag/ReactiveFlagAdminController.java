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

import java.util.List;
import java.util.function.Supplier;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.adapter.JdkFlowAdapter;
import reactor.core.publisher.Mono;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.ReactiveFlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;

/**
 * Lists the feature flags and switches them at runtime, on the reactive stack.
 *
 * <p>
 * The same routes and statuses as {@link FlagAdminController}: {@code 200},
 * {@code 401} without a signed-in caller, {@code 403} without the configured
 * role (on {@code PUT} and {@code DELETE} only; the {@code GET} listing is open to
 * any signed-in caller), {@code 404} for a flag no rule configures.
 * </p>
 *
 * {@snippet :
 *
 * // GET /api/flags
 * // -> 200 [{"name":"ai-tagging","enabled":true,"overridden":false,"tenants":[],"rolloutPercentage":100}]
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.feature-flags.admin.path:/flags}")
public class ReactiveFlagAdminController {

    /** The prefix Spring Security gives a role authority. */
    private static final String ROLE_PREFIX = "ROLE_";

    /** Persists the overrides. */
    private final ReactiveFlagStore store;

    /** The in-memory overrides evaluation reads. */
    private final FlagOverrides overrides;

    /** The configured rules. */
    private final FeatureFlagProperties properties;

    /**
     * Creates the controller.
     *
     * @param flagStore  persists the overrides.
     * @param runtime    the in-memory overrides evaluation reads.
     * @param flagConfig the configured rules and the admin role.
     */
    public ReactiveFlagAdminController(
        final ReactiveFlagStore flagStore, final FlagOverrides runtime, final FeatureFlagProperties flagConfig) {

        this.store = flagStore;
        this.overrides = runtime;
        this.properties = flagConfig;
    }

    /**
     * Lists every flag.
     *
     * @return the flags to any signed-in caller, or 401.
     */
    @GetMapping
    public Mono<ResponseEntity<List<FlagView>>> flags() {

        return caller().map(who -> ResponseEntity.ok(FlagViews.of(properties.toRules(), overrides)))
            .defaultIfEmpty(ResponseEntity.<List<FlagView>>status(HttpStatus.UNAUTHORIZED).build());
    }

    /**
     * Switches one flag.
     *
     * @param  name the flag name.
     * @param  body the new state.
     * @return      the flag, 401, 403 or 404.
     */
    @PutMapping("/{name}")
    public
        Mono<ResponseEntity<FlagView>> switched(@PathVariable final String name, @RequestBody final FlagSwitch body) {

        final FlagOverride override = new FlagOverride(name, body.enabled());
        return admin(name, () -> Mono.from(JdkFlowAdapter.flowPublisherToFlux(store.set(override)))
            .then(Mono.fromRunnable(() -> overrides.put(override))));
    }

    /**
     * Removes one flag's override.
     *
     * @param  name the flag name.
     * @return      the flag as configured, 401, 403 or 404.
     */
    @DeleteMapping("/{name}")
    public Mono<ResponseEntity<FlagView>> cleared(@PathVariable final String name) {

        return admin(name, () -> Mono.from(JdkFlowAdapter.flowPublisherToFlux(store.clear(name)))
            .then(Mono.fromRunnable(() -> overrides.remove(name))));
    }

    private Mono<ResponseEntity<FlagView>> admin(final String name, final Supplier<Mono<Void>> write) {

        return caller().<ResponseEntity<FlagView>>flatMap(who -> {

            if (!allowed(who)) {

                return Mono.just(ResponseEntity.<FlagView>status(HttpStatus.FORBIDDEN).build());
            }

            if (!properties.toRules().containsKey(name)) {

                return Mono.just(ResponseEntity.<FlagView>notFound().build());
            }
            return write.get().then(Mono.fromSupplier(() -> ResponseEntity.ok(view(name))));
        }).defaultIfEmpty(ResponseEntity.<FlagView>status(HttpStatus.UNAUTHORIZED).build());
    }

    private FlagView view(final String name) {

        return FlagViews.of(properties.toRules(), overrides)
            .stream()
            .filter(view -> view.name().equals(name))
            .findFirst()
            .orElseThrow();
    }

    private boolean allowed(final Authentication caller) {

        return AuthorityUtils.authorityListToSet(caller.getAuthorities())
            .contains(ROLE_PREFIX + properties.admin().role());
    }

    private static Mono<Authentication> caller() {

        return ReactiveSecurityContextHolder.getContext()
            .map(SecurityContext::getAuthentication)
            .filter(who -> who.isAuthenticated() && !(who instanceof AnonymousAuthenticationToken));
    }
}
