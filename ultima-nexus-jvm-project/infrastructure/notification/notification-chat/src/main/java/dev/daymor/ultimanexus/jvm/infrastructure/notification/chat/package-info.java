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

/**
 * The team-chat notification backend.
 *
 * <p>
 * Fulfils the vendor-neutral notification port for the chat channel by
 * posting a message to a team-chat provider's incoming-webhook endpoint.
 * The request is issued through the framework's own HTTP client port
 * rather than a transport of this package's own, so whatever timeouts,
 * retries, and circuit-breaking that client is configured with apply to
 * chat messages unchanged.
 * </p>
 *
 * <p>
 * A recipient is a conversation — a channel or a direct-message target —
 * rather than a person, and one request addresses one conversation.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.notification.chat;

import org.jspecify.annotations.NullMarked;
