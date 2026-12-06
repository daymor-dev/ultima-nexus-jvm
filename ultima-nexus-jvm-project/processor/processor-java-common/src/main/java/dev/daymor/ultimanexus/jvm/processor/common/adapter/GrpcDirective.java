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

package dev.daymor.ultimanexus.jvm.processor.common.adapter;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;

/**
 * What {@code @ExposeGrpc} declared about the entity's gRPC surface.
 *
 * <p>
 * The service name, the protobuf package, and the carried operations are
 * read once here so that the generators downstream never re-read the
 * annotation mirror. An empty service name means the entity's simple name
 * suffixed with {@code Service} is used; an empty protobuf package means
 * the entity's Java package is used; an empty operation scope means every
 * operation the core enables is published.
 * </p>
 *
 * {@snippet :
 *
 * GrpcDirective directive = new GrpcDirective("OrderService", "com.acme", Set.of(GrpcOperation.FIND_BY_ID));
 *
 * boolean carried = directive.carriesOperation(GrpcOperation.FIND_BY_ID);
 * }
 *
 * @param  serviceName  the gRPC service name, or empty to derive it.
 * @param  protoPackage the protobuf package, or empty to use the Java
 *                      package.
 * @param  operations   the published operation scope, or empty for all.
 * @author              Malcolm Rozé
 * @see                 AdapterPlan
 * @since               0.9.0
 */
public record GrpcDirective(String serviceName, String protoPackage, Set<GrpcOperation> operations) {

    /** Appended to the entity name when the annotation names no service. */
    private static final String SERVICE_SUFFIX = "Service";

    /**
     * Canonical constructor copying the operation scope into an
     * iteration-stable, unmodifiable {@link EnumSet}.
     *
     * @param serviceName  the gRPC service name.
     * @param protoPackage the protobuf package.
     * @param operations   the published operation scope.
     */
    public GrpcDirective {

        Objects.requireNonNull(serviceName, "serviceName");
        Objects.requireNonNull(protoPackage, "protoPackage");

        if (operations.isEmpty()) {

            operations = Collections.unmodifiableSet(EnumSet.noneOf(GrpcOperation.class));
        } else {

            operations = Collections.unmodifiableSet(EnumSet.copyOf(operations));
        }
    }

    /**
     * Returns the operation scope as an unmodifiable, iteration-stable
     * view that never exposes the stored set.
     *
     * @return the published operations, or empty for all.
     */
    @Override
    public Set<GrpcOperation> operations() {

        if (operations.isEmpty()) {

            return Set.of();
        }
        return Collections.unmodifiableSet(EnumSet.copyOf(operations));
    }

    /**
     * Returns whether the gRPC surface publishes the given operation,
     * honouring the {@link #operations()} scope.
     *
     * <p>
     * An empty scope (the default) publishes every operation, so this
     * returns {@code true} for any operation; a non-empty scope publishes
     * only the operations it names.
     * </p>
     *
     * @param  operation the operation to test.
     * @return           {@code true} when the surface publishes it.
     */
    public boolean carriesOperation(final GrpcOperation operation) {

        return operations.isEmpty() || operations.contains(operation);
    }

    /**
     * Returns the gRPC service name, deriving it from the entity's simple
     * name when the annotation named none.
     *
     * @param  entitySimpleName the entity's simple name.
     * @return                  the gRPC service name.
     */
    public String resolvedServiceName(final String entitySimpleName) {

        if (serviceName.isBlank()) {

            return entitySimpleName + SERVICE_SUFFIX;
        }
        return serviceName;
    }

    /**
     * Returns the protobuf package, falling back to the entity's Java
     * package when the annotation named none.
     *
     * @param  javaPackage the entity's Java package.
     * @return             the protobuf package.
     */
    public String resolvedProtoPackage(final String javaPackage) {

        if (protoPackage.isBlank()) {

            return javaPackage;
        }
        return protoPackage;
    }
}
