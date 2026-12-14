package com.mahi.repository;

import com.mahi.entity.CustomerRecords;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CustomerRecordsRepository extends JpaRepository<CustomerRecords,Long> {
}
