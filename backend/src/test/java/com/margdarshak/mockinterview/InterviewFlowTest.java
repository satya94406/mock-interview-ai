package com.margdarshak.mockinterview;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.margdarshak.mockinterview.llm.LlmClient;
import com.margdarshak.mockinterview.llm.LlmException;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
                "spring.datasource.url=jdbc:h2:mem:flowtest;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
                "spring.datasource.username=sa",
                "spring.datasource.password="
})
@AutoConfigureMockMvc
class InterviewFlowTest {

        private static final String LONG_ANSWER = "An inner join only returns rows that have a match in both tables whereas a left join keeps every row from the left table and fills missing matches with nulls";

        private static final String VALID_EVALUATION = """
                        {"reliable": true, "accuracy": 9, "depth": 7, "clarity": 8, "relevance": 9, "communication": 8,
                         "feedback": "Accurate and clear.", "improvementTip": "Add an example query.", "note": ""}""";

        @Autowired
        MockMvc mvc;
        @Autowired
        ObjectMapper mapper;
        @MockBean
        LlmClient llm;

        private JsonNode createSession(int count) throws Exception {
                String body = mvc.perform(post("/api/sessions")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"role\":\"Backend Developer\",\"topics\":[\"SQL\"],\"questionCount\":"
                                                + count + "}"))
                                .andExpect(status().isCreated())
                                .andReturn().getResponse().getContentAsString();
                return mapper.readTree(body);
        }

        private String answerJson(String questionId, String transcript, boolean skipped, String key) throws Exception {
                return mapper.writeValueAsString(java.util.Map.of(
                                "questionId", questionId, "transcript", transcript == null ? "" : transcript,
                                "skipped", skipped, "durationSec", 20, "idempotencyKey", key));
        }

        @Test
        void createsASessionWithOrderedQuestions() throws Exception {
                JsonNode session = createSession(3);

                assertEquals("CREATED", session.get("status").asText());
                assertEquals(3, session.get("questions").size());
                assertEquals(0, session.get("questions").get(0).get("orderIndex").asInt());
                assertEquals(0, session.get("currentIndex").asInt());
        }

        @Test
        void rejectsInvalidInput() throws Exception {
                mvc.perform(post("/api/sessions").contentType(MediaType.APPLICATION_JSON).content("{\"topics\":[]}"))
                                .andExpect(status().isBadRequest());
                mvc.perform(post("/api/sessions").contentType(MediaType.APPLICATION_JSON)
                                .content("{\"topics\":[\"SQL\"],\"questionCount\":99}"))
                                .andExpect(status().isBadRequest());
                mvc.perform(get("/api/sessions/" + UUID.randomUUID())).andExpect(status().isNotFound());
        }

    @Test
    void submittingTheSameAnswerTwiceDoesNotCreateADuplicate() throws Exception {
        JsonNode session = createSession(3);
        String sessionId = session.get("id").asText();
        String q0 = session.get("questions").get(0).get("id").asText();
        String key = UUID.randomUUID().toString();

        for (int i = 0; i < 2; i++) {
            mvc.perform(post("/api/sessions/" + sessionId + "/answers")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(answerJson(q0, LONG_ANSWER, false, key)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.currentIndex").value(1))
                    .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
        }
    }

        @Test
        void evaluationFailureThenRecovery() throws Exception {
                JsonNode session = createSession(3);
                String sessionId = session.get("id").asText();
                String q0 = session.get("questions").get(0).get("id").asText();
                String q1 = session.get("questions").get(1).get("id").asText();
                String q2 = session.get("questions").get(2).get("id").asText();

                submit(sessionId, q0, LONG_ANSWER, false);
                submit(sessionId, q1, "not sure", false);
                submit(sessionId, q2, null, true);

                when(llm.generateJson(anyString()))
                                .thenThrow(new LlmException("The AI service could not be reached or timed out.", true));
                mvc.perform(post("/api/sessions/" + sessionId + "/evaluate"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.evaluationComplete").value(false))
                                .andExpect(jsonPath("$.failedCount").value(1))
                                .andExpect(jsonPath("$.overallScore").doesNotExist())
                                .andExpect(jsonPath("$.items[0].transcript").value(LONG_ANSWER));

                Mockito.reset(llm);
                when(llm.generateJson(anyString())).thenReturn(VALID_EVALUATION);
                mvc.perform(post("/api/sessions/" + sessionId + "/evaluate"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.evaluationComplete").value(true))
                                .andExpect(jsonPath("$.scoredCount").value(1))
                                .andExpect(jsonPath("$.unreliableCount").value(1))
                                .andExpect(jsonPath("$.skippedCount").value(1))
                                .andExpect(jsonPath("$.overallScore").value(82))
                                .andExpect(jsonPath("$.items[1].evaluationStatus").value("UNRELIABLE"));

                mvc.perform(get("/api/sessions/" + sessionId + "/report"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.overallScore").value(82));
        }

        @Test
        void endingEarlyMarksUnreachedQuestionsAsNotAttempted() throws Exception {
                JsonNode session = createSession(3);
                String sessionId = session.get("id").asText();
                submit(sessionId, session.get("questions").get(0).get("id").asText(), null, true);

                mvc.perform(post("/api/sessions/" + sessionId + "/end"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("ENDED_EARLY"));
                mvc.perform(get("/api/sessions/" + sessionId + "/report"))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.notAttemptedCount").value(2))
                                .andExpect(jsonPath("$.overallScore").doesNotExist());
        }

        @Test
        void reportIsNotAvailableWhileInterviewIsInProgress() throws Exception {
                JsonNode session = createSession(3);
                mvc.perform(get("/api/sessions/" + session.get("id").asText() + "/report"))
                                .andExpect(status().isConflict());
        }

        private void submit(String sessionId, String questionId, String transcript, boolean skipped) throws Exception {
                mvc.perform(post("/api/sessions/" + sessionId + "/answers")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(answerJson(questionId, transcript, skipped, UUID.randomUUID().toString())))
                                .andExpect(status().isOk());
        }
}
