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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.service;

/**
 * Stands in for a framework service port so a test service is selected for
 * guarding exactly as a generated one is.
 *
 * <p>
 * The resilience registrar proxies a bean only when its name ends in
 * {@code Service} <em>and</em> it implements an interface from this package —
 * the narrowing that stops a CGLIB subclass being forced onto unrelated
 * third-party {@code *Service} beans and nulling their final fields. A test
 * fixture therefore has to live in this package to be a faithful stand-in;
 * declaring it here keeps the module's own dependencies to the AOP support it
 * actually needs, rather than pulling in a service-port module for one marker.
 * </p>
 *
 * {@snippet :
 * public static class CountingService implements GuardableTestPort {
 *
 *     public String work() {
 *
 *         return "done";
 *     }
 * }
 * }
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
public interface GuardableTestPort {

    // Marker only: selection keys on the declaring package, not on any member.
}
