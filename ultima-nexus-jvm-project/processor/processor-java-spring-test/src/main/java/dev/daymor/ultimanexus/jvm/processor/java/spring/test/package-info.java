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
 * Root package for the {@code @GenerateTests} annotation processor.
 *
 * <p>
 * Hosts the processor entry point
 * ({@link dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsProcessor}),
 * the suite emission orchestrator
 * ({@link dev.daymor.ultimanexus.jvm.processor.java.spring.test.TestSuiteEmissionOrchestrator}),
 * the configuration record
 * ({@link dev.daymor.ultimanexus.jvm.processor.java.spring.test.GenerateTestsConfig}),
 * the {@link dev.daymor.ultimanexus.jvm.processor.java.spring.test.SpringTestClassNames}
 * constant pool, and the surface / escape-hatch detectors.
 * </p>
 *
 * <p>
 * Suite-specific emitters live in nested sub-packages
 * ({@code unit/}, {@code integration/}, {@code functional/},
 * {@code performance/}, {@code builder/}). Each emitter is
 * responsible for producing exactly one generated test class type
 * (mapper UT, repository IT, entity FT, JMH PT, data builder).
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.java.spring.test;

import org.jspecify.annotations.NullMarked;
