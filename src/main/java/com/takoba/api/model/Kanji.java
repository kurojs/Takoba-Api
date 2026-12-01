package com.takoba.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Check;

import java.util.ArrayList;
import java.util.List;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Table(name = "kanji")

@Check(constraints = "stroke_count > 0")
@Check(constraints = "grade BETWEEN 1 AND 10")
@Check(constraints = "jlpt BETWEEN 1 AND 5")
@Check(constraints = "frequency > 0")
@Check(constraints = "radical_number BETWEEN 1 AND 214")

public class Kanji {
    @Id
    @Column(name = "literal", length = 8, nullable = false)
    private String literal;
    @Column(name = "stroke_count", nullable = false)
    private short strokeCount;
    @Column(name = "grade", nullable = true)
    private Short grade;
    @Column(name = "jlpt", nullable = true)
    private Short jlpt;
    @Column(name = "frequency", nullable = true)
    private Integer frequency;
    @Column(name = "radical_number", nullable = false)
    private short radicalNumber;


    @OneToMany(mappedBy = "kanji")
    @OrderBy("position")
    private List<KanjiMeaning> meanings = new ArrayList<>();
    @OneToMany(mappedBy = "kanji")
    @OrderBy("position")
    private List<KanjiReading> readings = new ArrayList<>();


}
