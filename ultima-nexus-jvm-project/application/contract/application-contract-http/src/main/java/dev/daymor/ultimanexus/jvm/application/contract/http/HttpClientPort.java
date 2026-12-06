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

/**
 * Outbound port the generated output adapter calls to send an HTTP
 * request to a downstream service.
 *
 * <p>
 * The single seam between the framework's HTTP output adapter and
 * whichever HTTP client backend is active. The default implementation
 * forwards to Spring's {@code RestClient}; alternative backends (a JDK
 * {@code HttpClient}, OkHttp, a reactive {@code WebClient}) implement the
 * same port. The generated adapter depends only on this port, so swapping
 * the backend never touches generated code — exactly as
 * {@code EventPublisherPort} decouples the event weave from its broker.
 * </p>
 *
 * <p>
 * The {@link HttpRequest} names a logical service, not a URL; the active
 * backend resolves the service to a base URL from configuration. The
 * request body and response body wire format are the backend's concern, so
 * no serializer or HTTP-library type leaks into the core.
 * </p>
 *
 * {@snippet :
 * HttpClientPort httpClientPort = ...;
 * HttpRequest request = HttpRequest.of(HttpMethod.POST, "billing", "/invoices", invoice);
 * HttpResponse<Invoice> response = httpClientPort.send(request, Invoice.class);
 * Invoice created = response.body();
 * }
 *
 * @author Malcolm Rozé
 * @see    HttpRequest
 * @see    HttpResponse
 * @since  0.9.0
 */
@FunctionalInterface
public interface HttpClientPort {

    /**
     * Sends an HTTP request and returns the deserialized response.
     *
     * @param  request             the request to send, never
     *                             {@code null}.
     * @param  responseType        the type to deserialize the response
     *                             body into, never {@code null}.
     * @param  <T>                 the response body type.
     * @return                     the response, never {@code null}; its
     *                             body is {@code null} when the response
     *                             carried none.
     * @throws HttpClientException when the call fails with a transport
     *                             error or a non-success status.
     */
    <T> HttpResponse<T> send(HttpRequest request, Class<T> responseType);
}
