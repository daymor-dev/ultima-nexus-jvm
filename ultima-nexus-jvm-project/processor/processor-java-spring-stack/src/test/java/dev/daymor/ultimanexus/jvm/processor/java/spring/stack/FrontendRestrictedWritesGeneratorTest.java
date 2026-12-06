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
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;
import org.junit.jupiter.api.Test;

import dev.daymor.ultimanexus.jvm.annotation.BulkDeliverySemantic;
import dev.daymor.ultimanexus.jvm.annotation.CrudOperation;
import dev.daymor.ultimanexus.jvm.annotation.MaskStrategy;
import dev.daymor.ultimanexus.jvm.processor.common.CrudOperationSet;
import dev.daymor.ultimanexus.jvm.processor.common.DtoContext;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.InheritanceInfo;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceConfig;
import dev.daymor.ultimanexus.jvm.processor.common.PersistenceFlags;
import dev.daymor.ultimanexus.jvm.processor.common.PropertyDescriptor;
import dev.daymor.ultimanexus.jvm.processor.common.SourceKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.AdapterPlan;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.FrontendDirective;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.InputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.adapter.OutputAdapterKind;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.security.RestrictedFieldConfig;
import dev.daymor.ultimanexus.jvm.processor.common.security.SecurityConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests that the generated Vaadin form and htmx controller follow an entity's
 * write-restricted fields: the per-viewer rendering they ask for and the
 * server-side check each write runs before reaching the service.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
class FrontendRestrictedWritesGeneratorTest {

    /** The identifier type. */
    private static final ClassName UUID_TYPE = ClassName.get("java.util", "UUID");

    /** The entity package. */
    private static final String PACKAGE_NAME = "com.example.payroll";

    /** The entity simple name. */
    private static final String ENTITY_NAME = "Payroll";

    /** The write-restricted, required field. */
    private static final String SALARY = "salary";

    /** The restriction constant a restricted view declares. */
    private static final String RULE = "RESTRICTED_WRITES = RestrictedFieldWrites.of(List.of("
        + "new RestrictedFieldWrite(\"salary\", Set.of(\"PAYROLL\"), true)))";

    /** The Vaadin form view. */
    private static final String FORM_VIEW = "PayrollFormView";

    /** The htmx controller. */
    private static final String CONTROLLER = "PayrollHtmxController";

    /** The write-kind type as a method body spells it, fully qualified. */
    private static final String WRITE_KIND = "dev.daymor.ultimanexus.jvm.application.contract.security.WriteKind";

    /** The check a restricted htmx write runs, up to its write kind. */
    private static final String ENFORCE = "HtmxRestrictedWrites.enforce(RESTRICTED_WRITES, viewers.currentViewer(), ";

    /** The form description a restricted htmx form receives, up to its write kind. */
    private static final String ATTRIBUTES
        = "HtmxRestrictedWrites.formAttributes(RESTRICTED_WRITES, viewers.currentViewer(), ";

    /** The htmx controller's create handler. */
    private static final String CREATE = "create";

    /** The injected viewer source. */
    private static final String VIEWER_SOURCE = "UiViewerSource viewers";

    @Test
    void shouldHandTheVaadinFormItsViewerAndTheRestriction() {

        final String form = generated(true, FORM_VIEW).toString();

        assertThat(form).contains(VIEWER_SOURCE)
            .contains(RULE)
            .contains("enableRestrictedWrites(new RestrictedFormGate(viewers.currentViewer(), RESTRICTED_WRITES))")
            .contains(".salary(values.get(\"salary\") == null || values.get(\"salary\").isBlank() ? null : "
                + "new BigDecimal(values.get(\"salary\")))");
    }

    @Test
    void shouldCheckEveryHtmxWriteBeforeItReachesTheService() {

        final TypeSpec controller = generated(true, CONTROLLER).typeSpec;
        final String create = method(controller, CREATE).code.toString();
        final String update = method(controller, "update").code.toString();

        assertThat(create.indexOf(ENFORCE + WRITE_KIND + ".CREATE")).as("create checked before the save")
            .isNotNegative()
            .isLessThan(create.indexOf("delegate.save("));
        assertThat(update.indexOf(ENFORCE + WRITE_KIND + ".REPLACE")).as("update checked before the write")
            .isNotNegative()
            .isLessThan(update.indexOf("delegate.updateById("));
        assertThat(create).contains("case \"salary\" -> salary;");
    }

