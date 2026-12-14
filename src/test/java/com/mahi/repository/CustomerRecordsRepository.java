package com.mahi.repository;

import com.mahi.entity.CustomerRecords;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CustomerRecordsRepository
        extends JpaRepository<CustomerRecords, Long> {

}