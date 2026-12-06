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
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Emits the restore delegation methods on a generated output port for a
 * restorable soft-delete entity.
 *
 * <p>
 * The output port delegates {@code restoreById} to the generated
 * repository's native marker-clearing update, and exposes a
 * {@code loadVersionSnapshotIncludingDeleted} that maps the repository's
 * soft-delete-aware load to a {@code VersionSnapshot} so the service can
 * evaluate a conditional-restore precondition against a row hidden from
 * every ordinary read. Kept out of {@code OutputPortClassGenerator} so
 * that generator's complexity does not grow with the restore surface.
 * </p>
 *
 * {@snippet :
 *
 * RestoreOutputPortSupport.addRestoreDelegationMethods(builder, metadata, "draftRepository");
 * }
 *
 * @author Malcolm Rozé
 * @see    OutputPortClassGenerator
 * @since  0.9.0
 */
@Internal
public final class RestoreOutputPortSupport {

    /** Source-literal for an absent snapshot component when a validator flag is off. */
    private static final String NULL_COMPONENT = "null";

    /** The id parameter name. */
    private static final String ID_PARAM = "id";

    /** The soft-delete-aware snapshot-loader method name. */
    private static final String SNAPSHOT_LOADER = "loadVersionSnapshotIncludingDeleted";

    private RestoreOutputPortSupport() {

        // Not instantiable
    }

    /**
     * Adds the {@code restoreById} delegation and the soft-delete-aware
     * snapshot loader to the output port.
     *
     * @param builder   the output port type being built.
     * @param metadata  the entity metadata.
     * @param repoField the injected repository field name to delegate to.
     */
    static void addRestoreDelegationMethods(
        final TypeSpec.Builder builder, final EntityMetadata metadata, final String repoField) {

        builder.addMethod(MethodSpec.methodBuilder("restoreById")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(void.class)
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement("$N.restoreById(id)", repoField)
            .build());
        builder.addMethod(MethodSpec.methodBuilder(SNAPSHOT_LOADER)
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, SpringClassNames.VERSION_SNAPSHOT))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .addStatement(snapshotMapper(metadata), repoField, SpringClassNames.VERSION_SNAPSHOT)
            .build());
        final TypeName deletedList = ParameterizedTypeName.get(SpringClassNames.LIST, metadata.entityTypeName());
        builder.addMethod(MethodSpec.methodBuilder("findAllDeleted")
            .addAnnotation(Override.class)
            .addModifiers(Modifier.PUBLIC)
            .returns(deletedList)
            .addStatement("return $N.findAllDeleted()", repoField)
            .build());
    }

    /**
     * Returns the abstract {@code loadVersionSnapshotIncludingDeleted}
     * signature the composed port interface must declare so the generated
     * service — which injects the interface — can reference it. It is not
     * carried by any framework output-port interface, so the restorable
     * adapter declares it directly and the interface mirrors it.
     *
     * @param  metadata the entity metadata.
     * @return          the abstract snapshot-loader method.
     */
    public static MethodSpec includingDeletedInterfaceMethod(final EntityMetadata metadata) {

        return MethodSpec.methodBuilder(SNAPSHOT_LOADER)
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(ParameterizedTypeName.get(SpringClassNames.OPTIONAL, SpringClassNames.VERSION_SNAPSHOT))
            .addParameter(ParameterSpec.builder(metadata.boxedIdType(), ID_PARAM).addModifiers(Modifier.FINAL).build())
            .build();
    }

    private static String snapshotMapper(final EntityMetadata metadata) {

        String versionExpr = NULL_COMPONENT;

        if (metadata.versioned()) {

            versionExpr = "entity.getVersion()";
        }

        String lastModifiedExpr = NULL_COMPONENT;

        if (metadata.auditable()) {

            lastModifiedExpr = "entity.getLastModifiedAt()";
        }
        return "return $N.findByIdIncludingDeleted(id).map(entity -> new $T("
            + versionExpr
            + ", "
            + lastModifiedExpr
            + "))";
    }
}
