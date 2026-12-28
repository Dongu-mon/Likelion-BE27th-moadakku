package com.moadakku.reco.repository;

import com.moadakku.reco.entity.RecoImageTheme;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;

public interface RecoImageThemeRepository extends Repository<RecoImageTheme, Integer> {

    List<RecoImageTheme> findAllByPostImageIdIn(Collection<Integer> postImageIds);
}
