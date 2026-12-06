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

package dev.daymor.ultimanexus.jvm.infrastructure.spring.batch;

import java.util.Map;
import java.util.UUID;

import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.job.parameters.JobParametersBuilder;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;

import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobException;
import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobPort;
import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobResult;

/**
 * Spring Batch backend fulfilling the vendor-neutral {@link BatchJobPort}.
 *
 * <p>
 * Resolves the {@link Job} bean named by {@link BatchJobRequest#jobName()},
 * launches it through the {@link JobOperator} with the caller parameters plus an
 * identifying run id carried as {@link JobParameters}, waits for the
 * synchronous execution to finish, and folds the resulting
 * {@link JobExecution} — its exit status and the aggregate read / write
 * counts of every step — into a {@link BatchJobResult}. A missing job bean or
 * an engine failure surfaces as a {@link BatchJobException}, so the generated
 * trigger endpoint never sees a Spring Batch type.
 * </p>
 *
 * {@snippet :
 * BatchJobResult result = batchJobPort.run(BatchJobRequest.of("customerImport", Map.of("storageKey", key)));
 *
 * if ("COMPLETED".equals(result.status())) {
 *
 *     log.info("Imported {} rows", result.writeCount());
 * }
 * }
 *
 * @author Malcolm Rozé
 * @see    BatchJobPort
 * @since  0.9.0
 */
public class SpringBatchJobPort implements BatchJobPort {

    /**
     * Identifying run-id parameter making every launch a fresh instance.
     *
     * <p>
     * A job instance is keyed by its identifying parameters alone, so a job
     * launched with no parameters of its own — a load, a drain, a custom job —
     * would otherwise resolve to the instance its first run already completed
     * and be refused on every later launch.
     * </p>
     */
    private static final String RUN_ID_PARAM = "ultimaNexus.batch.runId";

    /** The operator every resolved job is launched through. */
    private final JobOperator jobOperator;

    /** The factory the named {@link Job} beans are resolved from. */
    private final ListableBeanFactory beanFactory;

    /**
     * Creates the backend over the batch operator and the bean factory the
     * named jobs are resolved from.
     *
     * @param jobOperator the operator launching the resolved job.
     * @param beanFactory the factory the {@link Job} beans are looked up in.
     */
    public SpringBatchJobPort(final JobOperator jobOperator, final ListableBeanFactory beanFactory) {

        this.jobOperator = jobOperator;
        this.beanFactory = beanFactory;
    }

    @Override
    public BatchJobResult run(final BatchJobRequest request) {

        final Job job = resolveJob(request.jobName());
        final JobParameters parameters = toParameters(request);

        final JobExecution execution = launch(job, parameters);

        return toResult(execution);
    }

    private Job resolveJob(final String jobName) {

        try {

            return beanFactory.getBean(jobName, Job.class);
        } catch (final NoSuchBeanDefinitionException exception) {

            throw new BatchJobException("No batch job registered under name: " + jobName, exception);
        }
    }

    private static JobParameters toParameters(final BatchJobRequest request) {

        final JobParametersBuilder builder = new JobParametersBuilder();

        for (final Map.Entry<String, String> entry: request.parameters().entrySet()) {

            builder.addString(entry.getKey(), entry.getValue());
        }
        builder.addJobParameter(RUN_ID_PARAM, UUID.randomUUID().toString(), String.class, true);
        return builder.toJobParameters();
    }

    @SuppressWarnings({
        "checkstyle:IllegalCatch", "PMD.AvoidCatchingGenericException"
    })
    private JobExecution launch(final Job job, final JobParameters parameters) {

        try {

            return jobOperator.start(job, parameters);
        } catch (final JobExecutionException | RuntimeException exception) {

            throw new BatchJobException("Batch job failed to launch: " + job.getName(), exception);
        }
    }

    private static BatchJobResult toResult(final JobExecution execution) {

        long readCount = 0L;
        long writeCount = 0L;

        for (final StepExecution step: execution.getStepExecutions()) {

            readCount += step.getReadCount();
            writeCount += step.getWriteCount();
        }
        return new BatchJobResult(new UUID(0L, execution.getId()), execution.getStatus().toString(), readCount,
            writeCount);
    }
}
