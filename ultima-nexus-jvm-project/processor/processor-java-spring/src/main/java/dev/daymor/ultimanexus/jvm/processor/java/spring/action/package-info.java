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
 * Business-action code generation for the Spring CRUD stack.
 *
 * <p>
 * Turns the {@code @Action} methods a user writes on a
 * {@code @GenerateStack} record into a generated use-case stack: the
 * per-action command record
 * ({@link dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionCommandRecordGenerator}),
 * the transport-neutral use-case bean
 * ({@link dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionUseCaseGenerator}),
 * the REST-bound input adapter
 * ({@link dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionInputAdapterGenerator}),
 * and the controller endpoints woven into the generated controller
 * ({@link dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionControllerWeave}).
 * Names are kept consistent across every artefact by
 * {@link dev.daymor.ultimanexus.jvm.processor.java.spring.action.ActionNaming}.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.action;

import org.jspecify.annotations.NullMarked;
