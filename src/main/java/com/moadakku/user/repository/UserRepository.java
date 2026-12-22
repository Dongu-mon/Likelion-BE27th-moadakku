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

import java.time.LocalDateTime;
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

    // 나를 제외하고 같은 닉네임을 쓰는 회원이 있는지
    boolean existsByNicknameAndIdNot(String nickname, Integer id);

    // 관리자 대시보드: 특정 상태(탈퇴 등)가 아닌 회원 수
    long countByStatusNot(UserStatus status);

    // 관리자 대시보드: 특정 시각 이후 가입한 회원 수
    long countByCreatedAtGreaterThanEqual(LocalDateTime from);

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
