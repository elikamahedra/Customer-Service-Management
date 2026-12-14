package com.mahi.controller;

import com.mahi.entity.CustomerRecords;
import com.mahi.repository.CustomerRecordsRepository;
import com.mahi.exception.BatchJobException;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.batch.core.Job;
import org.springframework.batch.core.JobExecution;
import org.springframework.batch.core.JobParameters;
import org.springframework.batch.core.JobParametersBuilder;
import org.springframework.batch.core.launch.JobLauncher;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/customers")
public class CustomerRecordsController {

    private static final Logger log =
            LoggerFactory.getLogger(CustomerRecordsController.class);

    private final JobLauncher jobLauncher;
    private final Job customerJob;
    private final CustomerRecordsRepository repository;

    public CustomerRecordsController(
            JobLauncher jobLauncher,
            Job customerJob,
            CustomerRecordsRepository repository) {

        this.jobLauncher = jobLauncher;
        this.customerJob = customerJob;
        this.repository = repository;
    }

    // Start batch processing
    @PostMapping("/batch/start")
    public ResponseEntity<Map<String, Object>> startBatch() {

        log.info("Customer CSV batch request received");

        try {

            JobParameters parameters =
                    new JobParametersBuilder()
                            .addLong("startAt", System.currentTimeMillis())
                            .toJobParameters();

            JobExecution execution =
                    jobLauncher.run(customerJob, parameters);

            log.info("Customer batch execution ID: {}",
                    execution.getId());

            log.info("Customer batch status: {}",
                    execution.getStatus());

            if (execution.getStatus().isUnsuccessful()) {
                throw new BatchJobException(
                        "Customer batch failed: "
                                + execution.getExitStatus().getExitDescription()
                );
            }

            Map<String, Object> response = new HashMap<>();

            response.put("message", "Customer batch executed");
            response.put("jobExecutionId", execution.getId());
            response.put("status", execution.getStatus().toString());

            return ResponseEntity.ok(response);

        } catch (BatchJobException e) {

            throw e;

        } catch (Exception e) {

            log.error("Error while starting customer batch", e);

            throw new BatchJobException(
                    "Unable to start customer batch", e
            );
        }
    }

    // Get all customers
    @GetMapping
    public ResponseEntity<List<CustomerRecords>> getAllCustomers() {

        log.info("Fetching all customer records");

        List<CustomerRecords> customers = repository.findAll();

        log.info("Total customers retrieved: {}", customers.size());

        return ResponseEntity.ok(customers);
    }

    // Get customer by ID
    @GetMapping("/{id}")
    public ResponseEntity<CustomerRecords> getCustomerById(
            @PathVariable Long id) {

        log.info("Fetching customer with ID: {}", id);

        CustomerRecords customer = repository.findById(id)
                .orElseThrow(() -> new RuntimeException(
                        "Customer not found with ID: " + id
                ));

        log.info("Customer found with ID: {}", id);

        return ResponseEntity.ok(customer);
    }

    // Get total customer count
    @GetMapping("/count")
    public ResponseEntity<Map<String, Long>> getCustomerCount() {

        log.info("Fetching total customer count");

        long count = repository.count();

        log.info("Total customer count: {}", count);

        Map<String, Long> response = new HashMap<>();
        response.put("totalCustomers", count);

        return ResponseEntity.ok(response);
    }
}
