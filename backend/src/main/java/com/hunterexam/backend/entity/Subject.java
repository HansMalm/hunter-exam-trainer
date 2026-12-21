package com.hunterexam.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Represents a hunter-exam subject (e.g. "Jaktetik", "Ekologi").
 * <p>
 * Questions are grouped by subject for both practice sessions and mock exams.
 */
@Entity
@Getter
@Setter
@NoArgsConstructor
public class Subject {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    @Column(nullable = false)
    private String description;

    /**
     * Whether this subject's questions can be picked for a mock exam.
     * Practice rounds use every subject, whatever this says.
     * <p>
     * The column default fills in existing rows when the column is added,
     * so every subject starts as part of the mock exam.
     */
    @Column(nullable = false, columnDefinition = "boolean default true")
    private boolean includedInMockExam = true;
}
