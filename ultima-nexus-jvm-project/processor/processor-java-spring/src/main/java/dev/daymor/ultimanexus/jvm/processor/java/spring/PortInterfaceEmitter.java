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

import java.util.List;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.AnnotationSpec;
import com.squareup.javapoet.JavaFile;
import com.squareup.javapoet.MethodSpec;
import com.squareup.javapoet.TypeName;
import com.squareup.javapoet.TypeSpec;

import dev.daymor.ultimanexus.jvm.processor.common.codegen.ProcessorClassNames;
import dev.daymor.ultimanexus.jvm.processor.common.internal.Internal;

/**
 * Emits the composed {@code {Entity}OutputPort} port interface — the single
 * hexagonal contract the generated service injects, that every backend
 * persistence adapter implements.
 *
 * <p>
 * The interface merely {@code extends} the exact à-la-carte set of
 * fine-grained framework output-port interfaces the entity's operation set
 * requires — the same set the backing adapter class implements. Each backend
 * generator computes that surface once and passes it here, so the interface's
 * {@code extends} list and the adapter's {@code implements} list can never
 * drift: they are the same {@link TypeName} list. Injecting this composed
 * interface — rather than the concrete adapter — restores a true port at the
 * service boundary, lets a persistence behavior wrap the port with a plain
 * interface proxy, and keeps the adapter free to be {@code final}.
 * </p>
 *
 * {@snippet :
 *
 * List<TypeName> surface = List.of(ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_SAVE, entityType),
 *     ParameterizedTypeName.get(SpringClassNames.OUTPUT_PORT_FIND_BY_ID, idType, entityType));
 *
 * JavaFile port = PortInterfaceEmitter.emit("com.example", "InvoiceOutputPort", surface, "proc.Name");
 * }
 *
 * @author Malcolm Rozé
 * @see    OutputPortClassGenerator
 * @see    PersistenceAdapterClassGenerator
 * @since  0.9.0
 */
@Internal
public final class PortInterfaceEmitter {

    private PortInterfaceEmitter() {

        // Not instantiable
    }

    /**
     * Emits the composed port interface with no extra methods beyond its
     * inherited framework ports.
     *
     * @param  packageName         the entity package the interface lives in.
     * @param  interfaceSimpleName the composed interface simple name.
     * @param  superInterfaces     the ordered à-la-carte framework output-port
     *                             interfaces the entity's operation set requires.
     * @param  processorName       the canonical processor name for
     *                             {@code @Generated}.
     * @return                     the generated composed-interface Java file.
     */
    public static JavaFile emit(
        final String packageName, final String interfaceSimpleName, final List<TypeName> superInterfaces,
        final String processorName) {

        return emit(packageName, interfaceSimpleName, superInterfaces, List.of(), processorName);
    }

    /**
     * Emits the composed port interface as a {@link JavaFile}.
     *
     * @param  packageName         the entity package the interface lives in.
     * @param  interfaceSimpleName the composed interface simple name (e.g.
     *                             {@code InvoiceOutputPort}).
     * @param  superInterfaces     the ordered à-la-carte framework output-port
     *                             interfaces the entity's operation set requires
     *                             — the exact surface the adapter implements.
     * @param  extraMethods        abstract method signatures the adapter declares
     *                             directly rather than inheriting from a framework
     *                             port (e.g. the restore snapshot loader) that the
     *                             service reaches through the injected interface.
     * @param  processorName       the canonical processor name for
     *                             {@code @Generated}.
     * @return                     the generated composed-interface Java file.
     */
    public static JavaFile emit(
        final String packageName, final String interfaceSimpleName, final List<TypeName> superInterfaces,
        final List<MethodSpec> extraMethods, final String processorName) {

        final TypeSpec.Builder builder = TypeSpec.interfaceBuilder(interfaceSimpleName)
            .addModifiers(Modifier.PUBLIC)
            .addAnnotation(
                AnnotationSpec.builder(ProcessorClassNames.GENERATED).addMember("value", "$S", processorName).build());

        for (final TypeName superInterface: superInterfaces) {

            builder.addSuperinterface(superInterface);
        }

        for (final MethodSpec method: extraMethods) {

            builder.addMethod(method);
        }

        return JavaFile.builder(packageName, builder.build()).indent("    ").skipJavaLangImports(true).build();
    }
}