    @Test
    void shouldAcceptAnAbsentRestrictedParameterFromViewerTheInputIsHiddenFrom() {

        final ParameterSpec salary = method(generated(true, CONTROLLER).typeSpec, CREATE).parameters.stream()
            .filter(parameter -> SALARY.equals(parameter.name))
            .findFirst()
            .orElseThrow();

        assertThat(salary.annotations).extracting(AnnotationSpec::toString)
            .contains("@org.springframework.web.bind.annotation.RequestParam(value = \"salary\", required = false)",
                "@" + ProcessorClassNames.NULLABLE.canonicalName());
    }

    @Test
    void shouldDescribeTheRestrictedInputsToEachHtmxForm() {

        final TypeSpec controller = generated(true, CONTROLLER).typeSpec;

        assertThat(method(controller, "newForm").code.toString()).contains(ATTRIBUTES + WRITE_KIND + ".CREATE)");
        assertThat(method(controller, "editForm").code.toString()).contains(ATTRIBUTES + WRITE_KIND + ".REPLACE)");
    }

    @Test
    void shouldLeaveAnUnrestrictedEntitysViewsAsTheyWere() {

        assertThat(generated(false, FORM_VIEW).toString()).doesNotContain(VIEWER_SOURCE)
            .doesNotContain("RESTRICTED_WRITES");
        assertThat(generated(false, CONTROLLER).toString()).doesNotContain(VIEWER_SOURCE)
            .doesNotContain("HtmxRestrictedWrites")
            .contains("@RequestParam(\"salary\")");
    }

    private static MethodSpec method(final TypeSpec type, final String name) {

        return type.methodSpecs.stream().filter(method -> method.name.equals(name)).findFirst().orElseThrow();
    }

    private static JavaFile generated(final boolean restricted, final String simpleName) {

        final EntityMetadata metadata = metadata(restricted);
        final List<JavaFile> sink = new ArrayList<>();
        new FrontendViewGenerator(metadata, "proc.Name", metadata.adapterPlan().frontendDirective(), Set.of())
            .appendTo(sink);

        return sink.stream()
            .filter(file -> file.typeSpec.name.equals(simpleName))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no generated " + simpleName));
    }

    private static EntityMetadata metadata(final boolean restricted) {

        final FrontendDirective directive
            = FrontendDirective.of("", "SERVICE", List.of("vaadin", "htmx"), false, false);
        final AdapterPlan adapterPlan = new AdapterPlan(Set.of(InputAdapterKind.REST), Set.of(OutputAdapterKind.JPA),
            EnumSet.noneOf(CrudOperation.class), BulkDeliverySemantic.ATOMIC, null, null, null, null, null, directive);
        final TypeName text = ClassName.get(String.class);
        final List<PropertyDescriptor> properties
            = List.of(new PropertyDescriptor("employeeName", text, List.of(), false, false, false, null),
                new PropertyDescriptor(SALARY, ClassName.get("java.math", "BigDecimal"), List.of(), false, false, false,
                    null));
        final Map<String, RestrictedFieldConfig> fields = new LinkedHashMap<>();

        if (restricted) {

            fields.put(SALARY, new RestrictedFieldConfig(List.of("PAYROLL"), false, true, MaskStrategy.EXCLUDE));
        }
        final SecurityConfig bare = SecurityConfig.bare();
        final SecurityConfig security
            = new SecurityConfig(true, bare.roleMatrix(), bare.preAuth(), true, bare.csrfMode(), bare.cors(), fields);
        final DtoContext defaults = DtoContext.DEFAULT;

        return EntityMetadata.builder()
            .naming(PACKAGE_NAME, ENTITY_NAME, ClassName.get(PACKAGE_NAME, ENTITY_NAME),
                ClassName.get(PACKAGE_NAME, ENTITY_NAME + "Entity"))
            .idTypeInfo(UUID_TYPE, UUID_TYPE)
            .propertyCatalog(properties, List.of())
            .api(CrudOperationSet.all(), "payrolls")
            .persistence("payroll", SourceKind.RECORD, PersistenceFlags.NONE, new InheritanceInfo("NONE", "dtype", ""),
                PersistenceConfig.EMPTY)
            .adapterPlan(adapterPlan)
            .dtoContext(new DtoContext(defaults.dtoConfig(), defaults.naming(), security, defaults.observedConfig(),
                defaults.loggedConfig(), defaults.cachedConfig(), defaults.eventsConfig()))
            .build();
    }
}
