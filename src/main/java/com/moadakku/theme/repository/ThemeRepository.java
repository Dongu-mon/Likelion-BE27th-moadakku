package com.moadakku.theme.repository;

import com.moadakku.theme.entity.Theme;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ThemeRepository extends JpaRepository<Theme, Integer> {

    List<Theme> findAllByOrderByIdAsc();
}
