package com.moadakku.product.service;

import com.moadakku.product.dto.SleepSettingDto;
import com.moadakku.product.dto.UserProductItemResponseDto;
import com.moadakku.product.entity.SleepSetting;
import com.moadakku.product.enums.UserProductStatus;
import com.moadakku.product.repository.SleepSettingRepository;
import com.moadakku.product.repository.UserProductRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

// 잠자는 문구 추천 설정과 잠자는 문구 선별
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SleepProductService {

    private final SleepSettingRepository sleepSettingRepository;
    private final UserProductRepository userProductRepository;

    // 설정 조회. 저장한 적이 없으면 기본값을 돌려준다
    public SleepSettingDto getSetting(Integer userId) {
        return SleepSettingDto.from(findSetting(userId));
    }

    // 설정 저장
    @Transactional
    public SleepSettingDto updateSetting(Integer userId, SleepSettingDto request) {
        SleepSetting sleepSetting = findSetting(userId);
        sleepSetting.update(request.inactiveDays(), request.weekday());
        return SleepSettingDto.from(sleepSettingRepository.save(sleepSetting));
    }

    // 설정한 기간 이상 쓰지 않은 보유 중 문구. 오래 안 쓴 순서이고, 같으면 최근에 등록한 문구가 먼저다
    // 주간 추천에서는 앞의 3개를 쓰면 된다
    public List<UserProductItemResponseDto> getSleepingProducts(Integer userId) {
        LocalDate baseDate = LocalDate.now().minusDays(findSetting(userId).getInactiveDays());
        return userProductRepository.findSleepingItems(userId, UserProductStatus.ACTIVE, baseDate);
    }

    private SleepSetting findSetting(Integer userId) {
        return sleepSettingRepository.findByUserId(userId).orElseGet(() -> new SleepSetting(userId));
    }
}
