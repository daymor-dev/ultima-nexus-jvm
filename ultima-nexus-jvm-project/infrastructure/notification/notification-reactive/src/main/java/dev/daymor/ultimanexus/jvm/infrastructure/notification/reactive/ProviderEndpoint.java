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

package dev.daymor.ultimanexus.jvm.infrastructure.notification.reactive;

import java.util.Objects;

/**
 * Where a reactive notification backend sends, and who it sends as.
 *
 * <p>
 * The three values travel together because they are fixed for the life
 * of a backend and meaningless apart: an endpoint without its originating
 * address cannot address a text message, and an origin without an
 * endpoint has nowhere to go.
 * </p>
 *
 * {@snippet :
 *
 * ProviderEndpoint endpoint = ProviderEndpoint.of("twilio", "/Messages.json", "+15550001111");
 * }
 *
 * @param  service the logical service the provider endpoint is resolved
 *                 from.
 * @param  path    the path a message is posted to.
 * @param  origin  the originating address a text message is sent from,
 *                 used only by the SMS channel.
 * @author         Malcolm Rozé
 * @see            ReactiveNotificationSender
 * @since          0.9.0
 */
public record ProviderEndpoint(String service, String path, String origin) {

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param service the logical service the endpoint is resolved from.
     * @param path    the path a message is posted to.
     * @param origin  the originating address a text message is sent
     *                from.
     */
    public ProviderEndpoint {

        Objects.requireNonNull(service, "service");
        Objects.requireNonNull(path, "path");
        Objects.requireNonNull(origin, "origin");
    }

    /**
     * Creates an endpoint from its service, path, and originating
     * address.
     *
     * @param  service the logical service the endpoint is resolved from.
     * @param  path    the path a message is posted to.
     * @param  origin  the originating address a text message is sent
     *                 from.
     * @return         the endpoint.
     */
    public static ProviderEndpoint of(final String service, final String path, final String origin) {

        return new ProviderEndpoint(service, path, origin);
    }

    /**
     * Creates an endpoint for a channel that has no originating address
     * of its own.
     *
     * @param  service the logical service the endpoint is resolved from.
     * @param  path    the path a message is posted to.
     * @return         the endpoint.
     */
    public static ProviderEndpoint of(final String service, final String path) {

        return new ProviderEndpoint(service, path, "");
    }
}
