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
 * The reactive notification backend.
 *
 * <p>
 * Fulfils the vendor-neutral reactive notification port for the channels
 * that deliver through a provider's REST API, issuing the send through
 * the framework's own reactive HTTP client port so a reactive write
 * never blocks a thread waiting on a provider.
 * </p>
 *
 * <p>
 * Each channel's wire shape is reused from its blocking backend rather
 * than restated here, so the two stacks cannot drift apart in what they
 * put on the wire.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.notification.reactive;

import org.jspecify.annotations.NullMarked;
