package com.takoba.api.repository;

import com.takoba.api.model.Kanji;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface KanjiRepository extends JpaRepository<Kanji, String> {
    @Query(value = """
            SELECT DISTINCT k.*
            FROM kanji k
            JOIN kanji_meaning km ON km.kanji_literal = k.literal
            WHERE km.lang = :lang
              AND km.text ILIKE :pattern ESCAPE '\\'
            ORDER BY k.frequency ASC NULLS LAST,
                     k.literal ASC
            LIMIT :limit
            
            """, nativeQuery = true)
    List<Kanji> findByMeaning(@Param("lang") String lang, @Param("pattern") String pattern, @Param("limit") int limit);

}
