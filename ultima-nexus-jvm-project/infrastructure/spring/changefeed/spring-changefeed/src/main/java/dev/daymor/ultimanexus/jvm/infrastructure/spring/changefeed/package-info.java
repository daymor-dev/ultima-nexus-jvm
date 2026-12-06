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
 * In-process change-feed backend.
 *
 * <p>
 * Fulfils the vendor-neutral change-feed contract:
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed.SinkChangeFeed}
 * is the multicast broadcaster serving both the subscribe and publish
 * seams over a Reactor sink (Reactor is confined here; the port boundary
 * hands back a JDK {@code Flow.Publisher}), and
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed.EntityEventChangeFeedBridge}
 * turns each committed {@code EntityEvent} into a {@code ChangeEvent} and
 * fans it out. A multi-instance deployment that needs cross-instance
 * fan-out replaces the broadcaster with a broker-backed backend.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.changefeed;

import org.jspecify.annotations.NullMarked;
