/*
 * Copyright (C) 2026 daymor.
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
 * Reconciles what a file store holds with what the generated {@code @StoreFile} tables record.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FileReconciler} lists the stored files no row
 * refers to (orphans) and the rows whose file is missing, and with an explicit request removes the orphans older
 * than a grace period. {@link dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile.FilesCommand} exposes it as
 * the {@code files reconcile} command of the framework's command-line transport.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.file.reconcile;

import org.jspecify.annotations.NullMarked;
