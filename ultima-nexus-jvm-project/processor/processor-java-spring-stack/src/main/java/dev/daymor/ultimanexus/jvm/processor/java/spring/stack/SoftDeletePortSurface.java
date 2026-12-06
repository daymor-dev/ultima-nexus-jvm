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

package dev.daymor.ultimanexus.jvm.processor.java.spring.stack;

import java.util.ArrayList;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.java.spring.RestoreOutputPortSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.SpringSoftDeleteClassNames;

/**
 * The port surface a restorable soft-deleting entity's blocking JDBC or jOOQ adapter fulfils on top of the delete.
 *
 * <p>
 * Both stores offer the same four things: the restore, the trash listing, the snapshot loader the restore evaluates
 * its precondition through — declared on the composed port interface because no framework port carries it — and the
 * rule that decides whether an entity gets them at all. Keeping the surface in one place is what stops one store from
 * offering a restore the other cannot serve.
 * </p>
 *
 * {@snippet :
 *
 * List<TypeName> ports = SoftDeletePortSurface.ports(metadata, ops, domainType, idType);
 * }
 *
 * @author Malcolm Rozé
 * @see    JdbcSoftDeleteEmitter
 * @see    JooqSoftDeleteEmitter
 * @since  0.9.0
 */
final class SoftDeletePortSurface {

    /** The id parameter of the restore and the snapshot loader. */
    private static final String ID_PARAM = "id";

    private SoftDeletePortSurface() {

        // Not instantiable
    }

    /**
     * Whether the entity's adapter also restores rows and lists the trash.
     *
     * @param  metadata the entity metadata.
     * @param  ops      the entity's operation set.
     * @return          {@code true} when the entity soft-deletes, is restorable and can be deleted.
     */
    static boolean restorable(final EntityMetadata metadata, final CrudOperationSet ops) {

        return metadata.softDelete() && !metadata.owned() && metadata.restorable() && ops.hasDeleteById();
    }

    /**
     * The ports the adapter fulfils on top of the delete.
     *
     * @param  metadata   the entity metadata.
     * @param  ops        the entity's operation set.
     * @param  domainType the domain type the ports speak.
     * @param  idType     the entity's id type.
     * @return            the restore and trash ports, empty when the entity is not restorable.
     */
    static List<TypeName> ports(
        final EntityMetadata metadata, final CrudOperationSet ops, final ClassName domainType, final TypeName idType) {

        if (!restorable(metadata, ops)) {

            return List.of();
        }
        final List<TypeName> ports = new ArrayList<>(2);
        ports.add(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_RESTORE_BY_ID, idType));
        ports.add(
            ParameterizedTypeName.get(SpringSoftDeleteClassNames.OUTPUT_PORT_FIND_ALL_DELETED, idType, domainType));
        return ports;
    }

    /**
     * The abstract methods the composed port interface declares beyond the framework ports it extends.
     *
     * @param  metadata the entity metadata.
     * @param  ops      the entity's operation set.
     * @return          the snapshot loader the restore evaluates its precondition through, empty when the entity is
     *                  not restorable.
     */
    static List<MethodSpec> interfaceMethods(final EntityMetadata metadata, final CrudOperationSet ops) {

        if (!restorable(metadata, ops)) {

            return List.of();
        }
        return List.of(RestoreOutputPortSupport.includingDeletedInterfaceMethod(metadata));
    }

    /**
     * The skeleton of {@code restoreById}, which the store fills with its own statement.
     *
     * @param  idType the entity's id type.
     * @return        the method builder, with the override, modifiers and id parameter in place.
     */
    static MethodSpec.Builder restoreMethod(final TypeName idType) {

        return MethodSpec.methodBuilder("restoreById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build());
    }

    /**
     * The skeleton of {@code findAllDeleted}, which the store fills with its own statement.
     *
     * @param  domainType the domain type the port speaks.
     * @return            the method builder, with the override, modifiers and return type in place.
     */
    static MethodSpec.Builder findAllDeletedMethod(final ClassName domainType) {

        return MethodSpec.methodBuilder("findAllDeleted")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.LIST, domainType));
    }

    /**
     * The skeleton of {@code loadVersionSnapshotIncludingDeleted}, which the store fills with its own statement.
     *
     * @param  idType the entity's id type.
     * @return        the method builder, with the override, modifiers, return type and id parameter in place.
     */
    static MethodSpec.Builder snapshotMethod(final TypeName idType) {

        return MethodSpec.methodBuilder("loadVersionSnapshotIncludingDeleted")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, SpringClassNames.VERSION_SNAPSHOT))
            .addParameter(ParameterSpec.builder(idType, ID_PARAM).addModifiers(Modifier.FINAL).build());
    }
}
