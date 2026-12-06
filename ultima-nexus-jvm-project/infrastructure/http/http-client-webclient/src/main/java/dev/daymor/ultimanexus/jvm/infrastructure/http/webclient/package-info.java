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
 * Provides the reactive WebClient HTTP-client backend that fulfils the
 * framework's vendor-neutral {@code ReactiveHttpClientPort}.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.http.webclient.WebClientBuilders}
 * starts each framework {@code WebClient.Builder} from the framework's
 * connector — routed by scheme through
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.http.webclient.SchemeRoutingClientHttpConnector}
 * when the JDK client backs it — and
 * then applies every {@code WebClientCustomizer}, so the application's own
 * customization has the last word.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.http.webclient;

import org.jspecify.annotations.NullMarked;
