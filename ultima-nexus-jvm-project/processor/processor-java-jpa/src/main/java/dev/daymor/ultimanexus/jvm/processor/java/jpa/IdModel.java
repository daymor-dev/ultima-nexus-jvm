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

package dev.daymor.ultimanexus.jvm.processor.java.jpa;

import com.squareup.javapoet.ClassName;
import org.jspecify.annotations.Nullable;

import dev.daymor.ultimanexus.jvm.processor.common.resolve.SourceIdFieldReader;

/**
 * Identity model for a generated entity — the ID field info,
 * the ID generation strategy, and (when used) the composite
 * key class name.
 *
 * {@snippet :
 *
 * IdModel model = new IdModel(idInfo, IdStrategyConfig.DEFAULT, null);
 * }
 *
 * @param  idFieldInfo      the resolved id field info
 * @param  idStrategyConfig the resolved ID generation strategy
 * @param  compositeKeyType the composite key class name when
 *                          using {@code @EmbeddedId}, or
 *                          {@code null} for a single ID
 * @author                  Malcolm Rozé
 * @since                   0.9.0
 */
public record IdModel(
    SourceIdFieldReader.IdField idFieldInfo, IdStrategyConfig idStrategyConfig, @Nullable ClassName compositeKeyType) {}
