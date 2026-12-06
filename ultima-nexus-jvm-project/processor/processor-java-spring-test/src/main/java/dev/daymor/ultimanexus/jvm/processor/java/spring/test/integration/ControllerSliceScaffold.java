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

package dev.daymor.ultimanexus.jvm.processor.java.spring.test.integration;

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.NamingConventions;
import dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerCollaborator;
import dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerCollaboratorResolver;
import dev.daymor.ultimanexus.jvm.processor.common.controller.ControllerShapeInputs;
import dev.daymor.ultimanexus.jvm.processor.common.export.ExportConfigResolver;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.ControllerSurfaceFlags;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.EmitterSupport;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames;
import dev.daymor.ultimanexus.jvm.processor.java.spring.test.TestEntityMetadataResolver;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * The scaffold every generated {@code @WebMvcTest} slice of an entity's
 * {@code {Entity}Controller} shares: the slice annotations, the autowired
 * {@code MockMvc}, and one {@code @MockitoBean} per constructor collaborator.
 *
 * <p>
 * The collaborator set is resolved through the shared
 * {@code ControllerCollaboratorResolver} — the same resolver the controller
 * generator consumes — so the slice mocks exactly the beans the controller's
 * constructor requires and the slice context starts. The slice runs with the
 * security filter chain disabled: it verifies the web binding, while access
 * control is covered end to end by the generated functional test.
 * </p>
 *
 * {@snippet :
 *
 * ControllerSliceScaffold scaffold = ControllerSliceScaffold.of(element, metadata, flags);
 *
 * CodeBlock javadoc = CodeBlock.of("Aggregate slice of {@link $T}.\n", scaffold.controllerType());
 *
 * TypeSpec.Builder slice = scaffold.sliceClass("CompanyAggregateControllerIT", javadoc, processor, profile);
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ControllerSliceScaffold {

    /** Field name of the autowired MockMvc. */
    static final String MOCK_MVC_FIELD = "mockMvc";

    /** Suffix of the generated controller. */
    private static final String CONTROLLER_SUFFIX = "Controller";

    /** Sub-package (under the source package) hosting the generated DTO types and mapper. */
    private static final String DTO_SUBPACKAGE = ".dto";

    /** Suffix of the per-entity HATEOAS DTO mapper, injected only under HATEOAS in a non-NONE topology. */
    private static final String DTO_MAPPER_SUFFIX = "DtoMapper";

    /** Suffix of the per-entity HATEOAS link builder. */
    private static final String LINK_BUILDER_SUFFIX = "LinkBuilder";

    /** Suffix of the input adapter. */
    private static final String INPUT_ADAPTER_SUFFIX = "InputAdapter";

    /** Suffix forming the merge-DTO parser qualifier bean name. */
    private static final String MERGE_DTO_PARSER_BEAN_SUFFIX = "MergeDtoPatchParser";

    /** Field name of the mocked framework exception-advice dependency. */
    private static final String EXCEPTION_FACTORY_FIELD = "validationProblemDetailFactory";

    /** The entity whose controller is sliced. */
    private final EntityMetadata metadata;

    /** The shape the controller's constructor was generated from. */
    private final ControllerShapeInputs inputs;

    private ControllerSliceScaffold(final EntityMetadata entityMetadata, final ControllerShapeInputs shapeInputs) {

        this.metadata = entityMetadata;
        this.inputs = shapeInputs;
    }

    /**
     * Resolves the scaffold for an entity's controller.
     *
     * @param  element  the entity source element, used to resolve the
     *                  {@code NONE}-vs-other DTO mode and the export
     *                  declaration that shape the constructor
     * @param  metadata the entity metadata
     * @param  flags    the resolved controller surface flags
     * @return          the scaffold
     */
    static ControllerSliceScaffold of(
        final SourceType element, final EntityMetadata metadata, final ControllerSurfaceFlags flags) {

        return new ControllerSliceScaffold(metadata, shapeInputs(metadata, flags,
            TestEntityMetadataResolver.isNoneDtoMode(element), ExportConfigResolver.resolve(element).isEnabled()));
    }

    /**
     * The generated controller under test.
     *
     * @return the controller type
     */
    ClassName controllerType() {

        return ClassName.get(metadata.packageName(), metadata.entitySimpleName() + CONTROLLER_SUFFIX);
    }

    /**
     * The field name of the mocked input adapter the controller delegates to.
     *
     * @return the field name
     */
    String inputAdapterField() {

        return NamingConventions.decapitalize(inputs.inputAdapterType().simpleName());
    }

    /**
     * Starts the slice class: the slice annotations, the autowired
     * {@code MockMvc} and every collaborator mock.
     *
     * @param  className     the generated test class name
     * @param  javadoc       the class Javadoc
     * @param  processorName the {@code @Generated} value
     * @param  profile       the resolved test profile
     * @return               the class builder, ready for its test methods
     */
    TypeSpec.Builder sliceClass(
        final String className, final CodeBlock javadoc, final String processorName,
        final GenerateTestsConfig.TestProfileConfig profile) {

        final TypeSpec.Builder typeBuilder = TypeSpec.classBuilder(className)
            .addJavadoc(javadoc)
            .addModifiers(Modifier.PUBLIC, Modifier.FINAL)
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.WEB_MVC_TEST)
                .addMember("controllers", "$T.class", controllerType())
                .build())
            .addAnnotation(AnnotationSpec.builder(SpringTestClassNames.AUTO_CONFIGURE_MOCK_MVC)
                .addMember("addFilters", "$L", false)
                .build())
            .addAnnotation(EmitterSupport.generatedAnnotation(processorName));
        EmitterSupport.applyProfile(typeBuilder, EmitterSupport.TestTier.INTEGRATION, profile);

        typeBuilder.addField(FieldSpec.builder(SpringTestClassNames.MOCK_MVC, MOCK_MVC_FIELD, Modifier.PRIVATE)
            .addAnnotation(SpringTestClassNames.AUTOWIRED)
            .build());

        for (final ControllerCollaborator collaborator: ControllerCollaboratorResolver.resolve(inputs)) {

            typeBuilder.addField(FieldSpec.builder(collaborator.type(), collaborator.fieldName(), Modifier.PRIVATE)
                .addAnnotation(mockitoBean(collaborator))
                .build());
        }
        return typeBuilder.addField(FieldSpec
            .builder(SpringTestClassNames.VALIDATION_PROBLEM_DETAIL_FACTORY, EXCEPTION_FACTORY_FIELD, Modifier.PRIVATE)
            .addAnnotation(SpringTestClassNames.MOCKITO_BEAN_ANNOTATION)
            .build());
    }

    private static AnnotationSpec mockitoBean(final ControllerCollaborator collaborator) {

        final AnnotationSpec.Builder annotation = AnnotationSpec.builder(SpringTestClassNames.MOCKITO_BEAN_ANNOTATION);

        if (collaborator.qualifierBean() != null) {

            annotation.addMember("name", "$S", collaborator.qualifierBean());
        }
        return annotation.build();
    }

    private static ControllerShapeInputs shapeInputs(
        final EntityMetadata metadata, final ControllerSurfaceFlags flags, final boolean noneMode,
        final boolean exportEnabled) {

        final String pkg = metadata.packageName();
        final String simpleName = metadata.entitySimpleName();
        final boolean hateoas = flags.behaviour().isHateoasEnabled();
        // The controller injects the on-the-fly projection beans only over JPA, whose Criteria queries they build,
        // so the slice mocks them only there: on another store no such bean exists to stand in for.
        final boolean queryEnabled = metadata.adapterPlan().hasJpaOutput()
            && (flags.queries().hasQuerySurface()
                || metadata.operations().hasCount()
                || metadata.operations().hasAggregate());
        final ClassName dtoMapperType;

        if (hateoas && !noneMode) {

            dtoMapperType = ClassName.get(metadata.sourceTypeName().packageName() + DTO_SUBPACKAGE,
                simpleName + DTO_MAPPER_SUFFIX);
        } else {

            dtoMapperType = null;
        }
        return new ControllerShapeInputs(pkg, simpleName, ClassName.get(pkg, simpleName + INPUT_ADAPTER_SUFFIX),
            metadata.entityTypeName(), NamingConventions.decapitalize(simpleName) + MERGE_DTO_PARSER_BEAN_SUFFIX,
            ClassName.get(pkg, simpleName + LINK_BUILDER_SUFFIX), dtoMapperType,
            flags.writes().hasPatchById() || flags.bulk().hasFilteredPatch(), flags.bulk().hasAny(),
            flags.bulk().hasBulkPatch(), queryEnabled, flags.queries().hasFilterable(), false, hateoas,
            metadata.actions(), false, List.of(), exportEnabled, SpringTestControllerCollaboratorTypes.carrier());
    }
}
