package com.margdarshak.mockinterview.web;

import com.margdarshak.mockinterview.dto.ReportResponse;
import com.margdarshak.mockinterview.service.EvaluationService;
import com.margdarshak.mockinterview.service.ReportService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/sessions/{id}")
public class ReportController {

    private final EvaluationService evaluationService;
    private final ReportService reportService;

    public ReportController(EvaluationService evaluationService, ReportService reportService) {
        this.evaluationService = evaluationService;
        this.reportService = reportService;
    }

    @PostMapping("/evaluate")
    public ReportResponse evaluate(@PathVariable UUID id) {
        return evaluationService.evaluate(id);
    }

    @GetMapping("/report")
    public ReportResponse report(@PathVariable UUID id) {
        return reportService.buildReport(id);
    }
}
