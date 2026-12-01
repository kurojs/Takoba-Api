package com.takoba.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.ArrayList;
import java.util.List;

@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(
        name = "sense", uniqueConstraints = {
        @UniqueConstraint(columnNames = {"entry_id", "position"})
})
public class Sense {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "entry_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Entry entry;

    @Column(name = "position", nullable = false)
    private short position;

    @Column(name = "pos", nullable = true, columnDefinition = "TEXT")
    private String pos;

    @OneToMany(mappedBy = "sense")
    @OrderBy("position")
    private List<Gloss> glosses = new ArrayList<>();

}
