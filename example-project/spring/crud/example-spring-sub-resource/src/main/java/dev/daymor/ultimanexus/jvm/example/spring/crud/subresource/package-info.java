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
 * Focused example pairing a sub-resource endpoint with a generated DTO
 * topology.
 *
 * <p>
 * The combination is the point: a {@code SUB_RESOURCE} relationship on an
 * entity that also generates request and response records. The emitted
 * sub-resource controller has to resolve its body and ordering types through
 * that topology, and no other example declares both together.
 * </p>
 *
 * <p>
 * It also shows reads declared on the inverse side of an association — a
 * shelf's books, a genre's books — served by the side holding the key, and a
 * book created under a shelf keeping that shelf when it is read back.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.crud.subresource;

import org.jspecify.annotations.NullMarked;
