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

package dev.daymor.ultimanexus.jvm.processor.java.spring.file;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.FieldSpec;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

/**
 * The field shapes every generated attachment class declares: constants, and beans injected through the
 * constructor.
 *
 * <p>
 * Shared by the blocking and non-blocking attachment generators, so a bean the pipeline calls is named
 * the same way on both stacks.
 * </p>
 *
 * {@snippet :
 *
 * MethodSpec.Builder constructor = MethodSpec.constructorBuilder().addModifiers(Modifier.PUBLIC);
 * AttachmentFields.inject(builder, constructor, SpringFileClassNames.FILE_STORAGE_PORT, "fileStoragePort");
 * builder.addField(AttachmentFields.constant("BUCKET", "track_artwork"));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public final class AttachmentFields {

    private AttachmentFields() {

        // Not instantiable
    }

    /**
     * Returns a private string constant.
     *
     * @param  name  the constant's name.
     * @param  value the constant's value.
     * @return       the field.
     */
    public static FieldSpec constant(final String name, final String value) {

        return FieldSpec.builder(String.class, name, Modifier.PRIVATE, Modifier.STATIC, Modifier.FINAL)
            .initializer("$S", value)
            .build();
    }

    /**
     * Declares a final field and assigns it from a constructor parameter of the same name.
     *
     * @param builder     the class being generated.
     * @param constructor the constructor being generated.
     * @param type        the field's type.
     * @param name        the field's and the parameter's name.
     */
    public static void inject(
        final TypeSpec.Builder builder, final MethodSpec.Builder constructor, final TypeName type, final String name) {

        builder.addField(FieldSpec.builder(type, name, Modifier.PRIVATE, Modifier.FINAL).build());
        constructor.addParameter(ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build())
            .addStatement("this.$N = $N", name, name);
    }

    /**
     * The field name a bean the pipeline calls is injected as.
     *
     * @param  type the bean type.
     * @return      the type's simple name with its first letter lower-cased.
     */
    public static String fieldNameOf(final ClassName type) {

        return Character.toLowerCase(type.simpleName().charAt(0)) + type.simpleName().substring(1);
    }
}
