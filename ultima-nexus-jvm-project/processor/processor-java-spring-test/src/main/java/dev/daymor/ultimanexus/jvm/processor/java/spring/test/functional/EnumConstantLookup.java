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

import com.squareup.javapoet.ClassName;

import dev.daymor.ultimanexus.jvm.processor.source.SourceEnvironment;
import dev.daymor.ultimanexus.jvm.processor.source.SourceShape;
import dev.daymor.ultimanexus.jvm.processor.source.SourceType;

/**
 * Resolves the constants of an enum a generated test needs a real
 * sample value for.
 *
 * <p>
 * A seeded test cannot invent an enum value: the constant it assigns has
 * to be one the enum actually declares, or the generated source will not
 * compile.
 * </p>
 *
 * {@snippet :
 * List<String> constants = EnumConstantLookup.of(ClassName.get("com.example", "Status"), environment);
 *
 * if (!constants.isEmpty()) {
 *
 *     System.out.println(constants.get(0));
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class EnumConstantLookup {

    private EnumConstantLookup() {

        // Not instantiable
    }

    /**
     * Returns the declared constants of the given enum, in declaration
     * order.
     *
     * @param  enumType    the enum to look up
     * @param  environment the source environment to resolve through
     * @return             the constant names, empty when the type is
     *                     not visible or is not an enum
     */
    static List<String> of(final ClassName enumType, final SourceEnvironment environment) {

        return environment.findType(enumType.canonicalName())
            .filter(declaration -> declaration.shape() == SourceShape.ENUM)
            .map(SourceType::enumConstantNames)
            .orElseGet(List::of);
    }
}
