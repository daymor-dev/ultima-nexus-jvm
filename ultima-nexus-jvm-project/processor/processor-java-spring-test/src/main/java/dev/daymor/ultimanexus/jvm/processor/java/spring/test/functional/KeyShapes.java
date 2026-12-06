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

import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.java.spring.test.CompositeKeyTestInfo;

/**
 * The composite-key shapes a generated functional test has to build
 * paths for.
 *
 * <p>
 * The two are alternatives describing the same question — what the wire
 * id looks like — and every method needing one needs the other, so they
 * travel as one value.
 * </p>
 *
 * {@snippet :
 *
 * KeyShapes keys = new KeyShapes(compositeKey, null);
 * }
 *
 * @param  compositeKey         the embedded-key shape when the wire id is
 *                              an embeddable, otherwise {@code null}.
 * @param  flatStronglyTypedKey the single-component strongly-typed shape,
 *                              otherwise {@code null}.
 * @author                      Malcolm Rozé
 * @since                       0.9.0
 */
public record KeyShapes(
    @Nullable CompositeKeyTestInfo compositeKey, @Nullable CompositeKeyTestInfo flatStronglyTypedKey) {}
