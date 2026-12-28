package com.moadakku.reco.repository;

import com.moadakku.reco.entity.RecoCombination;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RecoCombinationRepository extends JpaRepository<RecoCombination, Integer> {

    Optional<RecoCombination> findFirstByRecoSessionIdOrderByIdAsc(Integer recoSessionId);
}
