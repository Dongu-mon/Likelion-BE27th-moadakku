package com.moadakku.product.repository;

import com.moadakku.product.entity.SleepSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SleepSettingRepository extends JpaRepository<SleepSetting, Integer> {

    Optional<SleepSetting> findByUserId(Integer userId);
}
