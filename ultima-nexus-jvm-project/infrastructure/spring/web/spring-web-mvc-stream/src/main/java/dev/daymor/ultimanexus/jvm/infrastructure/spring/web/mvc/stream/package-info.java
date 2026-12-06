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
 * Change-feed web transport.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.stream.MvcControllerStream}
 * is the controller base a generated {@code @ExposeStream} controller
 * implements to serve an entity's live change feed as a Server-Sent
 * Events endpoint, subscribing to the neutral {@code ChangeFeedPort} and
 * streaming each {@code ChangeEvent} as it commits.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.stream;

import org.jspecify.annotations.NullMarked;
