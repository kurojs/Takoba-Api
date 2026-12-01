package com.takoba.api.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Check;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Table(name = "sentence")
@Check(constraints = "lang ~ '^[a-z]{3}$'")
public class Sentence {
    @Id
    private Long id;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "lang", nullable = false, columnDefinition = "CHAR(3)")
    private String lang;

    @Column(name = "text", nullable = false, columnDefinition = "TEXT")
    private String text;

}
