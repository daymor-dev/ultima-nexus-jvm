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

package dev.daymor.ultimanexus.jvm.processor.java.grpc;

import java.util.List;
import java.util.Objects;

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;

/**
 * One wire record a gRPC procedure converts a protobuf message to or from
 * — the same request or response record the REST controller binds.
 *
 * <p>
 * The components are listed in canonical-constructor order, because the
 * generated service builds the request record through that constructor
 * and reads the response record through its component accessors.
 * </p>
 *
 * {@snippet :
 *
 * GrpcWireRecord request = new GrpcWireRecord(ClassName.get("com.example", "OrderRequest"), components);
 *
 * boolean carriesId = request.has(GrpcWireShape.ID_COMPONENT);
 * }
 *
 * @param  type       the record type.
 * @param  components the record components, in constructor order.
 * @author            Malcolm Rozé
 * @see               GrpcWireShape
 * @since             0.9.0
 */
public record GrpcWireRecord(ClassName type, List<PropertyDescriptor> components) {

    /**
     * Validates and defensively copies the components.
     *
     * @param type       the record type.
     * @param components the record components, in constructor order.
     */
    public GrpcWireRecord {

        Objects.requireNonNull(type, "type");
        components = List.copyOf(components);
    }

    /**
     * Returns whether the record declares a component of the given name.
     *
     * @param  name the component name.
     * @return      {@code true} when the record declares it.
     */
    public boolean has(final String name) {

        for (final PropertyDescriptor component: components) {

            if (component.fieldName().equals(name)) {

                return true;
            }
        }
        return false;
    }
}
