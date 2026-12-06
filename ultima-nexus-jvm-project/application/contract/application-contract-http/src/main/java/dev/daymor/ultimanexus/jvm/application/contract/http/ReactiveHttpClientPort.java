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

package dev.daymor.ultimanexus.jvm.application.contract.http;

import java.util.concurrent.Flow;

/**
 * Reactive outbound port the generated reactive output adapter calls to send
 * an HTTP request to a downstream service non-blockingly.
 *
 * <p>
 * The reactive peer of {@link HttpClientPort}: instead of returning the
 * response directly it returns a {@link Flow.Publisher} that emits the single
 * response once the call completes, so a reactive output adapter never blocks
 * the event loop waiting on the downstream service. The default
 * implementation forwards to Spring's reactive {@code WebClient}; the
 * generated adapter depends only on this vendor-neutral port, so swapping the
 * backend never touches generated code.
 * </p>
 *
 * {@snippet :
 * ReactiveHttpClientPort httpClientPort = ...;
 * HttpRequest request = HttpRequest.of(HttpMethod.POST, "billing", "/invoices", invoice);
 * Flow.Publisher<HttpResponse<Invoice>> response = httpClientPort.send(request, Invoice.class);
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpClientPort
 * @see    HttpRequest
 * @see    HttpResponse
 * @since  0.9.0
 */
@FunctionalInterface
public interface ReactiveHttpClientPort {

    /**
     * Sends an HTTP request and emits the deserialized response reactively.
     *
     * @param  request      the request to send, never {@code null}.
     * @param  responseType the type to deserialize the response body into,
     *                      never {@code null}.
     * @param  <T>          the response body type.
     * @return              a publisher emitting the single response on
     *                      completion; its body is {@code null} when the
     *                      response carried none. It signals an
     *                      {@link HttpClientException} instead when the call
     *                      fails with a transport error or a non-success
     *                      status, as {@link HttpClientPort} throws one.
     */
    <T> Flow.Publisher<HttpResponse<T>> send(HttpRequest request, Class<T> responseType);
}
