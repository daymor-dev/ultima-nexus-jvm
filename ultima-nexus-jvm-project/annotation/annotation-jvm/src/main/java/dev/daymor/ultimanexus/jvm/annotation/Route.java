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

package dev.daymor.ultimanexus.jvm.annotation;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * One route of a generated {@link GenerateGateway} API gateway, forwarding a
 * path prefix to a logical backend service.
 *
 * <p>
 * {@link #service()} is the same logical name {@link CallHttp} uses and
 * {@code ultima-nexus.http.services.*} or a discovery registry supplies, so a
 * route never contains an address and follows the fleet as instances change.
 * </p>
 *
 * <p>
 * {@link #stripPrefix()} controls how much of the matched path the backend
 * sees. A gateway typically namespaces its backends behind a prefix the
 * backends themselves know nothing about — {@code /api/invoices/**} reaching
 * a billing service that serves {@code /invoices/**} — so the leading
 * segments are dropped by default.
 * </p>
 *
 * {@snippet :
 * // /api/invoices/42 reaches the billing service as /invoices/42
 * @Route(path = "/api/invoices/**", service = "billing", stripPrefix = 1)
 * }
 *
 * @author Malcolm Rozé
 * @see    GenerateGateway
 * @since  0.9.0
 */
@Target(ElementType.ANNOTATION_TYPE)
@Retention(RetentionPolicy.CLASS)
public @interface Route {

    /**
     * The incoming path pattern this route matches, for example
     * {@code /api/invoices/**}.
     *
     * @return the path pattern.
     */
    String path();

    /**
     * The logical service name matching requests are forwarded to, resolved
     * to a live instance the same way {@link CallHttp} resolves its target.
     *
     * @return the logical service name.
     */
    String service();

    /**
     * The number of leading path segments removed before the request is
     * forwarded. Defaults to {@code 1}, dropping the gateway's own
     * namespacing segment so the backend sees the path it publishes.
     *
     * @return the number of leading segments to strip.
     */
    int stripPrefix() default 1;
}
