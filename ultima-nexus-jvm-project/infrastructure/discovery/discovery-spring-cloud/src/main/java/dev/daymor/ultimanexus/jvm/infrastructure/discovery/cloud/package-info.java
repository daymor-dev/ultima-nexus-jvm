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
 * Spring Cloud discovery backend fulfilling the framework's neutral
 * service-resolution ports.
 *
 * <p>
 * {@link dev.daymor.ultimanexus.jvm.infrastructure.discovery.cloud.DiscoveryClientServiceResolver}
 * and its reactive peer ask a Spring Cloud {@code DiscoveryClient} which
 * instances currently serve a logical name. Because that client is itself an
 * abstraction over every registry Spring Cloud supports, one implementation
 * covers Consul, Eureka, and Kubernetes-native discovery — the registry is
 * chosen by the starter on the classpath, not by anything in this package.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.infrastructure.discovery.cloud;

import org.jspecify.annotations.NullMarked;
