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

package dev.daymor.ultimanexus.jvm.application.contract.webhook;

import java.net.InetAddress;
import java.net.UnknownHostException;

/**
 * Resolves the host of a webhook endpoint to every address it maps to.
 *
 * {@snippet :
 *
 * EndpointHostResolver system = InetAddress::getAllByName;
 * }
 *
 * @author Malcolm Rozé
 * @see    WebhookEndpointPolicy
 * @since  0.9.0
 */
@FunctionalInterface
public interface EndpointHostResolver {

    /**
     * Resolves a host.
     *
     * @param  host                 the host name or address literal.
     * @return                      every address the host maps to.
     * @throws UnknownHostException when the host does not resolve.
     */
    InetAddress[] resolve(String host) throws UnknownHostException;
}
