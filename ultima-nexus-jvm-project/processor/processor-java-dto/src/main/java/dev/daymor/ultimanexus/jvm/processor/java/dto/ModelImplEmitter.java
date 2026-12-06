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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.extract.SourcePropertyReader;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceAnnotations;
import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceDtoConfigReader;
import dev.daymor.ultimanexus.jvm.processor.common.spi.EntityGenerationExtensions;
import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Emits the instantiable model implementation for a declaration that is not
 * instantiable on its own, independently of the source language.
 *
 * <p>
 * An interface or abstract class needs a concrete subtype so the mapper layer
 * has a constructor to call; a record or concrete class already is one and is
 * skipped. Holding that decision and the naming resolution here lets each
 * front end contribute only its discovery, so the model class a consumer gets
 * is the same whichever language declared the type.
 * </p>
 *
 * {@snippet :
 *
 * ModelImplEmitter emitter = new ModelImplEmitter(processorName);
 *
 * emitter.emit(type, environment);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ModelImplEmitter {

    /** The package every framework annotation is declared in. */
    private static final String ANNOTATION_PACKAGE = "dev.daymor.ultimanexus.jvm.annotation";

    /** Package prefixes to exclude from annotation propagation. */
    private static final Set<String> EXCLUDED_PACKAGES = Set.of("lombok", ANNOTATION_PACKAGE);

    /** A model implementation carries every property, so no parent is excluded. */
    private static final String NO_PARENT_EXCLUSION = "";

    /** A model implementation carries every property, so no field is excluded. */
    private static final Set<String> NO_FIELD_EXCLUSIONS = Set.of();

    /** The interface a contract takes its identity from. */
    private static final String IDENTIFIABLE_QUALIFIED_NAME
        = "dev.daymor.ultimanexus.jvm.domain.identifiable.Identifiable";

    /** The identity property name. */
    private static final String ID_FIELD_NAME = "id";

    /** The name recorded in the generated {@code @Generated} annotation. */
    private final String processorClassName;

    /**
     * Creates an emitter attributing its output to the given processor.
     *
     * @param generatingProcessorName the fully qualified name of the front end
     *                                that drives this emitter
     */
    public ModelImplEmitter(final String generatingProcessorName) {

        this.processorClassName = generatingProcessorName;
    }

    /**
     * Emits the model implementation for one declaration, when the declaration
     * needs one.
     *
     * <p>
     * Records and concrete classes are already instantiable, so they produce
     * nothing.
     * </p>
     *
     * @param type              the annotated declaration
     * @param sourceEnvironment the host compiler services
     */
    public void emit(final SourceType type, final SourceEnvironment sourceEnvironment) {

        final SourceKind sourceKind = SourceKind.resolve(type);

        if (sourceKind != SourceKind.INTERFACE && sourceKind != SourceKind.ABSTRACT_CLASS) {

            return;
        }
        final DtoNamingConfig naming = SourceDtoConfigReader.readNaming(type);
        final String sourcePackage = type.packageName();
        final String simpleName = type.simpleName();

        final List<PropertyDescriptor> properties = withInheritedId(type, SourcePropertyReader.read(type,
            NO_PARENT_EXCLUSION, NO_FIELD_EXCLUSIONS, EXCLUDED_PACKAGES, EntityGenerationExtensions.empty()));

        final ModelImplGenerator generator = new ModelImplGenerator(resolveGeneratedPackage(sourcePackage, naming),
            simpleName + naming.suffixes().model(), ClassName.get(sourcePackage, simpleName), sourceKind, properties,
            processorClassName);

        sourceEnvironment.output().write(generator.generate(), type);
    }

    /**
     * Prepends the identity property when the contract inherits it.
     *
     * <p>
     * A declaration's own members do not include what a supertype contributes,
     * so an interface taking its identity from {@code Identifiable} declares no
     * id of its own. The implementation still has to satisfy that accessor, so
     * the property is restored here — in first position, because identity leads
     * the generated constructor.
     * </p>
     *
     * @param  type     the declaration whose identity is resolved
     * @param  declared the properties the declaration states itself
     * @return          the properties to generate, identity first
     */
    private static
        List<PropertyDescriptor> withInheritedId(final SourceType type, final List<PropertyDescriptor> declared) {

        final boolean alreadyPresent
            = declared.stream().anyMatch(property -> ID_FIELD_NAME.equals(property.fieldName()));

        if (alreadyPresent) {

            return declared;
        }
        final TypeName idType = SourceAnnotations.resolveIdType(type, IDENTIFIABLE_QUALIFIED_NAME, ID_FIELD_NAME);

        if (idType == null) {

            return declared;
        }
        final List<PropertyDescriptor> withId = new ArrayList<>(declared.size() + 1);

        withId.add(new PropertyDescriptor(ID_FIELD_NAME, idType, List.of(), false, false, false, null));
        withId.addAll(declared);
        return Collections.unmodifiableList(withId);
    }

    private static String resolveGeneratedPackage(final String sourcePackage, final DtoNamingConfig naming) {

        final String modelSubPackage = naming.packages().model();

        if (modelSubPackage.isEmpty()) {

            return sourcePackage;
        }
        return sourcePackage + "." + modelSubPackage;
    }
}
