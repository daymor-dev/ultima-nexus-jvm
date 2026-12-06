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

import java.util.Arrays;
import java.util.List;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoConfig;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.DtoNamingConfig;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.ValidationGroupsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.caching.CachedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.event.EventsConfig;
import dev.daymor.ultimanexus.jvm.processor.common.logging.LoggedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.observability.ObservedConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for {@link RequestBodyValidation}: the groups each write
 * operation's request body is validated against.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class RequestBodyValidationTest {

    /** A group every write is validated against. */
    private static final String DRAFT_CHECKS = "com.example.groups.DraftChecks";

    /** A second group every write is validated against. */
    private static final String AUDIT_CHECKS = "com.example.groups.AuditChecks";

    /** A group only a create is validated against. */
    private static final String ON_CREATE = "com.example.groups.OnCreate";

    /** A group only a replacement is validated against. */
    private static final String ON_REPLACE = "com.example.groups.OnReplace";

    /** The Bean Validation default group FQN. */
    private static final String DEFAULT_GROUP = "jakarta.validation.groups.Default";

    /** The framework's create group FQN. */
    private static final String REQUIRED_ON_CREATE
        = "dev.daymor.ultimanexus.jvm.application.contract.writable.RequiredOnCreate";

    /** The {@code @Validated} member naming the groups. */
    private static final String VALUE_MEMBER = "value";

    /** The class-literal suffix of a rendered group. */
    private static final String CLASS_SUFFIX = ".class";

    /** The request-body parameter name. */
    private static final String BODY_PARAM = "body";

    /** The request body type the parameter is bound to. */
    private static final ClassName REQUEST_TYPE = ClassName.get("com.example", "CompanyRequest");

    @Test
    void shouldReturnJakartaValidOnReplaceWhenNoGroupsConfigured() {

        final AnnotationSpec annotation = RequestBodyValidation.annotationFor(metadata(ValidationGroupsConfig.NONE));

        assertThat(annotation.type).isEqualTo(SpringClassNames.JAKARTA_VALID);
        assertThat(annotation.members).isEmpty();
    }

    @Test
    void shouldValidateEveryWriteGroupsOnReplaceWhenOnlyEveryWriteGroupsConfigured() {

        final AnnotationSpec annotation = RequestBodyValidation
            .annotationFor(metadata(groups(List.of(DRAFT_CHECKS, AUDIT_CHECKS), List.of(), List.of())));

        assertThat(annotation.type).isEqualTo(SpringClassNames.SPRING_VALIDATED);
        assertThat(groupsOf(annotation)).containsExactly(DRAFT_CHECKS, AUDIT_CHECKS);
    }

    @Test
    void shouldRenderBareGroupOnReplaceWhenExactlyOneGroupApplies() {

        final AnnotationSpec annotation
            = RequestBodyValidation.annotationFor(metadata(groups(List.of(DRAFT_CHECKS), List.of(), List.of())));

        assertThat(annotation.members.get(VALUE_MEMBER)).singleElement().hasToString(DRAFT_CHECKS + CLASS_SUFFIX);
    }

    @Test
    void shouldAddReplaceGroupsToDefaultOnReplaceWhenNoEveryWriteGroupsConfigured() {

        final AnnotationSpec annotation
            = RequestBodyValidation.annotationFor(metadata(groups(List.of(), List.of(ON_CREATE), List.of(ON_REPLACE))));

        assertThat(groupsOf(annotation)).containsExactly(DEFAULT_GROUP, ON_REPLACE);
    }

    @Test
    void shouldAddReplaceGroupsToEveryWriteGroupsOnReplaceWithoutAnyCreateGroup() {

        final AnnotationSpec annotation = RequestBodyValidation
            .annotationFor(metadata(groups(List.of(DRAFT_CHECKS), List.of(ON_CREATE), List.of(ON_REPLACE))));

        assertThat(groupsOf(annotation)).containsExactly(DRAFT_CHECKS, ON_REPLACE)
            .doesNotContain(ON_CREATE, REQUIRED_ON_CREATE);
    }

    @Test
    void shouldKeepJakartaValidOnReplaceWhenOnlyCreateGroupsConfigured() {

        final AnnotationSpec annotation
            = RequestBodyValidation.annotationFor(metadata(groups(List.of(), List.of(ON_CREATE), List.of())));

        assertThat(annotation.type).isEqualTo(SpringClassNames.JAKARTA_VALID);
    }

    @Test
    void shouldPlaceValidationBeforeRequestBodyWhenBuildingTheReplaceParameter() {

        final ParameterSpec parameter = RequestBodyValidation.requestBodyParameter(
            metadata(groups(List.of(DRAFT_CHECKS), List.of(), List.of())), REQUEST_TYPE, BODY_PARAM);

        assertThat(parameter.annotations).extracting(annotation -> annotation.type)
            .containsExactly(SpringClassNames.SPRING_VALIDATED, SpringWebClassNames.REQUEST_BODY);
        assertThat(parameter.type).isEqualTo(REQUEST_TYPE);
        assertThat(parameter.name).isEqualTo(BODY_PARAM);
    }

    @Test
    void shouldValidateDefaultAndRequiredOnCreateOnCreateWhenNoGroupsConfigured() {

        final AnnotationSpec annotation
            = RequestBodyValidation.createAnnotationFor(metadata(ValidationGroupsConfig.NONE));

        assertThat(annotation.type).isEqualTo(SpringClassNames.SPRING_VALIDATED);
        assertThat(groupsOf(annotation)).containsExactly(DEFAULT_GROUP, REQUIRED_ON_CREATE);
    }

    @Test
    void shouldReplaceDefaultWithEveryWriteGroupsOnCreateWhenEveryWriteGroupsConfigured() {

        final AnnotationSpec annotation
            = RequestBodyValidation.createAnnotationFor(metadata(groups(List.of(DRAFT_CHECKS), List.of(), List.of())));

        assertThat(groupsOf(annotation)).containsExactly(DRAFT_CHECKS, REQUIRED_ON_CREATE);
    }

    @Test
    void shouldAppendCreateGroupsAfterRequiredOnCreateOnCreateWithoutAnyReplaceGroup() {

        final AnnotationSpec annotation = RequestBodyValidation
            .createAnnotationFor(metadata(groups(List.of(), List.of(ON_CREATE), List.of(ON_REPLACE))));

        assertThat(groupsOf(annotation)).containsExactly(DEFAULT_GROUP, REQUIRED_ON_CREATE, ON_CREATE)
            .doesNotContain(ON_REPLACE);
    }

    @Test
    void shouldListGroupOnceOnCreateWhenDeclaredForEveryWriteAndForCreate() {

        final AnnotationSpec annotation = RequestBodyValidation
            .createAnnotationFor(metadata(groups(List.of(DRAFT_CHECKS), List.of(DRAFT_CHECKS, ON_CREATE), List.of())));

        assertThat(groupsOf(annotation)).containsExactly(DRAFT_CHECKS, REQUIRED_ON_CREATE, ON_CREATE);
    }

    @Test
    void shouldPlaceCreateValidationBeforeRequestBodyWhenBuildingTheCreateParameter() {

        final ParameterSpec parameter = RequestBodyValidation
            .createRequestBodyParameter(metadata(ValidationGroupsConfig.NONE), REQUEST_TYPE, BODY_PARAM);

        assertThat(parameter.annotations).extracting(annotation -> annotation.type)
            .containsExactly(SpringClassNames.SPRING_VALIDATED, SpringWebClassNames.REQUEST_BODY);
    }

    private static ValidationGroupsConfig groups(
        final List<String> everyWrite, final List<String> create, final List<String> replace) {

        return new ValidationGroupsConfig(everyWrite, create, replace);
    }

    private static EntityMetadata metadata(final ValidationGroupsConfig groups) {

        final DtoConfig dtoConfig = new DtoConfig(DtoConfig.Mode.SPLIT, DtoConfig.UserSuppliedClasses.NONE, groups);
        final DtoContext context = new DtoContext(dtoConfig, DtoNamingConfig.DEFAULT, SecurityConfig.disabled(),
            ObservedConfig.disabled(), LoggedConfig.disabled(), CachedConfig.disabled(), EventsConfig.disabled());
        return GeneratorTestHelper.metadataWithOpsAndDtoContext(CrudOperationSet.all(), context);
    }

    private static List<String> groupsOf(final AnnotationSpec annotation) {

        final String rendered = annotation.members.get(VALUE_MEMBER).getFirst().toString();
        final String list = rendered.replace("{", "").replace("}", "");
        return Arrays.stream(list.split(",")).map(String::strip).map(group -> group.replace(CLASS_SUFFIX, "")).toList();
    }
}
