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

/**
 * The answer of a run-now request whose run outlasted the wait: it goes on, and this names it so the caller follows it
 * instead of asking again.
 *
 * {@snippet :
 *
 * // 202 {"code":"run-in-progress","message":"The run is still going; it ends on its own.","run":{...}}
 * }
 *
 * @param  code    the stable code, {@code run-in-progress}.
 * @param  message the fixed message.
 * @param  run     the run, to follow at {@code GET <admin>/schedules/{name}/runs/{id}}.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record RunInProgressView(String code, String message, RunRef run) {

    /**
     * Creates the answer for a run.
     *
     * @param  run the run that goes on.
     * @return     the answer.
     */
    static RunInProgressView of(final RunRef run) {

        final AdminError error = AdminError.runInProgress();

        return new RunInProgressView(error.code(), error.message(), run);
    }
}
