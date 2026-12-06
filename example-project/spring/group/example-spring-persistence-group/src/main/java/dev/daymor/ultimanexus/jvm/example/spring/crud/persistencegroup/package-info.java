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

/**
 * Cross-feature group example composing the JPA and jOOQ persistence backends.
 *
 * <p>
 * A JPA-backed {@code Parcel} and a jOOQ-backed {@code Depot} coexist in one application behind the same
 * neutral output port, each with its own generated migration, showing mixed persistence backends
 * composing.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.persistencegroup;

import org.jspecify.annotations.NullMarked;
