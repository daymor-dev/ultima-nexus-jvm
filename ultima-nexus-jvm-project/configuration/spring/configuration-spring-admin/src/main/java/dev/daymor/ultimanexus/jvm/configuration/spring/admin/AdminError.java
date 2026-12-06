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

/**
 * The body of every refusal and failure of an operator route: a stable code and a fixed message, never a stack
 * trace, a class name or a value taken from the request.
 *
 * {@snippet :
 *
 * // 409 {"code":"schedule-running","message":"The schedule is already running."}
 * AdminError conflict = AdminError.scheduleRunning();
 * }
 *
 * @param  code    the stable, machine-readable code.
 * @param  message the fixed, human-readable message.
 * @author         Malcolm Rozé
 * @since          0.9.0
 */
public record AdminError(String code, String message) {

    /**
     * No caller is signed in.
     *
     * @return the error.
     */
    public static AdminError unauthenticated() {

        return new AdminError("unauthenticated", "Sign in to use this route.");
    }

    /**
     * The caller lacks the required role.
     *
     * @return the error.
     */
    public static AdminError forbidden() {

        return new AdminError("forbidden", "The caller may not use this route.");
    }

    /**
     * The schedule name is not acceptable.
     *
     * @return the error.
     */
    public static AdminError invalidName() {

        return new AdminError("invalid-schedule-name", "The schedule name is not valid.");
    }

    /**
     * No schedule has the name.
     *
     * @return the error.
     */
    public static AdminError scheduleNotFound() {

        return new AdminError("schedule-not-found", "No schedule is registered under that name.");
    }

    /**
     * The schedule is running already.
     *
     * @return the error.
     */
    public static AdminError scheduleRunning() {

        return new AdminError("schedule-running", "The schedule is already running.");
    }

    /**
     * Another instance owns the schedule's cluster lock.
     *
     * @return the error.
     */
    public static AdminError scheduleNotOwned() {

        return new AdminError("schedule-not-owned", "Another instance holds the schedule's lock.");
    }

    /**
     * The run outlasted the wait and goes on.
     *
     * @return the error.
     */
    public static AdminError runInProgress() {

        return new AdminError("run-in-progress", "The run is still going; it ends on its own.");
    }

    /**
     * The run could not be started or ended abnormally.
     *
     * @return the error.
     */
    public static AdminError runFailed() {

        return new AdminError("run-failed", "The run could not be completed.");
    }

    /**
     * The quota status could not be read.
     *
     * @return the error.
     */
    public static AdminError quotaUnavailable() {

        return new AdminError("quota-unavailable", "The quota status could not be read.");
    }

    /**
     * The job counts could not be read.
     *
     * @return the error.
     */
    public static AdminError jobsUnavailable() {

        return new AdminError("jobs-unavailable", "The job counts could not be read.");
    }

    /**
     * No run can be followed under that identifier: it never existed, it is older than the retention, or it belongs
     * to other work than the route names.
     *
     * @return the error.
     */
    public static AdminError runNotFound() {

        return new AdminError("run-not-found", "No run can be followed under that identifier.");
    }

    /**
     * The run identifier is not one the server wrote.
     *
     * @return the error.
     */
    public static AdminError invalidRunId() {

        return new AdminError("invalid-run-id", "The run identifier is not valid.");
    }
}
