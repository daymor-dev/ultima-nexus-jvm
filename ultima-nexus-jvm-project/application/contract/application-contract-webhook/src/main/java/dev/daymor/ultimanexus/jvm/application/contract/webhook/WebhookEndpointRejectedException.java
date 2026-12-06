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

/**
 * Thrown when a webhook endpoint is refused by the {@link WebhookEndpointPolicy}.
 *
 * <p>
 * An {@link IllegalArgumentException}, so a registration the policy refuses is answered as a bad request like any
 * other invalid subscription.
 * </p>
 *
 * {@snippet :
 *
 * throw new WebhookEndpointRejectedException("The webhook endpoint must name a host.");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public class WebhookEndpointRejectedException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    /**
     * Creates the exception.
     *
     * @param message why the endpoint is refused.
     */
    public WebhookEndpointRejectedException(final String message) {

        super(message);
    }
}
