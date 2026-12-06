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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.functional;

import java.util.List;
import java.util.Optional;

import com.squareup.javapoet.ArrayTypeName;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.DtoMembershipResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.OwnershipTestPlan;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration.EmitterFields;

/**
 * Emits the {@code FTRequiredOnCreateTest} template-method overrides on a
 * generated FT class whose entity has a field a create must carry.
 *
 * <p>
 * The field chosen is the first non-null, non-primitive scalar the create body
 * carries: one the row cannot be stored without and no server-side step fills
 * in. The suite posts the valid create body with that field left out and
 * expects {@code 400} naming it. An entity with no such field — every field
 * optional, primitive or server-owned — has nothing to prove and gets no
 * suite.
 * </p>
 *
 * <p>
 * A field write-gated by {@code @RestrictedField} is chosen first when one is
 * required: its request component is relaxed to optional, so only the
 * create-group constraint still refuses it, and that is the constraint a
 * regression would lose. The suite posts through the happy-path client, which
 * holds every write-gated field's role, so the refusal it proves is the
 * missing field's {@code 400} and never the restriction's {@code 403}.
 * </p>
 *
 * {@snippet :
 * RequiredOnCreateAccessMethods.mixinOf(metadata, flags).ifPresent(interfaces::add);
 * RequiredOnCreateAccessMethods.addAll(typeBuilder, metadata, flags);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class RequiredOnCreateAccessMethods {

    private RequiredOnCreateAccessMethods() {

        // Not instantiable
    }

    /**
     * Returns the required-on-create suite when the entity has a field to
     * prove it with.
     *
     * @param  metadata the entity metadata
     * @param  flags    the resolved surface flags
     * @return          the mixin, or empty when it does not apply
     */
    static Optional<ClassName> mixinOf(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return requiredField(metadata, flags).map(field -> WriteContractTestClassNames.FT_REQUIRED_ON_CREATE_TEST);
    }

    /**
     * Adds the suite's override hooks when it applies; otherwise leaves the
     * builder untouched.
     *
     * @param typeBuilder the FT class builder
     * @param metadata    the entity metadata
     * @param flags       the resolved surface flags
     */
    static void addAll(
        final TypeSpec.Builder typeBuilder, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        requiredField(metadata, flags)
            .ifPresent(field -> typeBuilder.addMethod(FtOverrideMethods.stringReturn("getRequiredFieldName", field))
                .addMethod(FtOverrideMethods.stringReturn("getInputJsonMissingRequiredField",
                    FtRequestBodyEmitter.bodyObjectWithout(metadata, field))));
    }

    private static Optional<String> requiredField(final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        if (!flags.writes().hasSave()) {

            return Optional.empty();
        }
        return requiredCreateField(metadata);
    }

    /**
     * Returns the field a create must carry — a non-null scalar the create
     * body carries and no server-side step fills in — whatever endpoint
     * creates the row: the first write-gated one when there is one, otherwise
     * the first in declaration order.
     *
     * @param  metadata the entity metadata
     * @return          the required field's name, or empty when every field
     *                  is optional, primitive or server-owned
     */
    static Optional<String> requiredCreateField(final EntityMetadata metadata) {

        final OwnershipTestPlan ownership = OwnershipTestPlan.resolve(metadata);
        final List<PropertyDescriptor> required = metadata.properties()
            .stream()
            .filter(property -> isRequiredScalar(metadata, property) && !ownership.ownsField(property.fieldName()))
            .toList();
        return required.stream()
            .filter(EmitterFields::isWriteRestricted)
            .findFirst()
            .or(() -> required.stream().findFirst())
            .map(PropertyDescriptor::fieldName);
    }

    private static boolean isRequiredScalar(final EntityMetadata metadata, final PropertyDescriptor property) {

        return EmitterFields.isWritableBodyScalar(metadata, property)
            && !DtoMembershipResolver.isServerManaged(property)
            && !property.isNullable()
            && !property.type().isPrimitive()
            && !property.isEmbeddable()
            && !property.isAutoEmbeddable()
            && !(property.type() instanceof ParameterizedTypeName)
            && !(property.type() instanceof ArrayTypeName)
            && FtSampleValue.jsonValue(property, metadata.propertyCatalog()) != null;
    }
}
