package com.moadakku.reco.repository;

import com.moadakku.reco.entity.RecoImageColor;
import org.springframework.data.repository.Repository;

import java.util.Collection;
import java.util.List;

public interface RecoImageColorRepository extends Repository<RecoImageColor, Integer> {

    List<RecoImageColor> findAllByPostImageIdIn(Collection<Integer> postImageIds);
}
