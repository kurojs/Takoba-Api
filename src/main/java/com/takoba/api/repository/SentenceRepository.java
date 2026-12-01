package com.takoba.api.repository;

import com.takoba.api.model.Sentence;
import com.takoba.api.model.SentenceLink;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface SentenceRepository extends JpaRepository<Sentence, Long> {
    @Query(value = """
            SELECT *
            FROM sentence
            WHERE lang = 'jpn'
              AND text LIKE :pattern ESCAPE '\\'
            ORDER BY length(text) ASC,
                     id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Sentence> findJapaneseContaining(@Param("pattern") String pattern, @Param("limit") int limit);

    @Query(value = """
                    SELECT sl
                    FROM SentenceLink sl
                    JOIN FETCH sl.translation t
                    WHERE sl.sentence.id IN :sentenceIds
                    AND t.lang IN :langs
            """)
    List<SentenceLink> findLinks(@Param("sentenceIds") Collection<Long> sentenceIds, @Param("langs") Collection<String> langs);

}
