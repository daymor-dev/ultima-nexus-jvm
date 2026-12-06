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
 * Data-privacy wiring.
 *
 * <p>
 * Publishes the orchestrator answering a data subject's access and erasure
 * requests across every entity holding their data, wrapped in the
 * disclosing port that applies the caller's field restrictions to an
 * export. Ordered after the backend store configurations so the optional
 * key store and trail eraser resolve against a fully-populated context.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.privacy;

import org.jspecify.annotations.NullMarked;
