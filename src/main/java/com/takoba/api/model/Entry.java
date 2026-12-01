package com.takoba.api.model;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Entity
@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
@Table(name = "entry")
public class Entry {

    @Id
    private Long id;

    @Column(name = "is_common", nullable = false)
    private boolean common;

    @OneToMany(mappedBy = "entry")
    @OrderBy("position")
    private List<EntryKanji> kanjiForms = new ArrayList<>();

    @OneToMany(mappedBy = "entry")
    @OrderBy("position")
    private List<EntryKana> kanaForms = new ArrayList<>();

    @OneToMany(mappedBy = "entry")
    @OrderBy("position")
    private List<Sense> senses = new ArrayList<>();
}
