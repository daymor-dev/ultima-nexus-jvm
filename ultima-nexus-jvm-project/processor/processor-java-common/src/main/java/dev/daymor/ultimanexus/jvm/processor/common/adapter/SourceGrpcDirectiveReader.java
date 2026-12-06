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

import java.util.EnumSet;
import java.util.Set;

import dev.daymor.ultimanexus.jvm.annotation.GrpcOperation;
import dev.daymor.ultimanexus.jvm.processor.source.SourceAnnotation;

/**
 * Reads a {@link GrpcDirective} from an {@code @ExposeGrpc} annotation, from a
 * language-neutral source model.
 *
 * <p>
 * Every attribute is optional: an absent service name is derived from the
 * entity name, an absent protobuf package falls back to the Java package, and
 * an absent operation scope publishes every operation.
 * </p>
 *
 * {@snippet :
 *
 * GrpcDirective directive = SourceGrpcDirectiveReader.read(annotation);
 * }
 *
 * @author Malcolm Rozé
 * @see    GrpcDirective
 * @see    SourceAdapterPlanReader
 * @since  0.9.0
 */
public final class SourceGrpcDirectiveReader {

    /** The gRPC service-name attribute. */
    private static final String VALUE_ATTR = "value";

    /** The protobuf-package attribute. */
    private static final String PROTO_PACKAGE_ATTR = "protoPackage";

    /** The published-operation-scope attribute. */
    private static final String OPERATIONS_ATTR = "operations";

    private SourceGrpcDirectiveReader() {

        // Not instantiable
    }

    /**
     * Reads the directive declared by an {@code @ExposeGrpc} annotation.
     *
     * @param  annotation the {@code @ExposeGrpc} annotation.
     * @return            the neutral reading of the annotation.
     */
    public static GrpcDirective read(final SourceAnnotation annotation) {

        final Set<GrpcOperation> operations = EnumSet.noneOf(GrpcOperation.class);

        for (final String name: annotation.enumArrayValue(OPERATIONS_ATTR)) {

            operations.add(GrpcOperation.valueOf(name));
        }
        return new GrpcDirective(annotation.stringValue(VALUE_ATTR).orElse(""),
            annotation.stringValue(PROTO_PACKAGE_ATTR).orElse(""), operations);
    }
}
