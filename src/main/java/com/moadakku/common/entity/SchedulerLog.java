package com.moadakku.common.entity;

import com.moadakku.common.enums.SchedulerJobName;
import com.moadakku.common.enums.SchedulerLogStatus;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

// 스케줄러 실행 기록
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "scheduler_log")
public class SchedulerLog extends BaseEntity {

    private static final int MESSAGE_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(name = "job_name", nullable = false, length = 50)
    private SchedulerJobName jobName;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    // 실행 중이면 null
    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SchedulerLogStatus status = SchedulerLogStatus.RUNNING;

    @Column(name = "success_count", nullable = false)
    private int successCount;

    @Column(name = "fail_count", nullable = false)
    private int failCount;

    // 오류 요약
    @Column(length = MESSAGE_MAX_LENGTH)
    private String message;

    public SchedulerLog(SchedulerJobName jobName) {
        this.jobName = jobName;
        this.startedAt = LocalDateTime.now();
    }

    // 끝까지 실행됨
    public void finish(int successCount, int failCount) {
        this.status = SchedulerLogStatus.SUCCESS;
        this.successCount = successCount;
        this.failCount = failCount;
        this.endedAt = LocalDateTime.now();
    }

    // 작업 자체가 중간에 멈춤
    public void fail(String message) {
        this.status = SchedulerLogStatus.FAILED;
        this.message = cut(message);
        this.endedAt = LocalDateTime.now();
    }

    // 오류 메시지가 컬럼 길이보다 길면 저장에 실패하므로 자른다
    private String cut(String message) {
        if (message == null || message.length() <= MESSAGE_MAX_LENGTH) {
            return message;
        }
        return message.substring(0, MESSAGE_MAX_LENGTH);
    }
}
