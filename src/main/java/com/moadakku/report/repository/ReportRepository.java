package com.moadakku.report.repository;

import com.moadakku.report.entity.Report;
import com.moadakku.report.enums.ReportTargetType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReportRepository extends JpaRepository<Report, Integer> {

    // 같은 회원이 같은 대상을 이미 신고했는지 확인
    boolean existsByReporter_IdAndTargetTypeAndTargetId(Integer reporterId,
                                                        ReportTargetType targetType,
                                                        Integer targetId);
}
