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

import java.util.Optional;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.ChildrenEditing;
import dev.daymor.ultimanexus.jvm.processor.common.EntityMetadata;
import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;

/**
 * Generates the bean that applies a child's own role rules to its ordered-children editor.
 *
 * <p>
 * The editors of every transport share one accessor, and the accessor asks this bean what the child's rules say. The
 * child's read roles guard the read, and its write roles guard the replace; the part of its
 * {@code @PreAuth(save = ...)} expression that depends on the caller alone (see {@link SaveExpression}) joins the
 * write roles, so one refusal is raised before anything is written. The part that reads the child is a method taking
 * the child as {@code #body}, which the accessor calls for each row it creates, changes or removes, inside its
 * transaction: the first refusal fails the whole replace, and nothing is silently filtered out. The rules are Spring
 * method security on this bean's methods, so the expressions are the child's own, evaluated by the same machinery as on
 * the child's REST endpoints. The bean exists only for a secured child.
 * </p>
 *
 * {@snippet :
 *
 * Optional<JavaFile> authorizer = new ChildrenEditorAuthorizerGenerator(childMeta, editing, "proc.Name").generate();
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class ChildrenEditorAuthorizerGenerator {

    /** The method guarding the read of the children. */
    public static final String AUTHORIZE_READ = "authorizeRead";

    /** The method guarding the replace of the children. */
    public static final String AUTHORIZE_WRITE = "authorizeWrite";

    /** The method guarding one child that is created, changed or removed. */
    public static final String AUTHORIZE_ROW = "authorizeRow";

    /** Annotation member {@code "value"}. */
    private static final String VALUE = "value";

    /** The child as the expression reads it. */
    private static final String BODY = "body";

    /** Joins the role rules and the part of the save expression that reads no row. */
    private static final String AND = " and ";

    /** The comment of a method whose annotation is the whole check. */
    private static final String WHOLE_CHECK = "The expression on this method is the whole check.";

    /** The child entity metadata. */
    private final EntityMetadata childMeta;

    /** What the parent declared. */
    private final ChildrenEditing editing;

    /** The processor name for {@code @Generated}. */
    private final String processorName;

    /**
     * Creates a generator.
     *
     * @param childMeta     the child entity metadata.
     * @param editing       what the parent declared.
     * @param processorName the processor name for {@code @Generated}.
     */
    public ChildrenEditorAuthorizerGenerator(
        final EntityMetadata childMeta, final ChildrenEditing editing, final String processorName) {

        this.childMeta = childMeta;
        this.editing = editing;
        this.processorName = processorName;
    }

    /**
     * Returns the type of the authorizer.
     *
     * @param  childMeta the child entity metadata.
     * @param  editing   what the parent declared.
     * @return           the authorizer type.
     */
    public static ClassName authorizerType(final EntityMetadata childMeta, final ChildrenEditing editing) {

        return ClassName.get(childMeta.packageName(), editing.authorizerName());
    }

    /**
     * Returns whether the child has role rules to apply: only a secured child has an authorizer.
     *
     * @param  childMeta the child entity metadata.
     * @return           {@code true} when the child is secured.
     */
    public static boolean applies(final EntityMetadata childMeta) {

        return childMeta.dtoContext().securityConfig().enabled();
    }

    /**
     * Returns whether the child's save expression reads the child, so the accessor must ask for each row.
     *
     * @param  childMeta the child entity metadata.
     * @return           {@code true} when {@value #AUTHORIZE_ROW} exists.
     */
    public static boolean checksRows(final EntityMetadata childMeta) {

        return applies(childMeta) && !rowExpression(childMeta).isEmpty();
    }

    private static String rowExpression(final EntityMetadata childMeta) {

        return new ChildAuthorization(childMeta).saveExpression()
            .map(SaveExpression::split)
            .orElse(new SaveExpression("", ""))
            .perRow();
    }

    /**
     * Generates the authorizer.
     *
     * @return the generated file, or empty when the child is not secured.
     */
    public Optional<JavaFile> generate() {

        if (!applies(childMeta)) {

            return Optional.empty();
        }
        final ChildAuthorization authorization = new ChildAuthorization(childMeta);
        final ClassName type = authorizerType(childMeta, editing);
        final TypeSpec.Builder builder = TypeSpec.classBuilder(type)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember(VALUE, "$S", processorName).build())
            .addAnnotation(SpringClassNames.COMPONENT)
            .addMethod(check(AUTHORIZE_READ, authorization.readExpression().orElseThrow()));
        final SaveExpression save
            = authorization.saveExpression().map(SaveExpression::split).orElse(new SaveExpression("", ""));
        final String write = authorization.writeExpression().orElseThrow();

        builder.addMethod(check(AUTHORIZE_WRITE, writeExpression(write, save.callerOnly())));

        if (!save.perRow().isEmpty()) {

            builder.addMethod(check(AUTHORIZE_ROW, save.perRow()).toBuilder()
                .addParameter(ParameterSpec.builder(DomainTypes.domainOf(childMeta), BODY, Modifier.FINAL).build())
                .build());
        }
        return Optional
            .of(JavaFile.builder(type.packageName(), builder.build()).indent("    ").skipJavaLangImports(true).build());
    }

    // Wrapped, so an or inside the save expression cannot loosen the roles.
    private static String writeExpression(final String roles, final String callerOnly) {

        String expression = roles;

        if (!callerOnly.isEmpty()) {

            expression = roles + AND + '(' + callerOnly + ')';
        }
        return expression;
    }

    private static MethodSpec check(final String name, final String expression) {

        return MethodSpec.methodBuilder(name)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(SpringClassNames.PRE_AUTHORIZE).addMember(VALUE, "$S", expression).build())
            .addComment(WHOLE_CHECK)
            .build();
    }
}
