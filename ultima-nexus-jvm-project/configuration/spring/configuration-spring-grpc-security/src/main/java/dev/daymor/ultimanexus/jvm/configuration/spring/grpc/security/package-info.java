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
 * Secures the gRPC transport the way the framework's filter chain secures
 * HTTP: every call is authenticated with the same bearer tokens, each
 * {@code @Secured} entity's role matrix is enforced per procedure, and a
 * procedure no rule names is denied to an anonymous caller.
 *
 * <p>
 * The rules arrive as {@code ProcedureSecurityContribution} beans — one per
 * generated gRPC service of a secured entity — and are installed on Spring
 * gRPC's {@code AuthenticationProcessInterceptor}, which decides before the
 * request message is read.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.configuration.spring.grpc.security;

import org.jspecify.annotations.NullMarked;
