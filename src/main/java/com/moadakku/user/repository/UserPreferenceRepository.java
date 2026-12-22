package com.moadakku.user.repository;

import com.moadakku.user.entity.UserPreference;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserPreferenceRepository extends JpaRepository<UserPreference, Integer> {

    // 색상·테마 이름까지 한 번에 조회
    @EntityGraph(attributePaths = {"color", "theme"})
    Optional<UserPreference> findByUser_Id(Integer userId);

    boolean existsByUser_Id(Integer userId);
}
