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

package dev.daymor.ultimanexus.jvm.configuration.spring.admin;

import dev.daymor.ultimanexus.jvm.application.contract.job.RunRef;
import dev.daymor.ultimanexus.jvm.application.contract.job.RunReport;

/**
 * What the route that starts a run answers when it does not wait for the run: the reference to follow it and where it
 * stands at the start.
 *
 * {@snippet :
 *
 * // 202 {"run":{"id":"...","kind":"SCHEDULE","name":"nightly-expiry"},"report":{"state":"RUNNING", ...}}
 * }
 *
 * @param  run    the run, to follow at {@code GET <admin>/schedules/{name}/runs/{id}}.
 * @param  report where the run stands now.
 * @author        Malcolm Rozé
 * @since         0.9.0
 */
public record RunStartedView(RunRef run, RunReport report) {}
