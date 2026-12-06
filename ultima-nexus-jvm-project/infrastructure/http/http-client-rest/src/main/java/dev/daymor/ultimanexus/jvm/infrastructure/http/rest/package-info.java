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
 * Spring {@code RestClient} backend for the outbound HTTP-client port.
 *
 * <p>
 * Holds
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.http.rest.RestClientHttpClient},
 * the default implementation of
 * {@link dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort}.
 * It is the first of potentially several HTTP backends — a JDK
 * {@code HttpClient}, OkHttp, or a reactive {@code WebClient} backend would
 * be a sibling module — and the only place Spring's {@code RestClient}
 * touches the HTTP feature, so the core and the generated adapter stay
 * client-agnostic.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.http.rest;

import org.jspecify.annotations.NullMarked;
