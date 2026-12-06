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

package dev.daymor.ultimanexus.jvm.adapter.serializer;

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.adapter.serializer.exception.SerializationException;

/**
 * Base interface for converting objects to and from a serialized
 * representation.
 *
 * <p>
 * {@code BaseSerializer} defines the two-way serialization
 * contract used across the adapter layer. Implementations choose
 * their wire format (JSON, XML, Protobuf, etc.) by specifying the
 * serialized type {@code S}. If serialization or deserialization
 * fails, a {@link SerializationException} is thrown.
 * </p>
 *
 * {@snippet :
 * public class YourSerializer extends BaseSerializer<YourType> {
 *
 *     @Override
 *     public YourType serialize(Object object) throws SerializationException {
 *
 *         // Implement serialization logic here
 *     }
 *
 *     @Override
 *     public <T> T deserialize(YourType data, Class<T> type) throws SerializationException {
 *
 *         // Implement deserialization logic here
 *     }
 * }
 * }
 *
 * @param  <S> The type of the serialized representation (e.g., String, byte[]).
 * @author     Malcolm Rozé
 * @since      0.9.0
 */
public interface BaseSerializer<S> {

    /**
     * Serializes the given object to a string representation.
     *
     * @param  object                 The object to be serialized.
     * @return                        The serialized string representation of
     *                                the object.
     * @throws SerializationException If an error occurs during serialization.
     */
    S serialize(@Nullable Object object);

    /**
     * Deserializes the given string data to an object of the specified type.
     *
     * @param  data                   The string data to be deserialized.
     * @param  type                   The class type of the object to be
     *                                deserialized.
     * @param  <T>                    The type of object to be deserialized.
     * @return                        The deserialized object.
     * @throws SerializationException If an error occurs during deserialization.
     */
    @Nullable
    <T> T deserialize(S data, Class<T> type);
}
