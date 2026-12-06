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
 * Vendor-neutral service-discovery contracts turning a logical service name
 * into a callable instance.
 *
 * <p>
 * {@code @CallHttp(service = "billing")} names a service rather than a URL.
 * This package is what closes that indirection at runtime:
 * {@link dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceResolverPort}
 * and its reactive peer answer with the
 * {@link dev.daymor.ultimanexus.jvm.application.contract.discovery.ServiceInstance}s
 * currently serving a name, and
 * {@link dev.daymor.ultimanexus.jvm.application.contract.discovery.InstanceSelector}
 * decides which of them receives the next call.
 * </p>
 *
 * <p>
 * Nothing here knows about a registry product. The default backend answers
 * from static configuration so an application without a registry is
 * unaffected; a dynamic backend implements the same ports and takes over
 * with no change to generated code.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.application.contract.discovery;

import org.jspecify.annotations.NullMarked;
