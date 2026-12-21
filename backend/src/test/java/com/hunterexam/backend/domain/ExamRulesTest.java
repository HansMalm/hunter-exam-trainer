package com.hunterexam.backend.domain;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The pass mark for the mock exam. Every place that shows pass/fail reads
 * from {@link ExamRules}, so this is the one place the rule is verified.
 */
class ExamRulesTest {

    private final ExamRules rules = new ExamRules(70, 60, 60);

    @Test
    void sixtyOfSeventyPasses() {
        assertThat(rules.isPassed(60, 70)).isTrue();
    }

    @Test
    void fiftyNineOfSeventyFails() {
        assertThat(rules.isPassed(59, 70)).isFalse();
    }

    @Test
    void moreThanSixtyStillPasses() {
        assertThat(rules.isPassed(70, 70)).isTrue();
    }

    @Test
    void wrongTotalNeverPasses() {
        // An old attempt with fewer questions can't pass by accident.
        assertThat(rules.isPassed(60, 10)).isFalse();
    }

    @Test
    void otherRulesUseTheirOwnNumbers() {
        ExamRules stricter = new ExamRules(80, 70, 60);

        assertThat(stricter.isPassed(69, 80)).isFalse();
        assertThat(stricter.isPassed(70, 80)).isTrue();
    }

    @Test
    void passMarkAboveTheTotalIsRejected() {
        assertThatThrownBy(() -> new ExamRules(70, 71, 60))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void timeLimitOfZeroIsRejected() {
        assertThatThrownBy(() -> new ExamRules(70, 60, 0))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
