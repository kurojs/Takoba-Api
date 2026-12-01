package com.takoba.api.repository;

import com.takoba.api.model.Entry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;


public interface EntryRepository extends JpaRepository<Entry, Long> {

    @Query(
            value = """
                    SELECT e.id
                    FROM entry e
                    LEFT JOIN entry_kanji ek ON ek.entry_id = e.id AND ek.text = :text
                    LEFT JOIN entry_kana eka ON eka.entry_id = e.id AND eka.text = :text
                    WHERE ek.id IS NOT NULL OR eka.id IS NOT NULL
                    GROUP BY e.id, e.is_common
                    ORDER BY e.is_common DESC,
                             COALESCE(MIN(ek.position), MIN(eka.position)) ASC,
                             e.id ASC
                    LIMIT :limit
                    
                    """
            , nativeQuery = true)
    List<Long> findIdsByFormExact(@Param("text") String text,
                                  @Param("limit") int limit);

    @Query(value = """
            SELECT e.id
            FROM entry e
            LEFT JOIN entry_kanji ek ON ek.entry_id = e.id AND ek.text LIKE :pattern ESCAPE '\\'
            LEFT JOIN entry_kana eka ON eka.entry_id = e.id AND eka.text LIKE :pattern ESCAPE '\\'
            WHERE ek.id IS NOT NULL OR eka.id IS NOT NULL
            GROUP BY e.id, e.is_common
            ORDER BY e.is_common DESC,
                     COALESCE(MIN(ek.position), MIN(eka.position)) ASC,
                     e.id ASC
            LIMIT :limit
            
            """, nativeQuery = true)
    List<Long> findIdsByFormPrefix(@Param("pattern") String pattern, @Param("limit") int limit);

    @Query(value = """
            SELECT e.id
            FROM entry e
            LEFT JOIN entry_kanji ek ON ek.entry_id = e.id AND ek.text LIKE :pattern ESCAPE '\\'
            LEFT JOIN entry_kana eka ON eka.entry_id = e.id AND eka.text LIKE :pattern ESCAPE '\\'
            WHERE ek.id IS NOT NULL OR eka.id IS NOT NULL
            GROUP BY e.id, e.is_common
            ORDER BY e.is_common DESC,
                     COALESCE(MIN(ek.position), MIN(eka.position)) ASC,
                     e.id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Long> findIdsByFormContains(@Param("pattern") String pattern, @Param("limit") int limit);

    @Query(value = """
            
            SELECT e.id
            FROM entry e
            JOIN sense s ON s.entry_id = e.id
            JOIN gloss g ON g.sense_id = s.id
            WHERE g.lang = :lang
              AND g.text ILIKE :pattern ESCAPE '\\'
            GROUP BY e.id, e.is_common
            ORDER BY BOOL_OR(LOWER(g.text) = LOWER(TRIM(BOTH '%' FROM :pattern))) DESC,
                     e.is_common DESC,
                     MIN(s.position) ASC,
                     e.id ASC
            LIMIT :limit
            """, nativeQuery = true)
    List<Long> findIdsByGloss(@Param("lang") String lang, @Param("pattern") String pattern, @Param("limit") int limit);


}
