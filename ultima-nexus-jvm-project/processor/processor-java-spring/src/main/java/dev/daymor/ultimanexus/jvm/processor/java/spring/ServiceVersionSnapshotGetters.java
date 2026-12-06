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

package dev.daymor.ultimanexus.jvm.processor.java.spring;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Emits the version-snapshot output-port accessors of a generated blocking
 * service.
 *
 * <p>
 * Conditional requests on update, delete and patch read the row's version and
 * timestamps through the snapshot port; which accessors the service overrides
 * depends on whether the entity is versioned or audited, and on the one
 * inheritance diamond that exists whether it is or not.
 * </p>
 *
 * {@snippet :
 * ServiceVersionSnapshotGetters.add(builder, metadata, ops, "companyOutputPort");
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ServiceVersionSnapshotGetters {

    /** The accessor name for the diamond-resolving version-snapshot output-port getter. */
    private static final String LOAD_VERSION_SNAPSHOT_GETTER = "getOutputPortLoadVersionSnapshot";

    private ServiceVersionSnapshotGetters() {

        // Not instantiable
    }

    /**
     * Adds the version-snapshot port accessors the service's write and patch
     * defaults ask for.
     *
     * @param builder      the service being generated.
     * @param metadata     the entity metadata.
     * @param ops          the operations the service exposes.
     * @param outPortField the field holding the output port that implements the snapshot port.
     */
    static void add(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final CrudOperationSet ops,
        final String outPortField) {

        final ParameterizedTypeName snapshotPort
            = ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_LOAD_VERSION_SNAPSHOT, metadata.boxedIdType());
        final boolean hasValidators = metadata.versioned() || metadata.auditable();

        if (hasValidators && (ops.hasUpdateById() || ops.hasDeleteById())) {

            builder.addMethod(ServiceClassGenerator.buildOutputPortGetter("getOutputPortLoadVersionSnapshotForUpdate",
                snapshotPort, outPortField));
            builder.addMethod(ServiceClassGenerator.buildOutputPortGetter("getOutputPortLoadVersionSnapshotForDelete",
                snapshotPort, outPortField));
        }

        // getOutputPortLoadVersionSnapshot() must override the colliding defaults inherited from both
        // InputPortFindById and ServicePatchById whenever the service implements both — independent of
        // whether the entity has validators (the diamond exists at the type level regardless). When the
        // entity is not versioned/auditable the output port does not implement the snapshot port, so the
        // override returns null.
        final boolean diamond = ops.hasFindById() && ops.hasPatchById();

        if (hasValidators && (ops.hasPatchById() || ops.hasFindById())) {

            builder.addMethod(
                ServiceClassGenerator.buildOutputPortGetter(LOAD_VERSION_SNAPSHOT_GETTER, snapshotPort, outPortField));
        } else if (diamond) {

            builder.addMethod(MethodSpec.methodBuilder(LOAD_VERSION_SNAPSHOT_GETTER)
                .addAnnotation(Override.class)
                .addAnnotation(ProcessorClassNames.NULLABLE)
                .addModifiers(Modifier.PUBLIC)
                .returns(snapshotPort)
                .addStatement("return null")
                .build());
        }
    }
}
