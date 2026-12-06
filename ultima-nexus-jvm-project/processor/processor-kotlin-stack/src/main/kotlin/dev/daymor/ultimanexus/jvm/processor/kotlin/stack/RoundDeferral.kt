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


package dev.daymor.ultimanexus.jvm.processor.kotlin.stack

import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.validate

/**
 * Whether every type this declaration references resolves in the current round.
 *
 * A declaration can reference a type another processor has yet to generate. Returning it from
 * `process` instead of emitting it now defers it to the next round, which is KSP's round contract.
 * Types reached through newer language features (explicit backing fields, context parameters)
 * are validated as well, so an unresolved type there defers the declaration too.
 */
internal fun KSClassDeclaration.isResolvable(): Boolean = validate(enableNewFeatures = true)
