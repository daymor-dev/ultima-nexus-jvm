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

package dev.daymor.ultimanexus.jvm.application.contract.security;

import java.util.Set;

/**
 * Vendor-neutral SPI consulted by the generated DTO mappers to
 * decide whether a field-level authorization gate applies for the
 * current principal.
 *
 * <p>
 * The framework's per-serializer adapters (e.g. the Jackson
 * {@code ValueSerializerModifier} / {@code ValueDeserializerModifier}
 * pair) consult the SPI on every restricted-property write or
 * read. {@code canRead(...)} gates the response-side mask hook;
 * {@code canWrite(...)} gates the request-side write rejection
 * (HTTP 403 + RFC 9457 ProblemDetail). Implementations typically
 * delegate to a {@link SecurityContextAccessor} and inspect the
 * current principal's role set against the resolved per-field
 * {@code @RestrictedField.roles()} declaration.
 * </p>
 *
 * <p>
 * Note: the default Jackson adapters take a simpler approach that
 * does not require the {@code FieldAuthorizer} SPI — they look up
 * the field's required roles in the framework's
 * {@code RestrictedFieldRegistry} and call
 * {@link SecurityContextAccessor#hasRole(String)} directly. The
 * {@code FieldAuthorizer} SPI is the extension point for
 * applications that need a richer authorisation rule (per-tenant
 * gating, attribute-based access control, etc.) — supply a custom
 * adapter that consults a custom {@code FieldAuthorizer} bean
 * instead of the default {@code hasRole} check.
 * </p>
 *
 * <p>
 * Generic-typed on the entity model so applications can register
 * per-type authorizers (e.g. a tenant-aware authorizer that
 * inspects the model's tenant id alongside the principal's
 * tenant claim).
 * </p>
 *
 * {@snippet :
 *
 * FieldAuthorizer<Employee> authorizer = injectedBean;
 *
 * if (authorizer.canRead(employee, "salary", Set.of("PAYROLL"))) {
 *
 *     // ... include salary in the response
 * }
 * }
 *
 * @param  <M> the entity model type the authorizer guards
 * @author     Malcolm Rozé
 * @see        SecurityContextAccessor
 * @since      0.9.0
 */
public interface FieldAuthorizer<M> {

    /**
     * Returns whether the current principal may see the named
     * field on the model. Called from the response-side mask hook;
     * a {@code false} return triggers the field's
     * {@code MaskStrategy} (default {@code EXCLUDE}).
     *
     * @param  model     the model instance about to be serialised
     * @param  fieldName the {@code @RestrictedField}-annotated
     *                   component name
     * @param  roles     the role set declared on the field's
     *                   {@code @RestrictedField.roles()}
     * @return           {@code true} when the principal carries any
     *                   role from {@code roles}
     */
    boolean canRead(M model, String fieldName, Set<String> roles);

    /**
     * Returns whether the current principal may write the named
     * field on the model. Called from the request-side write
     * guard; a {@code false} return triggers the framework's
     * field-write rejection (HTTP 403 + RFC 9457 ProblemDetail).
     *
     * @param  model     the model instance under construction
     * @param  fieldName the {@code @RestrictedField}-annotated
     *                   component name
     * @param  roles     the role set declared on the field's
     *                   {@code @RestrictedField.roles()}
     * @return           {@code true} when the principal carries any
     *                   role from {@code roles}
     */
    boolean canWrite(M model, String fieldName, Set<String> roles);
}
