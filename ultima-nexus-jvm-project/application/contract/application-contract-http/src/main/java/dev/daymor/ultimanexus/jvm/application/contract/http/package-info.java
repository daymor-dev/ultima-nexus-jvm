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
 * Vendor-neutral outbound HTTP-client contracts.
 *
 * <p>
 * Defines the framework-agnostic HTTP surface the infrastructure layer
 * implements and the generated output adapter calls:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientPort}
 * (the single outbound send seam),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.http.HttpRequest}
 * and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.http.HttpResponse}
 * (the neutral request / response carriers),
 * {@link dev.daymor.ultimanexus.jvm.application.contract.http.HttpMethod}
 * (the method enum), and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.http.HttpClientException}
 * (the neutral failure). No type here depends on Spring or any concrete
 * HTTP client, so a downstream call can be fulfilled by {@code RestClient}
 * today and a different client later with no change to the core or the
 * generated adapter.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.http;

import org.jspecify.annotations.NullMarked;
