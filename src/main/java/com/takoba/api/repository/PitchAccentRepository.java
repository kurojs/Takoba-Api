package com.takoba.api.repository;

import com.takoba.api.model.PitchAccent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PitchAccentRepository extends JpaRepository<PitchAccent, Long> {

    Optional<PitchAccent> findFirstByWordAndReadingOrderByIdAsc(String word, String reading);

}
