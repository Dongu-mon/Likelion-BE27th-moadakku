package com.moadakku.product.service;

import com.moadakku.notification.entity.NotificationSetting;
import com.moadakku.notification.enums.NotificationTypeCode;
import com.moadakku.notification.repository.NotificationSettingRepository;
import com.moadakku.notification.repository.NotificationTypeRepository;
import com.moadakku.product.dto.SleepSettingDto;
import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.entity.SleepSetting;
import com.moadakku.product.enums.UserProductStatus;
import com.moadakku.product.repository.SleepSettingRepository;
import com.moadakku.product.repository.UserProductRepository;
import com.moadakku.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.time.LocalDate;
import java.util.List;

// 잠자는 문구 추천 설정과 잠자는 문구 선별
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SleepProductService {

    private final SleepSettingRepository sleepSettingRepository;
    private final UserProductRepository userProductRepository;
    private final NotificationSettingRepository notificationSettingRepository;
    private final NotificationTypeRepository notificationTypeRepository;
    private final UserRepository userRepository;

    // 설정 조회. 저장한 적이 없으면 기본값을 돌려준다
    public SleepSettingDto getSetting(Integer userId) {
        return SleepSettingDto.from(findSetting(userId), isNotificationEnabled(userId));
    }

    // 설정 저장
    @Transactional
    public SleepSettingDto updateSetting(Integer userId, SleepSettingDto request) {
        // 회원 행을 먼저 잠근다. 첫 저장이 동시에 두 번 들어오면 둘 다 "설정 없음"을 보고 INSERT해서
        // UNIQUE(user_id) 위반으로 500이 났다. 잠그면 두 번째 요청은 첫 번째가 저장한 행을 보고 수정한다
        userRepository.findByIdForUpdate(userId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "회원 정보를 찾을 수 없습니다."));
        SleepSetting sleepSetting = findSetting(userId);
        sleepSetting.update(request.inactiveDays(), request.weekday());
        sleepSettingRepository.save(sleepSetting);
        if (request.notificationEnabled() != null) {
            saveNotificationEnabled(userId, request.notificationEnabled());
        }
        return SleepSettingDto.from(sleepSetting, isNotificationEnabled(userId));
    }

    // 설정한 기간 이상 쓰지 않은 보유 중 문구. 오래 안 쓴 순서이고, 같으면 최근에 등록한 문구가 먼저다
    // 주간 추천에서는 앞의 3개를 쓰면 된다
    public List<UserProductItemResponseDto> getSleepingProducts(Integer userId) {
        LocalDate baseDate = LocalDate.now().minusDays(findSetting(userId).getInactiveDays());
        return userProductRepository.findSleepingItems(userId, UserProductStatus.ACTIVE, baseDate);
    }

    // 주간 추천 알림 수신 여부(notification_setting.is_enabled). 행이 없으면 받는 것으로 본다
    private boolean isNotificationEnabled(Integer userId) {
        return notificationSettingRepository
            .findByUserIdAndNotificationTypeCode(userId, NotificationTypeCode.WEEKLY_SLEEP_RECO)
            .map(NotificationSetting::isEnabled)
            .orElse(true);
    }

    private void saveNotificationEnabled(Integer userId, boolean enabled) {
        NotificationSetting setting = notificationSettingRepository
            .findByUserIdAndNotificationTypeCode(userId, NotificationTypeCode.WEEKLY_SLEEP_RECO).orElse(null);
        if (setting == null) {
            var type = notificationTypeRepository.findByCode(NotificationTypeCode.WEEKLY_SLEEP_RECO)
                .orElseThrow(() -> new IllegalStateException("주간 추천 알림 유형이 등록되어 있지 않습니다."));
            notificationSettingRepository.save(new NotificationSetting(userRepository.getReferenceById(userId), type, enabled));
        } else if (enabled) {
            setting.enable();
        } else {
            setting.disable();
        }
    }

    private SleepSetting findSetting(Integer userId) {
        return sleepSettingRepository.findByUserId(userId).orElseGet(() -> new SleepSetting(userId));
    }
}
