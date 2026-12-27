package com.moadakku.common.service;

import com.moadakku.common.entity.SchedulerLog;
import com.moadakku.common.enums.SchedulerJobName;
import com.moadakku.common.repository.SchedulerLogRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

// 스케줄러 실행 기록. 결제,구독,주간 추천 스케줄러가 함께 씀
// 스케줄러는 시작할 때 start, 끝나면 finish, 작업이 중간에 멈추면 fail을 부름

@Service
public class SchedulerLogService {

    private final SchedulerLogRepository schedulerLogRepository;

    public SchedulerLogService(SchedulerLogRepository schedulerLogRepository) {
        this.schedulerLogRepository = schedulerLogRepository;
    }

    // 실행 시작. 돌려준 ID를 finish나 fail에 넘긴다
    @Transactional
    public Integer start(SchedulerJobName jobName) {
        return schedulerLogRepository.save(new SchedulerLog(jobName)).getId();
    }

    // 끝까지 실행됨. 처리한 건수를 남긴다
    @Transactional
    public void finish(Integer logId, int successCount, int failCount) {
        getLog(logId).finish(successCount, failCount);
    }

    // 작업 자체가 중간에 멈춤
    @Transactional
    public void fail(Integer logId, String message) {
        getLog(logId).fail(message);
    }

    // ---------- 아래는 이 클래스 안에서만 쓰는 메서드 ----------

    private SchedulerLog getLog(Integer logId) {
        return schedulerLogRepository.findById(logId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "스케줄러 실행 기록이 없습니다."));
    }
}
