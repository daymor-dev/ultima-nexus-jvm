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
 * Runtime {@code Idempotency-Key} dedup support for the framework's
 * generated write endpoints. Implements the
 * {@code draft-ietf-httpapi-idempotency-key-header-08} contract:
 * a write that carries an {@code Idempotency-Key} request header
 * is replayed verbatim on retry, and a key reuse with a different
 * request body returns {@code 422 Unprocessable Entity}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.spring.web.mvc.idempotency;

import org.jspecify.annotations.NullMarked;
