package com.takoba.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import org.hibernate.type.SqlTypes;


@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "kanji_meaning", uniqueConstraints = @UniqueConstraint(columnNames = {"kanji_literal", "lang", "position"}))
@Check(constraints = "lang in ('en', 'es', 'fr', 'pt')")
public class KanjiMeaning {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "kanji_literal", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kanji kanji;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "lang", nullable = false, columnDefinition = "CHAR(2)")
    private String lang;

    @Column(name = "text", nullable = false, columnDefinition = "TEXT")
    private String text;

    @Column(name = "position", nullable = false)
    private short position;

}
