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

package dev.daymor.ultimanexus.jvm.configuration.spring.security.filterchain;

import java.util.Collection;
import java.util.List;

import org.springframework.boot.actuate.endpoint.Access;
import org.springframework.boot.actuate.endpoint.EndpointId;
import org.springframework.boot.actuate.endpoint.ExposableEndpoint;
import org.springframework.boot.actuate.endpoint.Operation;
import org.springframework.boot.actuate.endpoint.web.PathMappedEndpoint;
import org.springframework.boot.actuate.endpoint.web.PathMappedEndpoints;
import org.springframework.boot.actuate.endpoint.web.WebServerNamespace;

/**
 * An actuator endpoint exposed over the web at a root path, standing in for
 * the endpoints the actuator discovers in a running application.
 *
 * @param id              The endpoint id.
 * @param rootPath        The path the endpoint is mapped at, below the base path.
 * @param additionalPaths The additional paths the main server answers on.
 */
record MappedEndpoint(String id, String rootPath, List<String> additionalPaths)
    implements ExposableEndpoint<Operation>, PathMappedEndpoint {

    /**
     * Maps the endpoint under the actuator's default base path.
     *
     * @param  endpoint The endpoint to map.
     * @return          The mapping the actuator would build for it.
     */
    static PathMappedEndpoints mapping(final MappedEndpoint endpoint) {

        return new PathMappedEndpoints("/actuator", () -> List.of(endpoint));
    }

    @Override
    public EndpointId getEndpointId() {

        return EndpointId.of(id);
    }

    @Override
    public Access getDefaultAccess() {

        return Access.UNRESTRICTED;
    }

    @Override
    public Collection<Operation> getOperations() {

        return List.of();
    }

    @Override
    public String getRootPath() {

        return rootPath;
    }

    @Override
    public List<String> getAdditionalPaths(final WebServerNamespace namespace) {

        if (WebServerNamespace.SERVER.equals(namespace)) {

            return additionalPaths;
        }
        return List.of();
    }
}
