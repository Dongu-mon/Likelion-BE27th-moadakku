package com.moadakku.report.repository;

import com.moadakku.report.entity.Report;
import com.moadakku.report.enums.ReportStatus;
import com.moadakku.report.enums.ReportTargetType;
import com.moadakku.user.entity.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface ReportRepository extends JpaRepository<Report, Integer> {

    // 같은 회원이 같은 대상을 이미 신고했는지 확인
    boolean existsByReporter_IdAndTargetTypeAndTargetId(Integer reporterId,
                                                        ReportTargetType targetType,
                                                        Integer targetId);

    // 관리자 목록: 대상 종류, 처리 상태 필터(없으면 전체), 최신순
    @Query("""
          select r from Report r
          where (:targetType is null or r.targetType = :targetType)
            and (:status is null or r.status = :status)
          order by r.createdAt desc, r.id desc
          """)
    Page<Report> findForAdmin(@Param("targetType") ReportTargetType targetType,
                              @Param("status") ReportStatus status,
                              Pageable pageable);

    // 처리할 때 신고를 잠그고 읽기
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Report r where r.id = :id")
    Optional<Report> findByIdForUpdate(@Param("id") Integer id);

    // 같은 대상에 대기 중인 신고 수 (검토 화면 표시용)
    long countByTargetTypeAndTargetIdAndStatus(ReportTargetType targetType, Integer targetId, ReportStatus status);

    // 같은 대상의 다른 대기 신고를 같은 결과로 한 번에 처리
    @Modifying(flushAutomatically = true)
    @Query("""
          update Report r
          set r.status = :result, r.handler = :handler, r.memo = :memo, r.handledAt = :handledAt
          where r.targetType = :targetType and r.targetId = :targetId
            and r.status = :pending and r.id <> :reportId
          """)
    int handlePendingOfSameTarget(@Param("targetType") ReportTargetType targetType,
                                  @Param("targetId") Integer targetId,
                                  @Param("reportId") Integer reportId,
                                  @Param("pending") ReportStatus pending,
                                  @Param("result") ReportStatus result,
                                  @Param("handler") User handler,
                                  @Param("memo") String memo,
                                  @Param("handledAt") LocalDateTime handledAt);
}
