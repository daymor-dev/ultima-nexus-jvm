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

import java.nio.ByteBuffer;
import java.util.List;
import java.util.concurrent.Flow;

import javax.lang.model.element.Modifier;

import com.squareup.javapoet.ClassName;
import com.squareup.javapoet.ParameterSpec;
import com.squareup.javapoet.ParameterizedTypeName;
import com.squareup.javapoet.TypeName;

import dev.daymor.ultimanexus.jvm.processor.java.spring.ReactorClassNames;

/**
 * The types and parameter shapes the non-blocking attachment generators share.
 *
 * {@snippet :
 *
 * method.returns(ReactiveAttachmentTypes.monoOf(fileEntityType))
 *     .addParameter(ReactiveAttachmentTypes.parameter(ownerIdType, "id"));
 * }
 *
 * @author Malcolm Rozé
 * @see    ReactiveFileAttachmentsGenerator
 * @since  0.9.0
 */
final class ReactiveAttachmentTypes {

    private ReactiveAttachmentTypes() {

        // Not instantiable
    }

    /**
     * Returns a final parameter.
     *
     * @param  type the parameter's type.
     * @param  name the parameter's name.
     * @return      the parameter.
     */
    static ParameterSpec parameter(final TypeName type, final String name) {

        return ParameterSpec.builder(type, name).addModifiers(Modifier.FINAL).build();
    }

    /**
     * Returns {@code Mono<element>}.
     *
     * @param  element the emitted type.
     * @return         the Mono type.
     */
    static ParameterizedTypeName monoOf(final TypeName element) {

        return ParameterizedTypeName.get(ReactorClassNames.MONO, element);
    }

    /**
     * Returns {@code Flow.Publisher<ByteBuffer>}, the content of a stored object.
     *
     * @return the publisher type.
     */
    static TypeName publisherOfBytes() {

        return ParameterizedTypeName.get(ClassName.get(Flow.Publisher.class), ClassName.get(ByteBuffer.class));
    }

    /**
     * Returns {@code List<List<DerivedFile>>}, the files one upload derived, per derived attachment.
     *
     * @return the list type.
     */
    static TypeName derivedListType() {

        return ParameterizedTypeName.get(ClassName.get(List.class),
            ParameterizedTypeName.get(ClassName.get(List.class), ReactiveFileClassNames.DERIVED_FILE));
    }
}
