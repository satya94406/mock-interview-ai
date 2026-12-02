package com.margdarshak.mockinterview.web;

import com.margdarshak.mockinterview.dto.AnswerRequest;
import com.margdarshak.mockinterview.dto.CreateSessionRequest;
import com.margdarshak.mockinterview.dto.SessionResponse;
import com.margdarshak.mockinterview.dto.SessionSummary;
import com.margdarshak.mockinterview.dto.TopicInfo;
import com.margdarshak.mockinterview.service.SessionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api")
public class InterviewController {

    private static final Pattern ANON_ID = Pattern.compile("^[A-Za-z0-9-]{1,64}$");

    private final SessionService sessionService;

    public InterviewController(SessionService sessionService) {
        this.sessionService = sessionService;
    }

    @GetMapping("/topics")
    public List<TopicInfo> topics() {
        return sessionService.listTopics();
    }

    @PostMapping("/sessions")
    @ResponseStatus(HttpStatus.CREATED)
    public SessionResponse create(@Valid @RequestBody CreateSessionRequest request,
            @RequestHeader(value = "X-Anon-User-Id", required = false) String anonId) {
        return sessionService.create(request, normalizeAnonId(anonId));
    }

    @GetMapping("/sessions")
    public List<SessionSummary> recent(@RequestHeader(value = "X-Anon-User-Id", required = false) String anonId) {
        return sessionService.listRecent(normalizeAnonId(anonId));
    }

    @GetMapping("/sessions/{id}")
    public SessionResponse get(@PathVariable UUID id) {
        return sessionService.get(id);
    }

    @PostMapping("/sessions/{id}/answers")
    public SessionResponse submitAnswer(@PathVariable UUID id, @Valid @RequestBody AnswerRequest request) {
        return sessionService.submitAnswer(id, request);
    }

    @PostMapping("/sessions/{id}/end")
    public SessionResponse end(@PathVariable UUID id) {
        return sessionService.end(id);
    }

    private String normalizeAnonId(String anonId) {
        if (anonId == null || anonId.isBlank()) {
            return "anonymous";
        }
        if (!ANON_ID.matcher(anonId).matches()) {
            throw ApiException.badRequest("Invalid X-Anon-User-Id header.");
        }
        return anonId;
    }
}
