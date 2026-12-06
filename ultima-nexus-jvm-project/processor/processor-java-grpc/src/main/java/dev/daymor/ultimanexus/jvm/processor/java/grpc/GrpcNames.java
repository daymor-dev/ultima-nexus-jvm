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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;

/**
 * Resolves the Java type and member names the protobuf compiler derives
 * from a generated {@code .proto}.
 *
 * <p>
 * Three different names are in play for one entity and it is easy to
 * reach for the wrong one: the <em>source</em> record the author wrote,
 * the <em>generated entity</em> the persistence layer uses, and the
 * <em>protobuf message</em> the wire carries. Answering all of them in
 * one place is what keeps an emission site from guessing.
 * </p>
 *
 * <p>
 * The protobuf package is the {@code .proto}'s own package suffixed with
 * {@code .grpc}, matching the {@code java_package} option the renderer
 * writes — so a message never collides with the framework class of the
 * same simple name.
 * </p>
 *
 * {@snippet :
 *
 * ClassName request = GrpcNames.requestType(surface, GrpcOperation.SAVE);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcProtoRenderer
 * @since  0.9.0
 */
final class GrpcNames {

    /** Suffix forming the generated service-implementation class name. */
    static final String SERVICE_IMPL_SUFFIX = "GrpcService";

    /** Appended to the protobuf package to form the generated Java package. */
    private static final String JAVA_PACKAGE_SUFFIX = ".grpc";

    /** Appended to a service name to form the protobuf-generated outer stub class. */
    private static final String GRPC_SUFFIX = "Grpc";

    /** Appended to a service name to form the base class an implementation extends. */
    private static final String IMPL_BASE_SUFFIX = "ImplBase";

    /** Separates the segments of a {@code lower_snake_case} protobuf field name. */
    private static final char FIELD_SEPARATOR = '_';

    private GrpcNames() {

        // Not instantiable
    }

    /**
     * Returns the Java package the protobuf compiler emits into.
     *
     * @param  surface the entity's gRPC surface.
     * @return         the generated Java package.
     */
    static String javaPackage(final GrpcSurface surface) {

        // The suffix is applied unconditionally, even when the entity already lives in a package ending in
        // `.grpc`. Collapsing it would put the generated message in the SAME package as the source record
        // it is named after, and two classes of one name cannot share a package.
        return surface.protoPackage() + JAVA_PACKAGE_SUFFIX;
    }

    /**
     * Returns the base class the generated service implementation
     * extends.
     *
     * <p>
     * The protobuf compiler nests it inside an outer class named after
     * the service, so it is referenced as a nested type rather than a
     * top-level one.
     * </p>
     *
     * @param  surface the entity's gRPC surface.
     * @return         the generated service base class.
     */
    static ClassName implBase(final GrpcSurface surface) {

        final String service = surface.serviceName();
        return ClassName.get(javaPackage(surface), service + GRPC_SUFFIX).nestedClass(service + IMPL_BASE_SUFFIX);
    }

    /**
     * Returns the protobuf message carrying the entity's state.
     *
     * @param  surface the entity's gRPC surface.
     * @return         the entity message type.
     */
    static ClassName messageType(final GrpcSurface surface) {

        return ClassName.get(javaPackage(surface), surface.messageName());
    }

    /**
     * Returns a procedure's request message type.
     *
     * @param  surface   the entity's gRPC surface.
     * @param  operation the published operation.
     * @return           the request message type.
     */
    static ClassName requestType(final GrpcSurface surface, final GrpcOperation operation) {

        return ClassName.get(javaPackage(surface), surface.requestMessage(operation));
    }

    /**
     * Returns a procedure's response message type.
     *
     * @param  surface   the entity's gRPC surface.
     * @param  operation the published operation.
     * @return           the response message type.
     */
    static ClassName responseType(final GrpcSurface surface, final GrpcOperation operation) {

        return ClassName.get(javaPackage(surface), surface.responseMessage(operation));
    }

    /**
     * Returns the method name overriding the given procedure.
     *
     * <p>
     * The protobuf compiler decapitalises the {@code rpc} name, so
     * {@code GetOrder} is implemented by {@code getOrder}.
     * </p>
     *
     * @param  surface   the entity's gRPC surface.
     * @param  operation the published operation.
     * @return           the Java method name.
     */
    static String methodName(final GrpcSurface surface, final GrpcOperation operation) {

        return decapitalize(surface.procedureName(operation));
    }

    /**
     * Returns the procedure's fully-qualified name as the gRPC runtime
     * reports it — {@code package.Service/Procedure} — which is what a
     * server interceptor matches a call against.
     *
     * @param  surface   the entity's gRPC surface.
     * @param  operation the operation the procedure performs.
     * @return           the fully-qualified procedure name.
     */
    static String fullMethodName(final GrpcSurface surface, final GrpcOperation operation) {

        final String protoPackage = surface.protoPackage();
        final String service;

        if (protoPackage.isEmpty()) {

            service = surface.serviceName();
        } else {

            service = protoPackage + '.' + surface.serviceName();
        }
        return service + '/' + surface.procedureName(operation);
    }

    /**
     * Returns the protobuf-generated accessor of a message field.
     *
     * <p>
     * A {@code repeated} field is read through its {@code *List}
     * accessor, which is what the compiler emits for a collection.
     * </p>
     *
     * @param  fieldName the Java field name.
     * @param  repeated  whether the field is repeated.
     * @return           the generated getter name.
     */
    static String getter(final String fieldName, final boolean repeated) {

        final String base = "get" + capitalize(fieldName);

        if (repeated) {

            return base + "List";
        }
        return base;
    }

    /**
     * Returns the protobuf-generated mutator of a message field.
     *
     * <p>
     * A {@code repeated} field is written through {@code addAll*}, since
     * the builder has no whole-collection setter.
     * </p>
     *
     * @param  fieldName the Java field name.
     * @param  repeated  whether the field is repeated.
     * @return           the generated setter name.
     */
    static String setter(final String fieldName, final boolean repeated) {

        if (repeated) {

            return "addAll" + capitalize(fieldName);
        }
        return "set" + capitalize(fieldName);
    }

    /**
     * Converts a protobuf field name into the {@code PascalCase} the
     * compiler embeds in its accessor names.
     *
     * <p>
     * A protobuf field is written {@code lower_snake_case}, and the
     * compiler folds each underscore away while capitalising the segment
     * after it — so {@code page_size} is reached through
     * {@code getPageSize}, not {@code getPage_size}.
     * </p>
     *
     * @param  fieldName the protobuf field name.
     * @return           the accessor name fragment.
     */
    private static String capitalize(final String fieldName) {

        final StringBuilder converted = new StringBuilder(fieldName.length());
        boolean capitalizeNext = true;

        for (int index = 0; index < fieldName.length(); index++) {

            final char character = fieldName.charAt(index);

            if (character == FIELD_SEPARATOR) {

                capitalizeNext = true;
            } else if (capitalizeNext) {

                converted.append(Character.toUpperCase(character));
                capitalizeNext = false;
            } else {

                converted.append(character);
            }
        }
        return converted.toString();
    }

    private static String decapitalize(final String value) {

        if (value.isEmpty()) {

            return value;
        }
        return Character.toLowerCase(value.charAt(0)) + value.substring(1);
    }
}
