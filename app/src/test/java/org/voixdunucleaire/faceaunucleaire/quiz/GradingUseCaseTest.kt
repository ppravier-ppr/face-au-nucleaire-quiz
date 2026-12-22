package org.voixdunucleaire.faceaunucleaire.quiz

import org.junit.Assert.assertEquals
import org.junit.Test
import org.voixdunucleaire.faceaunucleaire.quiz.domain.GradingUseCase

class GradingUseCaseTest {

    private val grader = GradingUseCase()

    @Test
    fun computesExpectedFrenchGradeLabelsAcrossAllBuckets() {
        assertEquals("Expert du nucléaire !", grader.grade(10, 10).labelFr)
        assertEquals(100, grader.grade(10, 10).percentage)

        assertEquals("Très solide !", grader.grade(8, 10).labelFr)
        assertEquals(80, grader.grade(8, 10).percentage)

        assertEquals("Bon niveau", grader.grade(6, 10).labelFr)
        assertEquals(60, grader.grade(6, 10).percentage)

        assertEquals("En progrès", grader.grade(4, 10).labelFr)
        assertEquals(40, grader.grade(4, 10).percentage)

        assertEquals("À approfondir", grader.grade(3, 10).labelFr)
        assertEquals(30, grader.grade(3, 10).percentage)
    }

    @Test
    fun handlesZeroTotalSafely() {
        val grade = grader.grade(0, 0)
        assertEquals(0, grade.percentage)
        assertEquals("À approfondir", grade.labelFr)
    }
}
