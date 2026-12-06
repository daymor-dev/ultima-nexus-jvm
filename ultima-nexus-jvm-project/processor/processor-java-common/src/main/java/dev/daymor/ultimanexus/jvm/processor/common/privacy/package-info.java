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
 * Vendor-neutral reading of the {@code @PersonalData} model.
 *
 * <p>
 * Turns an application's privacy annotations into the shape the generators
 * emit from:
 * {@link dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalDataConfig}
 * and
 * {@link dev.daymor.ultimanexus.jvm.processor.common.privacy.PersonalFieldConfig}
 * (what one entity contributes to a request), resolved by
 * {@link dev.daymor.ultimanexus.jvm.processor.common.privacy.SourcePersonalDataConfigReader};
 * and
 * {@link dev.daymor.ultimanexus.jvm.processor.common.privacy.SubjectGraph}
 * (every entity a subject's rows can be reached through), resolved by
 * {@link dev.daymor.ultimanexus.jvm.processor.common.privacy.SubjectGraphScanner}.
 * </p>
 *
 * <p>
 * The graph is resolved to be complete rather than convenient: an entity it
 * cannot connect to the subject is recorded as an
 * {@link dev.daymor.ultimanexus.jvm.processor.common.privacy.UnresolvedReference}
 * and fails the build, because silently excluding it would leave an
 * application appearing to answer erasure requests it does not fully answer.
 * </p>
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@NullMarked
package dev.daymor.ultimanexus.jvm.processor.common.privacy;

import org.jspecify.annotations.NullMarked;
