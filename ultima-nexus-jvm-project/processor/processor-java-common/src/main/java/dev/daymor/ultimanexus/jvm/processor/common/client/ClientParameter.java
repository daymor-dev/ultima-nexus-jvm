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

package dev.daymor.ultimanexus.jvm.processor.common.client;

import java.util.Objects;

import com.squareup.javapoet.TypeName;

/**
 * A backend-neutral path or query parameter a generated client method binds.
 *
 * <p>
 * Names the client method parameter, its Java {@code type}, and the
 * {@code wireName} it is sent under — the placeholder name for a path parameter,
 * or the query-string key for a query parameter. Keeping the wire name distinct
 * from the method parameter name lets the client expose an idiomatic parameter
 * (for example {@code id}) while sending the exact key the server expects.
 * </p>
 *
 * <p>
 * The optional {@code accessorParameter} supports flattening a structured method
 * parameter into many query keys: when it is non-empty, the value the client
 * sends is not the parameter itself but the {@code name} accessor of the
 * {@code accessorParameter} method parameter — {@code <accessorParameter>.<name>()}.
 * A typed filter, for example, is one method parameter whose components each
 * become a separate query key. When {@code accessorParameter} is empty the value
 * is the parameter itself and the client declares a method parameter named
 * {@code name}.
 * </p>
 *
 * @param  name              the client method parameter name, or — when
 *                           {@code accessorParameter} is set — the accessor name
 *                           read off that parameter.
 * @param  type              the parameter's Java type.
 * @param  wireName          the placeholder or query-key name sent on the wire.
 * @param  accessorParameter the method parameter this value is read off (as
 *                           {@code accessorParameter.name()}), or empty when this
 *                           is itself a declared method parameter.
 * @author                   Malcolm Rozé
 * @see                      ClientOperationDescriptor
 * @since                    0.9.0
 */
public record ClientParameter(String name, TypeName type, String wireName, String accessorParameter) {

    /**
     * Canonical constructor enforcing non-null components.
     *
     * @param name              the parameter name.
     * @param type              the parameter type.
     * @param wireName          the wire name.
     * @param accessorParameter the accessor-source parameter, or empty.
     */
    public ClientParameter {

        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(wireName, "wireName");
        Objects.requireNonNull(accessorParameter, "accessorParameter");
    }

    /**
     * Creates a directly-declared parameter (no accessor flattening).
     *
     * @param name     the parameter name.
     * @param type     the parameter type.
     * @param wireName the wire name.
     */
    public ClientParameter(final String name, final TypeName type, final String wireName) {

        this(name, type, wireName, "");
    }

    /**
     * Returns whether this parameter's value is read off a structured method
     * parameter (as {@code accessorParameter.name()}) rather than declared
     * directly.
     *
     * @return {@code true} when {@code accessorParameter} is non-empty.
     */
    public boolean isAccessor() {

        return !accessorParameter.isEmpty();
    }
}
