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
 * A public-endpoint contribution whose paths are served at the application
 * root rather than below the API prefix.
 *
 * <p>
 * Created through {@link PublicEndpointContribution#atApplicationRoot(List)};
 * a record so two contributions naming the same paths are equal.
 * </p>
 *
 * @param  paths The absolute path patterns to open.
 * @author       Malcolm Rozé
 * @since        0.9.0
 */
record ApplicationRootPublicEndpoints(List<String> paths) implements PublicEndpointContribution {

    /**
     * Canonical constructor copying the paths to an immutable, ordered list.
     *
     * @param paths The absolute path patterns to open.
     */
    ApplicationRootPublicEndpoints {

        paths = List.copyOf(paths);
    }

    @Override
    public List<String> publicPaths() {

        return paths;
    }

    @Override
    public PublicEndpointRoot root() {

        return PublicEndpointRoot.APPLICATION_ROOT;
    }
}
