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

package dev.daymor.ultimanexus.jvm.application.contract.schedule;

/**
 * Resolves the policy a named expiry purge runs with.
 *
 * <p>
 * An {@code @Expires} declaration fixes the policy a purge starts with; the environment may retune it by the
 * purge's schedule name, so the same build keeps rows for a week in production and for a minute in a test. A
 * resolver sees the declared policy and answers the effective one.
 * </p>
 *
 * {@snippet :
 *
 * ExpiryPolicy effective = policies.resolve("login-attempt-expiry", declared);
 * }
 *
 * @author Malcolm Rozé
 * @see    ExpiryPolicy
 * @since  0.9.0
 */
@FunctionalInterface
public interface ExpiryPolicies {

    /**
     * Returns the policy as declared, retuning nothing.
     *
     * @return a resolver answering every declared policy unchanged.
     */
    static ExpiryPolicies declared() {

        return (name, declared) -> declared;
    }

    /**
     * Returns the effective policy of a purge.
     *
     * @param  name     the purge's schedule name
     * @param  declared the policy declared in code
     * @return          the policy the purge runs with.
     */
    ExpiryPolicy resolve(String name, ExpiryPolicy declared);
}
