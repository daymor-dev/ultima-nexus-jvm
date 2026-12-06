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

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;

/**
 * How a generated mapper converts a to-one reference to a versioned entity that it carries nested inside its own
 * type.
 *
 * <p>
 * A nested conversion that MapStruct derives by itself maps every property of the related type, and the related
 * type's {@code version} has no source on the other side, which the mapper configuration reports as an unmapped
 * target. The mapper therefore declares the conversion itself. Towards a response record the version is read from the
 * {@code VersionLedger} for the very instance being converted, as the related type's own mapper does; towards an
 * entity it is left out, because the nested row is a read-only reference and the owner never writes it back.
 * Reading the entity into the domain model, the related row's version is recorded against the nested instance the
 * mapper builds, so a response mapper can publish it.
 * </p>
 *
 * {@snippet :
 *
 * new NestedVersionedReference(dockModel, dockResponse, NestedVersionedReference.Handling.PUBLISH);
 * }
 *
 * @param  sourceType the type of the related value the mapper converts from.
 * @param  targetType the type it converts to; for {@link Handling#LEAVE_OUT} and {@link Handling#PUBLISH} it declares a
 *                    {@code version} property.
 * @param  handling   what the mapper does with the version.
 * @author            Malcolm Rozé
 * @see               VersionPublishing
 * @since             0.9.0
 */
public record NestedVersionedReference(TypeName sourceType, TypeName targetType, Handling handling) {

    /** What a mapper does with the version of a related versioned entity. */
    public enum Handling {

        /** The converted entity gets no version: the nested row is never written back. */
        LEAVE_OUT,

        /** The converted response gets the version recorded for the instance converted. */
        PUBLISH,

        /** The version of the entity read is recorded against the model instance built from it. */
        RECORD
    }

    /** The mapping target naming the version property. */
    private static final String VERSION = "version";

    /**
     * Returns the abstract conversion method.
     *
     * @return the method MapStruct implements and then selects for the nested property.
     */
    MethodSpec method() {

        if (handling == Handling.RECORD) {

            return VersionPublishing.recorder("record" + simpleName(sourceType) + "Version", sourceType, targetType);
        }
        final AnnotationSpec.Builder mapping
            = AnnotationSpec.builder(DtoClassNames.MAPPING).addMember("target", "$S", VERSION);

        if (handling == Handling.PUBLISH) {

            mapping.addMember("expression", "$S", VersionPublishing.ledgerLookup());
        } else {

            mapping.addMember("ignore", "$L", true);
        }
        return MethodSpec.methodBuilder("to" + simpleName(targetType))
            .addModifiers(Modifier.PUBLIC, Modifier.ABSTRACT)
            .returns(targetType)
            .addParameter(sourceType, MapperInterfaceGenerator.SOURCE_PARAM)
            .addAnnotation(mapping.build())
            .build();
    }

    private static String simpleName(final TypeName type) {

        if (type instanceof final ClassName className) {

            return className.simpleName();
        }
        return type.toString().replaceAll("\\W", "");
    }
}
