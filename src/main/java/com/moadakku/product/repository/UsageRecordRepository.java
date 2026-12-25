package com.moadakku.product.repository;

import com.moadakku.product.entity.UsageRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsageRecordRepository extends JpaRepository<UsageRecord, Integer> {
}
