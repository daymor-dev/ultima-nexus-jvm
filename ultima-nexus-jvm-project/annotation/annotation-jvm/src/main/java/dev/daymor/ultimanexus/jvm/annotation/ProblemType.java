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
 * Declares the RFC 9457 {@code type} slug for a class that may be
 * surfaced as a problem-detail response.
 *
 * <p>
 * When the framework's exception handler renders an RFC 9457
 * {@code application/problem+json} body, it looks for
 * {@code @ProblemType} on the class that triggered the response —
 * typically the request-body DTO (for bean-validation rejections) or
 * a {@code BaseException} subclass (for domain-layer failures). The
 * annotation value is the slug appended to the configured
 * {@code ultima-nexus.errors.base-uri}; together they yield the
 * absolute {@code type} URI written into the response.
 * </p>
 *
 * <p>
 * The annotation is opt-in. Without it, the framework omits the
 * {@code type} member entirely — which is RFC 9457 compliant and
 * defaults to {@code about:blank}. The base URI is also opt-in: when
 * unset, the slug is ignored and no {@code type} is emitted. This
 * lets adopters point at their own documentation site without the
 * framework prescribing a host.
 * </p>
 *
 * {@snippet :
 * @ProblemType("widget-validation")
 * public record WidgetCreateRequest(@NotBlank String name, @Positive Double price) {}
 *
 * // application.properties:
 * // ultima-nexus.errors.base-uri = https://docs.example.com/errors/
 *
 * // Rejected POST /widgets with blank name yields:
 * // {
 * // "type" : "https://docs.example.com/errors/widget-validation",
 * // "title" : "Bad Request",
 * // "status" : 400,
 * // "errors" : [ { "field": "name", "message": "must not be blank" } ]
 * // }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface ProblemType {

    /**
     * The slug appended to the configured
     * {@code ultima-nexus.errors.base-uri} to form the full
     * RFC 9457 {@code type} URI. Should be a stable, lowercase,
     * hyphen-separated identifier (e.g. {@code widget-validation},
     * {@code account-suspended}).
     *
     * @return the URI slug.
     */
    String value();
}
