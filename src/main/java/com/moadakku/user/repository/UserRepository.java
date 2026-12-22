package com.moadakku.user.repository;

import com.moadakku.user.entity.User;
import com.moadakku.user.enums.UserStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Integer> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select u from User u where u.id = :id")
    Optional<User> findByIdForUpdate(@Param("id") Integer id);

    Optional<User> findByLoginId(String loginId);

    Optional<User> findByEmail(String email);

    boolean existsByLoginId(String loginId);

    boolean existsByEmail(String email);
    boolean existsByNickname(String nickname);

    // 관리자 회원 목록: 키워드(아이디·닉네임) + 상태 검색, 페이징
    @Query("""
          select u from User u
          where (:keyword is null
                 or u.loginId like concat('%', :keyword, '%')
                 or u.nickname like concat('%', :keyword, '%'))
            and (:status is null or u.status = :status)
          """)
    Page<User> searchUsers(@Param("keyword") String keyword,
                           @Param("status") UserStatus status,
                           Pageable pageable);

}
