package com.takoba.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Check;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "pitch_accent")
@Check(constraints = "downstep >= 0")
public class PitchAccent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "word", nullable = false, columnDefinition = "TEXT")
    private String word;

    @Column(name = "reading", nullable = false, columnDefinition = "TEXT")
    private String reading;

    @Column(name = "downstep", nullable = false)
    private short downstep;

}
