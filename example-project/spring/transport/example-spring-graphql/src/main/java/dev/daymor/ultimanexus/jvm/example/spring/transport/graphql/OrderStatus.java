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

package dev.daymor.ultimanexus.jvm.example.spring.transport.graphql;

/**
 * Where an {@link Order} stands.
 *
 * <p>
 * GraphQL publishes the field as a string, so a mutation sends the
 * constant's name and the generated input class converts it back to this
 * type.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public enum OrderStatus {

    /** Placed and awaiting fulfilment. */
    PLACED,

    /** Sent to the customer. */
    SHIPPED
}
