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
 * Vendor-neutral live change-feed contracts.
 *
 * <p>
 * Defines the framework-agnostic surface a live change feed is built on:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeEvent}
 * (the neutral record a client receives — entity type, id, kind, optional
 * payload),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedRequest}
 * (the scope a subscriber follows — a type, an optional single id, a
 * tenant),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPort}
 * (the outbound seam a transport endpoint subscribes to, returning a
 * JDK-native {@code Flow.Publisher}), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.changefeed.ChangeFeedPublisher}
 * (the inbound seam the framework's event bridge pushes committed changes
 * into). No type here depends on Spring, a reactive library, or a
 * transport — the SSE and WebSocket adapters live in the infrastructure
 * layer and convert the {@code Flow.Publisher} to their own type at the
 * boundary.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.changefeed;

import org.jspecify.annotations.NullMarked;
