package com.mahi.config;

import com.mahi.entity.CustomerRecords;
import com.mahi.processor.CustomerProcessor;

import jakarta.persistence.EntityManagerFactory;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.Step;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.core.partition.support.Partitioner;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.scope.context.StepSynchronizationManager;
import org.springframework.batch.item.ExecutionContext;
import org.springframework.batch.item.ItemWriter;
import org.springframework.batch.item.file.FlatFileItemReader;
import org.springframework.batch.item.file.mapping.BeanWrapperFieldSetMapper;
import org.springframework.batch.item.file.mapping.DefaultLineMapper;
import org.springframework.batch.item.file.transform.DelimitedLineTokenizer;
import org.springframework.batch.item.database.JpaItemWriter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.task.TaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.transaction.PlatformTransactionManager;

import java.util.HashMap;
import java.util.Map;

@Configuration
public class CustomerBatchConfig {

    // 1. Configure 10 worker threads
    @Bean
    public TaskExecutor taskExecutor() {

        ThreadPoolTaskExecutor executor =
                new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(10);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(0);
        executor.setThreadNamePrefix("Customer-Worker-");

        return executor;
    }

    // 2. Divide 20,000 CSV records into 10 partitions
    @Bean
    public Partitioner customerPartitioner() {

        return gridSize -> {

            int totalRecords = 20000;
            int recordsPerPartition = 2000;

            Map<String, ExecutionContext> partitions =
                    new HashMap<>();

            for (int i = 0; i < 10; i++) {

                int startId = i * recordsPerPartition;
                int endId = (i + 1) * recordsPerPartition;

                ExecutionContext context =
                        new ExecutionContext();

                context.putInt("startId", startId);
                context.putInt("endId", endId);

                partitions.put("partition" + i, context);
            }

            return partitions;
        };
    }

    // 3. CSV reader - each worker reads its own range
    @Bean
    @org.springframework.batch.core.configuration.annotation.StepScope
    public FlatFileItemReader<CustomerRecords> customerReader(
            @Value("#{stepExecutionContext['startId']}") Integer startId,
            @Value("#{stepExecutionContext['endId']}") Integer endId) {

        FlatFileItemReader<CustomerRecords> reader =
                new FlatFileItemReader<>();

        reader.setName("customerCsvReader");
        reader.setResource(
                new FileSystemResource(
                        "src/main/resources/customers.csv"
                )
        );

        reader.setLinesToSkip(1);

        DelimitedLineTokenizer tokenizer =
                new DelimitedLineTokenizer();

        tokenizer.setNames(
                "customerName",
                "email",
                "mobileNumber",
                "address"
        );

        BeanWrapperFieldSetMapper<CustomerRecords> fieldSetMapper =
                new BeanWrapperFieldSetMapper<>();

        fieldSetMapper.setTargetType(CustomerRecords.class);

        DefaultLineMapper<CustomerRecords> lineMapper =
                new DefaultLineMapper<>();

        lineMapper.setLineTokenizer(tokenizer);
        lineMapper.setFieldSetMapper(fieldSetMapper);

        reader.setLineMapper(lineMapper);

        // Read only the assigned record range
        reader.setCurrentItemCount(startId);
        reader.setMaxItemCount(endId);

        return reader;
    }

    // 4. Save records into MySQL
    @Bean
    public ItemWriter<CustomerRecords> customerWriter(
            EntityManagerFactory entityManagerFactory) {

        JpaItemWriter<CustomerRecords> writer =
                new JpaItemWriter<>();

        writer.setEntityManagerFactory(entityManagerFactory);

        return writer;
    }

    // 5. Worker step
    @Bean
    public Step customerWorkerStep(
            JobRepository jobRepository,
            PlatformTransactionManager transactionManager,
            FlatFileItemReader<CustomerRecords> customerReader,
            CustomerProcessor customerProcessor,
            ItemWriter<CustomerRecords> customerWriter) {

        return new StepBuilder(
                "customerWorkerStep",
                jobRepository
        )
                .<CustomerRecords, CustomerRecords>chunk(
                        200, transactionManager
                )
                .reader(customerReader)
                .processor(customerProcessor)
                .writer(customerWriter)
                .build();
    }

    // 6. Master step
    @Bean
    public Step customerMasterStep(
            JobRepository jobRepository,
            Step customerWorkerStep,
            Partitioner customerPartitioner,
            TaskExecutor taskExecutor) {

        return new StepBuilder(
                "customerMasterStep",
                jobRepository
        )
                .partitioner(
                        "customerWorkerStep",
                        customerPartitioner
                )
                .step(customerWorkerStep)
                .gridSize(10)
                .taskExecutor(taskExecutor)
                .build();
    }

    // 7. Batch job
    @Bean
    public Job customerJob(
            JobRepository jobRepository,
            Step customerMasterStep) {

        return new JobBuilder(
                "customerJob",
                jobRepository
        )
                .start(customerMasterStep)
                .build();
    }
}
