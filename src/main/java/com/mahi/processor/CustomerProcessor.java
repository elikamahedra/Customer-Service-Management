package com.mahi.processor;

import com.mahi.entity.CustomerRecords;
import org.springframework.batch.item.ItemProcessor;
import org.springframework.stereotype.Component;

@Component
public class CustomerProcessor
        implements ItemProcessor<CustomerRecords, CustomerRecords> {

    @Override
    public CustomerRecords process(CustomerRecords customer) {

        if (customer.getCustomerName() == null ||
                customer.getEmail() == null ||
                customer.getEmail().isBlank()) {

            return null;
        }

        System.out.println(
                Thread.currentThread().getName()
                        + " processing "
                        + customer.getCustomerName()
        );

        return customer;
    }
}