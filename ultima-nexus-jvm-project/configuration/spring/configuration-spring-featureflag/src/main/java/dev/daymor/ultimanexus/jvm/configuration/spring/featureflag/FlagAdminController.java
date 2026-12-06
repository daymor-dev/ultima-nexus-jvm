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

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagOverride;
import dev.daymor.ultimanexus.jvm.application.contract.featureflag.FlagStore;
import dev.daymor.ultimanexus.jvm.infrastructure.featureflag.FlagOverrides;

/**
 * Lists the feature flags and switches them at runtime, on the blocking stack.
 *
 * <p>
 * <strong>What each status means.</strong> {@code 200} with the flags (or the
 * switched flag); {@code 401} without a signed-in caller; {@code 403} to a
 * caller without the configured role, on {@code PUT} and {@code DELETE} only:
 * the {@code GET} listing is open to any signed-in caller, so a client can
 * hide what is switched off; {@code 404} for a flag no rule
 * configures. {@code PUT} stores an override that replaces only the flag's
 * enablement; {@code DELETE} removes it so the configured value applies again.
 * </p>
 *
 * {@snippet :
 *
 * // PUT /api/flags/ai-tagging {"enabled": false}
 * // -> 200 {"name":"ai-tagging","enabled":false,"overridden":true,"tenants":[],"rolloutPercentage":100}
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@RestController
@RequestMapping("${ultima-nexus.feature-flags.admin.path:/flags}")
public class FlagAdminController {

    /** The prefix Spring Security gives a role authority. */
    private static final String ROLE_PREFIX = "ROLE_";

    /** Persists the overrides. */
    private final FlagStore store;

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
    public FlagAdminController(
        final FlagStore flagStore, final FlagOverrides runtime, final FeatureFlagProperties flagConfig) {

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
    public ResponseEntity<List<FlagView>> flags() {

        final @Nullable HttpStatus denied = denied(false);

        if (denied != null) {

            return ResponseEntity.status(denied).build();
        }
        return ResponseEntity.ok(FlagViews.of(properties.toRules(), overrides));
    }

    /**
     * Switches one flag.
     *
     * @param  name the flag name.
     * @param  body the new state.
     * @return      the flag, 401, 403 or 404.
     */
    @PutMapping("/{name}")
    public ResponseEntity<FlagView> switched(@PathVariable final String name, @RequestBody final FlagSwitch body) {

        final @Nullable ResponseEntity<FlagView> refused = refusal(name);

        if (refused != null) {

            return refused;
        }
        final FlagOverride override = new FlagOverride(name, body.enabled());
        store.set(override);
        overrides.put(override);
        return ResponseEntity.ok(view(name));
    }

    /**
     * Removes one flag's override.
     *
     * @param  name the flag name.
     * @return      the flag as configured, 401, 403 or 404.
     */
    @DeleteMapping("/{name}")
    public ResponseEntity<FlagView> cleared(@PathVariable final String name) {

        final @Nullable ResponseEntity<FlagView> refused = refusal(name);

        if (refused != null) {

            return refused;
        }
        store.clear(name);
        overrides.remove(name);
        return ResponseEntity.ok(view(name));
    }

    private @Nullable ResponseEntity<FlagView> refusal(final String name) {

        final @Nullable HttpStatus denied = denied(true);

        if (denied != null) {

            return ResponseEntity.status(denied).build();
        }

        if (!properties.toRules().containsKey(name)) {

            return ResponseEntity.notFound().build();
        }
        return null;
    }

    private FlagView view(final String name) {

        return FlagViews.of(properties.toRules(), overrides)
            .stream()
            .filter(view -> view.name().equals(name))
            .findFirst()
            .orElseThrow();
    }

    private @Nullable HttpStatus denied(final boolean adminOnly) {

        final Authentication caller = SecurityContextHolder.getContext().getAuthentication();

        if (caller == null || !caller.isAuthenticated() || caller instanceof AnonymousAuthenticationToken) {

            return HttpStatus.UNAUTHORIZED;
        }

        if (adminOnly
            && !AuthorityUtils.authorityListToSet(caller.getAuthorities())
                .contains(ROLE_PREFIX + properties.admin().role())) {

            return HttpStatus.FORBIDDEN;
        }
        return null;
    }
}
