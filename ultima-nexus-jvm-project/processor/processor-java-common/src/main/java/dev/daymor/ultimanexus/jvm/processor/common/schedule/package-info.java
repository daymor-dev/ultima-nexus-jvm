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
 * Vendor-neutral resolution and validation of scheduling declarations.
 *
 * <p>
 * The processor rejects a malformed cadence at build time rather than
 * letting it fail on the first startup after a deployment.
 * {@link dev.daymor.ultimanexus.jvm.processor.common.schedule.CronSyntax}
 * checks the expression grammar in pure JDK types, so this package stays
 * independent of whichever scheduling backend the application runs on.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.schedule;

import org.jspecify.annotations.NullMarked;
