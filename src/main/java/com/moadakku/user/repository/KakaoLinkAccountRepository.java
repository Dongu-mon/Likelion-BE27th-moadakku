package com.moadakku.user.repository;

import com.moadakku.user.entity.KakaoLinkAccount;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface KakaoLinkAccountRepository
        extends JpaRepository<KakaoLinkAccount, Integer> {

    Optional<KakaoLinkAccount> findBySocialUserId(
        String socialUserId
    );

    Optional<KakaoLinkAccount> findByUser_Id(
        Integer userId
    );

    Optional<KakaoLinkAccount> findBySocialUserIdAndLinkedTrue(
        String socialUserId
    );

    boolean existsBySocialUserId(String socialUserId);
}