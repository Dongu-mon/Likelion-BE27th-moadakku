package com.moadakku.common.enums;

public enum SchedulerLogStatus {
    RUNNING,    // 실행 중
    SUCCESS,    // 끝까지 실행됨 (일부 건이 실패해도 포함)
    FAILED      // 작업 자체가 중간에 멈춤
}
