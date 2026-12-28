package com.moadakku.report.entity;


import com.moadakku.common.entity.BaseEntity;
import com.moadakku.report.enums.ReportAction;
import com.moadakku.report.enums.ReportReasonType;
import com.moadakku.report.enums.ReportStatus;
import com.moadakku.report.enums.ReportTargetType;
import com.moadakku.user.entity.User;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name="report")
public class Report extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Integer id;

    @Enumerated(EnumType.STRING)
    @Column(name="target_type", nullable = false, length = 20)
    private ReportTargetType targetType;

    @Column(name="target_id", nullable = false)
    private Integer targetId;


    @Enumerated(EnumType.STRING)
    @Column(name="reason_type", nullable = false, length = 20)
    private ReportReasonType reasonType;

    @Column(length = 500)
    private String content; //ETC 내용 필수

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reporter_id", nullable = false)
    private User reporter;

    @Enumerated(EnumType.STRING)
    @Column(name = "handle_status", nullable = false, length = 20)
    private ReportStatus status = ReportStatus.PENDING;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "handler_id")
    private User handler;     // 처리한 관리자 (처리 전에는 null)

    @Column(length = 500)
    private String memo;      // 관리자 처리 메모

    @Column(name = "handled_at")
    private LocalDateTime handledAt;

    public Report(ReportTargetType targetType, Integer targetId,
                  ReportReasonType reasonType, String content, User reporter) {
        this.targetType = targetType;
        this.targetId = targetId;
        this.reasonType = reasonType;
        this.content = content;
        this.reporter = reporter;
    }

    // 관리자 처리. 대기 중인 신고만 처리할 수 있다
    public void handle(ReportAction action, User handler, String memo) {
        if (this.status != ReportStatus.PENDING) {
            throw new IllegalStateException("이미 처리된 신고입니다.");
        }
        this.status = action.getResult();
        this.handler = handler;
        this.memo = memo;
        this.handledAt = LocalDateTime.now();
    }

    public boolean isPending() {
        return this.status == ReportStatus.PENDING;
    }



}
