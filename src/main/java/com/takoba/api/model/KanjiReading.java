package com.takoba.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "kanji_reading", uniqueConstraints = @UniqueConstraint(columnNames = {"kanji_literal", "type", "position"}))
@Check(constraints = "type in ('on', 'kun')")
public class KanjiReading {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "kanji_literal", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Kanji kanji;

    @Column(name = "type", nullable = false, columnDefinition = "VARCHAR(3)")
    private String type;

    @Column(name = "value", nullable = false, columnDefinition = "TEXT")
    private String value;

    @Column(name = "position", nullable = false)
    private short position;

}
