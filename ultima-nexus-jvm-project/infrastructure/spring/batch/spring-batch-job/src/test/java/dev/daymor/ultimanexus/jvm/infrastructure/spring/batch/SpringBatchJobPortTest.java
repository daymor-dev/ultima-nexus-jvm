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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.batch.core.BatchStatus;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.JobExecution;
import org.springframework.batch.core.job.JobExecutionException;
import org.springframework.batch.core.job.JobInstance;
import org.springframework.batch.core.job.parameters.JobParameter;
import org.springframework.batch.core.job.parameters.JobParameters;
import org.springframework.batch.core.launch.JobOperator;
import org.springframework.batch.core.step.StepExecution;
import org.springframework.beans.factory.ListableBeanFactory;
import org.springframework.beans.factory.NoSuchBeanDefinitionException;

import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobException;
import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobRequest;
import dev.daymor.ultimanexus.jvm.application.contract.batch.BatchJobResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;

/**
 * Unit tests for {@link SpringBatchJobPort}.
 *
 * @author Malcolm Rozé
 * @since  0.9.0
 */
@ExtendWith(MockitoExtension.class)
class SpringBatchJobPortTest {

    /** Sample job name. */
    private static final String JOB = "customerImport";

    /** Sample execution id. */
    private static final long EXECUTION_ID = 42L;

    /** The run-id parameter every launch carries. */
    private static final String RUN_ID_PARAM = "ultimaNexus.batch.runId";

    /** Sample read count. */
    private static final long READ_COUNT = 10L;

    /** Sample write count. */
    private static final long WRITE_COUNT = 9L;

    /** The mocked operator the port launches jobs through. */
    @Mock
    private JobOperator jobOperator;

    /** The mocked factory the named job beans are resolved from. */
    @Mock
    private ListableBeanFactory beanFactory;

    /** The mocked job resolved by name. */
    @Mock
    private Job job;

    @Test
    void shouldMapExecutionCountsWhenJobCompletes() throws JobExecutionException {

        final JobExecution execution = completedExecution();
        given(beanFactory.getBean(JOB, Job.class)).willReturn(job);
        given(jobOperator.start(eq(job), any(JobParameters.class))).willReturn(execution);
        final SpringBatchJobPort port = new SpringBatchJobPort(jobOperator, beanFactory);

        final BatchJobResult result = port.run(BatchJobRequest.of(JOB));

        assertThat(result.status()).isEqualTo("COMPLETED");
        assertThat(result.readCount()).isEqualTo(READ_COUNT);
        assertThat(result.writeCount()).isEqualTo(WRITE_COUNT);
    }

    @Test
    void shouldLaunchNamedJobWithParameters() throws JobExecutionException {

        given(beanFactory.getBean(JOB, Job.class)).willReturn(job);
        given(jobOperator.start(eq(job), any(JobParameters.class))).willReturn(completedExecution());
        final SpringBatchJobPort port = new SpringBatchJobPort(jobOperator, beanFactory);

        port.run(BatchJobRequest.of(JOB, Map.of("storageKey", "customers.csv")));

        then(jobOperator).should().start(eq(job), any(JobParameters.class));
    }

    @Test
    void shouldIdentifyEachLaunchByItsRunIdWhenJobHasNoParameters() throws JobExecutionException {

        final ArgumentCaptor<JobParameters> parameters = ArgumentCaptor.forClass(JobParameters.class);
        given(beanFactory.getBean(JOB, Job.class)).willReturn(job);
        given(jobOperator.start(eq(job), any(JobParameters.class))).willReturn(completedExecution());
        final SpringBatchJobPort port = new SpringBatchJobPort(jobOperator, beanFactory);

        port.run(BatchJobRequest.of(JOB));

        then(jobOperator).should().start(eq(job), parameters.capture());
        final JobParameter<?> runId = parameters.getValue().getParameter(RUN_ID_PARAM);
        assertThat(runId).isNotNull();
        assertThat(runId.identifying()).isTrue();
    }

    @Test
    void shouldThrowBatchJobExceptionWhenJobBeanMissing() {

        given(beanFactory.getBean(JOB, Job.class)).willThrow(new NoSuchBeanDefinitionException(JOB));
        final SpringBatchJobPort port = new SpringBatchJobPort(jobOperator, beanFactory);
        final BatchJobRequest request = BatchJobRequest.of(JOB);

        assertThatThrownBy(() -> port.run(request)).isInstanceOf(BatchJobException.class).hasMessageContaining(JOB);
    }

    @Test
    void shouldThrowBatchJobExceptionWhenLaunchFails() throws JobExecutionException {

        given(beanFactory.getBean(JOB, Job.class)).willReturn(job);
        given(jobOperator.start(eq(job), any(JobParameters.class))).willThrow(new IllegalStateException("boom"));
        given(job.getName()).willReturn(JOB);
        final SpringBatchJobPort port = new SpringBatchJobPort(jobOperator, beanFactory);
        final BatchJobRequest request = BatchJobRequest.of(JOB);

        assertThatThrownBy(() -> port.run(request)).isInstanceOf(BatchJobException.class);
    }

    private static JobExecution completedExecution() {

        final JobInstance instance = new JobInstance(1L, JOB);
        final JobExecution execution = new JobExecution(EXECUTION_ID, instance, new JobParameters());
        execution.setStatus(BatchStatus.COMPLETED);
        final StepExecution step = new StepExecution(1L, "step", execution);
        step.setReadCount(READ_COUNT);
        step.setWriteCount(WRITE_COUNT);
        execution.addStepExecution(step);
        return execution;
    }
}
