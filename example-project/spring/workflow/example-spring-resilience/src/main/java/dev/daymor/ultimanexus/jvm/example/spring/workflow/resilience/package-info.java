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
 * A worked example of bounding a generated capability's concurrency.
 *
 * <p>
 * {@code Reservation} carries {@code @Resilience}, so the number of its
 * calls that may run at once — and how long any one of them may run — is
 * governed by the named policy's configured values; {@code Ledger}
 * carries none, so it stays unthrottled and makes a shed reservation
 * attributable to the bound rather than to the application.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.example.spring.workflow.resilience;

import org.jspecify.annotations.NullMarked;
