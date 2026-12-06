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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.webflux.dsljson.serializer;

import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.core.ResolvableType;

/**
 * Turns a {@link ResolvableType} into the plain reflection type DSL-JSON reads, with every type variable already
 * resolved against the handler's class.
 *
 * <p>
 * A handler such as {@code saveAll(BulkRequest<IN>)} on a generic controller interface only knows its item type
 * once the implementing controller fixes {@code IN}. Reading the raw class would drop that and leave the items as
 * untyped maps; the resolved type keeps it.
 * </p>
 *
 * {@snippet :
 *
 * Type type = ResolvedTypes.of(ResolvableType.forClassWithGenerics(List.class, String.class));
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
final class ResolvedTypes {

    private ResolvedTypes() {

        // Not instantiable
    }

    /**
     * Returns the reflection type for {@code type}, parameterized when it has resolvable type arguments.
     *
     * @param  type the resolvable type.
     * @return      its class when it has no type arguments, otherwise a parameterized type.
     */
    static Type of(final ResolvableType type) {

        final ResolvableType[] generics = type.getGenerics();

        if (generics.length == 0) {

            return type.toClass();
        }
        return new Resolved(type.toClass(), Arrays.stream(generics).map(ResolvedTypes::of).toArray(Type[]::new));
    }

    private record Resolved(Class<?> raw, Type[] arguments) implements ParameterizedType {

        @Override
        public Type[] getActualTypeArguments() {

            return arguments.clone();
        }

        @Override
        public Type getRawType() {

            return raw;
        }

        @Override
        @Nullable
        public Type getOwnerType() {

            return raw.getDeclaringClass();
        }

        @Override
        public boolean equals(final @Nullable Object other) {

            return other instanceof final ParameterizedType parameterized
                && raw.equals(parameterized.getRawType())
                && Arrays.equals(arguments, parameterized.getActualTypeArguments());
        }

        @Override
        public int hashCode() {

            return Objects.hash(raw, Arrays.hashCode(arguments));
        }

        @Override
        public String toString() {

            return raw.getName()
                + Arrays.stream(arguments).map(Type::getTypeName).collect(Collectors.joining(",", "<", ">"));
        }
    }
}
