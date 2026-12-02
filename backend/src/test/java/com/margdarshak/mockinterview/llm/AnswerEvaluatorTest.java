package com.margdarshak.mockinterview.llm;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.margdarshak.mockinterview.domain.Difficulty;
import com.margdarshak.mockinterview.domain.EvaluationStatus;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnswerEvaluatorTest {

    private static final String LONG_ANSWER =
            "Props are read only inputs passed down from a parent component while state is data that a component owns and can change over time";

    private static final String VALID_JSON = """
            {"reliable": true, "accuracy": 8, "depth": 6, "clarity": 7, "relevance": 9, "communication": 7,
             "feedback": "Good explanation.", "improvementTip": "Add an example.", "note": ""}""";

    private AnswerEvaluator.Input input(String transcript) {
        return new AnswerEvaluator.Input("What is the difference between props and state?", "Technical", "React",
                Difficulty.EASY, "props vs state", transcript);
    }

    private AnswerEvaluator evaluator(LlmClient llm) {
        return new AnswerEvaluator(llm, new ObjectMapper(), 10);
    }

    @Test
    void scoresAValidAnswer() {
        AnswerEvaluator.Outcome outcome = evaluator(prompt -> VALID_JSON).evaluate(input(LONG_ANSWER));

        assertEquals(EvaluationStatus.EVALUATED, outcome.status());
        assertEquals(8, outcome.accuracy());
        assertEquals("Good explanation.", outcome.feedback());
    }

    @Test
    void acceptsJsonWrappedInMarkdownFences() {
        AnswerEvaluator.Outcome outcome = evaluator(prompt -> "```json\n" + VALID_JSON + "\n```").evaluate(input(LONG_ANSWER));

        assertEquals(EvaluationStatus.EVALUATED, outcome.status());
    }

    @Test
    void tooShortAnswerIsNotSentToTheModelAndIsNotScored() {
        AtomicInteger calls = new AtomicInteger();
        AnswerEvaluator.Outcome outcome = evaluator(prompt -> {
            calls.incrementAndGet();
            return VALID_JSON;
        }).evaluate(input("I do not know"));

        assertEquals(EvaluationStatus.UNRELIABLE, outcome.status());
        assertNull(outcome.accuracy());
        assertEquals(0, calls.get());
    }

    @Test
    void modelCanDeclareAnAnswerUnreliable() {
        AnswerEvaluator.Outcome outcome = evaluator(prompt ->
                "{\"reliable\": false, \"note\": \"Answer is about a different topic.\"}").evaluate(input(LONG_ANSWER));

        assertEquals(EvaluationStatus.UNRELIABLE, outcome.status());
        assertEquals("Answer is about a different topic.", outcome.note());
    }

    @Test
    void outOfRangeScoresAreRejectedAskedAgainThenFailed() {
        AtomicInteger calls = new AtomicInteger();
        AnswerEvaluator.Outcome outcome = evaluator(prompt -> {
            calls.incrementAndGet();
            return VALID_JSON.replace("\"accuracy\": 8", "\"accuracy\": 42");
        }).evaluate(input(LONG_ANSWER));

        assertEquals(EvaluationStatus.FAILED, outcome.status());
        assertEquals(2, calls.get());
    }

    @Test
    void serviceErrorBecomesRetryableFailureNotAFakeScore() {
        AnswerEvaluator.Outcome outcome = evaluator(prompt -> {
            throw new LlmException("The AI service could not be reached or timed out.", true);
        }).evaluate(input(LONG_ANSWER));

        assertEquals(EvaluationStatus.FAILED, outcome.status());
        assertNull(outcome.accuracy());
        assertTrue(outcome.note().contains("Retry evaluation"));
    }
}
