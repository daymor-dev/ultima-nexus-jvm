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

import java.util.Collection;
import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.CodeBlock;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.WriteValidationGroups;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Decides how a generated controller asks Spring to validate an entity's
 * request body.
 *
 * <p>
 * The groups depend on the write operation. A replacement body ({@code PUT},
 * the bulk replace and the filtered-update template) is validated against the
 * entity's {@code @GenerateDto(validationGroups = ...)} — the default group
 * when it declares none — plus its {@code replaceGroups}; when that resolves
 * to the default group alone the body carries Jakarta's {@code @Valid},
 * otherwise Spring's {@code @Validated({groups})}. A create body
 * ({@code POST}, the sub-resource create and the bulk create) is always bound
 * through {@code @Validated}: the same base groups, then the framework's
 * {@code RequiredOnCreate} group, which checks the fields a create must carry
 * and a replacement may omit, then the entity's {@code createGroups}. Spring's
 * request-body argument resolver (servlet and reactive alike) reads
 * {@code @Validated} as the validation hints, so the body is validated against
 * exactly the listed groups. Every generator that emits a {@code @RequestBody}
 * bound to an entity's request type routes the decision through here, so the
 * groups cannot drift between the save, update, HATEOAS, security, OpenAPI,
 * asynchronous, bulk and sub-resource surfaces.
 * </p>
 *
 * {@snippet :
 *
 * ParameterSpec body = RequestBodyValidation.requestBodyParameter(metadata, DomainTypes.requestOf(metadata), "body");
 * // entity without groups: @Valid @RequestBody final CompanyRequest body
 * // entity with replaceGroups = OnReplace.class:
 * // @Validated({Default.class, OnReplace.class}) @RequestBody final CompanyRequest body
 * }
 *
 * @author Malcolm Rozé
 * @see    SpringClassNames#SPRING_VALIDATED
 * @since  0.9.0
 */
@Internal
public final class RequestBodyValidation {

    /** Annotation member name for {@code value}. */
    private static final String VALUE = "value";

    /** Group-list size at which {@code @Validated} takes the bare {@code Group.class} form. */
    private static final int SINGLE_GROUP = 1;

    private RequestBodyValidation() {

        // Not instantiable
    }

    /**
     * Returns the validation annotation for a replacement request body bound
     * to the entity's request type.
     *
     * {@snippet :
     *
     * AnnotationSpec validation = RequestBodyValidation.annotationFor(metadata);
     * }
     *
     * @param  metadata the entity metadata carrying the resolved
     *                  {@code DtoContext.validationGroups()}.
     * @return          {@code @Valid} when neither {@code validationGroups}
     *                  nor {@code replaceGroups} is declared, otherwise
     *                  {@code @Validated({groups})}.
     */
    public static AnnotationSpec annotationFor(final EntityMetadata metadata) {

        final ValidationGroupsConfig declared = metadata.dtoContext().validationGroups();

        if (declared.everyWrite().isEmpty() && declared.replace().isEmpty()) {

            return AnnotationSpec.builder(SpringClassNames.JAKARTA_VALID).build();
        }
        return validated(WriteValidationGroups.replaceGroups(declared));
    }

    /**
     * Returns a {@code final} replacement request-body parameter carrying
     * {@link #annotationFor(EntityMetadata)} followed by
     * {@code @RequestBody}.
     *
     * {@snippet :
     *
     * ClassName requestType = DomainTypes.requestOf(metadata);
     * method.addParameter(RequestBodyValidation.requestBodyParameter(metadata, requestType, "body"));
     * }
     *
     * @param  metadata the entity metadata whose validation groups apply
     *                  to the body.
     * @param  type     the request body type.
     * @param  name     the parameter name.
     * @return          the validated request-body parameter.
     */
    public static
        ParameterSpec requestBodyParameter(final EntityMetadata metadata, final TypeName type, final String name) {

        return ParameterSpec.builder(type, name, Modifier.FINAL)
            .addAnnotation(annotationFor(metadata))
            .addAnnotation(SpringWebClassNames.REQUEST_BODY)
            .build();
    }

    /**
     * Returns the validation annotation for a create request body: the
     * entity's groups of every write — the default group when it declares
     * none — then the framework's create group, so the fields a create must
     * carry are checked only here, then the entity's create-only groups.
     *
     * {@snippet :
     *
     * AnnotationSpec validation = RequestBodyValidation.createAnnotationFor(metadata);
     * // no groups declared: @Validated({Default.class, RequiredOnCreate.class})
     * // createGroups = OnCreate.class:
     * // @Validated({Default.class, RequiredOnCreate.class, OnCreate.class})
     * }
     *
     * @param  metadata the entity metadata carrying the resolved
     *                  {@code DtoContext.validationGroups()}.
     * @return          {@code @Validated} naming the create groups.
     */
    public static AnnotationSpec createAnnotationFor(final EntityMetadata metadata) {

        return validated(WriteValidationGroups.createGroups(metadata.dtoContext().validationGroups()));
    }

    /**
     * Returns a {@code final} create request-body parameter carrying
     * {@link #createAnnotationFor(EntityMetadata)} followed by
     * {@code @RequestBody}.
     *
     * {@snippet :
     *
     * method.addParameter(RequestBodyValidation.createRequestBodyParameter(metadata, requestType, "body"));
     * }
     *
     * @param  metadata the entity metadata whose validation groups apply
     *                  to the body.
     * @param  type     the request body type.
     * @param  name     the parameter name.
     * @return          the validated create request-body parameter.
     */
    public static ParameterSpec createRequestBodyParameter(
        final EntityMetadata metadata, final TypeName type, final String name) {

        return ParameterSpec.builder(type, name, Modifier.FINAL)
            .addAnnotation(createAnnotationFor(metadata))
            .addAnnotation(SpringWebClassNames.REQUEST_BODY)
            .build();
    }

    /**
     * Returns {@code @Validated(Group.class)} for a single group, or
     * {@code @Validated({A.class, B.class})} for several.
     *
     * @param  groups the fully qualified group names, never empty.
     * @return        the Spring {@code @Validated} annotation.
     */
    static AnnotationSpec validatedWithGroups(final List<String> groups) {

        return validated(groups.stream().map(ClassName::bestGuess).toList());
    }

    private static AnnotationSpec validated(final Collection<ClassName> groups) {

        final AnnotationSpec.Builder annotation = AnnotationSpec.builder(SpringClassNames.SPRING_VALIDATED);
        final CodeBlock value
            = CodeBlock.join(groups.stream().map(group -> CodeBlock.of("$T.class", group)).toList(), ", ");

        if (groups.size() == SINGLE_GROUP) {

            annotation.addMember(VALUE, "$L", value);
        } else {

            annotation.addMember(VALUE, "{$L}", value);
        }
        return annotation.build();
    }
}
