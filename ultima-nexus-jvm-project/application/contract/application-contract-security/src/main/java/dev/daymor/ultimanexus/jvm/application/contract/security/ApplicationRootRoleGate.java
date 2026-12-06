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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.List;

/**
 * A role-gate contribution whose paths are served at the application root.
 *
 * <p>
 * Created through {@link RoleGatedEndpointContribution#atApplicationRoot(List)}.
 * </p>
 *
 * @param  requirements The requirements, with absolute paths.
 * @author              Malcolm Rozé
 * @since               0.9.0
 */
record ApplicationRootRoleGate(List<RoleRequirement> requirements) implements RoleGatedEndpointContribution {

    /**
     * Canonical constructor copying the requirements.
     *
     * @param requirements The requirements, with absolute paths.
     */
    ApplicationRootRoleGate {

        requirements = List.copyOf(requirements);
    }

    @Override
    public List<RoleRequirement> roleRequirements() {

        return requirements;
    }

    @Override
    public PublicEndpointRoot root() {

        return PublicEndpointRoot.APPLICATION_ROOT;
    }
}
