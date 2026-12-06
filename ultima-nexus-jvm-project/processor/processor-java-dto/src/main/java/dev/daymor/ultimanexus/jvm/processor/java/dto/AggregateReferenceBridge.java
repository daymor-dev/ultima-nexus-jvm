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

package dev.daymor.ultimanexus.jvm.processor.java.dto;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

/**
 * How a generated entity mapper converts a to-one reference between a related domain model and the typed id reference
 * a store holds it as, as Spring Data JDBC does for an association across an aggregate boundary.
 *
 * <p>
 * The reference names one row and nothing more, so reading it back yields the related model carrying that row's id
 * alone, and writing it takes the id off the related model. Resolving the rest of the related row is a second,
 * explicit read, which is the point of the backend.
 * </p>
 *
 * {@snippet :
 *
 * new AggregateReferenceBridge(dockModel, aggregateReference, dockEntity, uuid);
 * }
 *
 * @param  modelType     the related domain model the entity's domain holds.
 * @param  referenceType the generic-free type of the reference the store holds, {@code AggregateReference}.
 * @param  entityType    the related entity the reference points at.
 * @param  idType        the boxed type of the related row's id.
 * @author               Malcolm Rozé
 * @see                  MapperInterfaceGenerator#withAggregateReferences(java.util.List)
 * @since                0.9.0
 */
public record AggregateReferenceBridge(
    ClassName modelType, ClassName referenceType, ClassName entityType, TypeName idType) {

    /**
     * Returns the {@code default} method converting the related model to the typed id reference.
     *
     * <p>
     * The id alone names the row: a model without an id names none.
     * </p>
     *
     * @return the conversion method.
     */
    MethodSpec referenceFromModel() {

        return MethodSpec.methodBuilder("map")
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(typedReference())
            .addParameter(modelType, MapperInterfaceGenerator.SOURCE_PARAM)
            .beginControlFlow("if ($N == null || $N.getId() == null)", MapperInterfaceGenerator.SOURCE_PARAM,
                MapperInterfaceGenerator.SOURCE_PARAM)
            .addStatement(MapperInterfaceGenerator.RETURN_NULL)
            .endControlFlow()
            .addStatement("return $T.to($N.getId())", referenceType, MapperInterfaceGenerator.SOURCE_PARAM)
            .build();
    }

    /**
     * Returns the {@code default} method converting the typed id reference to the related model carrying its id.
     *
     * @return the conversion method.
     */
    MethodSpec modelFromReference() {

        return MethodSpec.methodBuilder("map")
            .addModifiers(Modifier.PUBLIC, Modifier.DEFAULT)
            .returns(modelType)
            .addParameter(typedReference(), MapperInterfaceGenerator.SOURCE_PARAM)
            .beginControlFlow(MapperInterfaceGenerator.NULL_GUARD, MapperInterfaceGenerator.SOURCE_PARAM)
            .addStatement(MapperInterfaceGenerator.RETURN_NULL)
            .endControlFlow()
            .addStatement("return $T.builder().id($N.getId()).build()", modelType,
                MapperInterfaceGenerator.SOURCE_PARAM)
            .build();
    }

    private TypeName typedReference() {

        return ParameterizedTypeName.get(referenceType, entityType, idType);
    }
}
