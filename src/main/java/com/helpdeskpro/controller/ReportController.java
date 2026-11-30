package com.helpdeskpro.controller;

import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.entity.TicketStatus;
import com.helpdeskpro.service.ReportService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.server.ResponseStatusException;
import com.helpdeskpro.service.ReportPdfService;
import java.io.IOException;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@Controller
public class ReportController {

    private final ReportService reportService;
    private final ReportPdfService reportPdfService;

    public ReportController(
            ReportService reportService,
            ReportPdfService reportPdfService) {

        this.reportService = reportService;
        this.reportPdfService = reportPdfService;
    }
    @GetMapping("/reports")
    public String index(
            @RequestParam(name = "status", required = false)
            TicketStatus status,

            @RequestParam(name = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(name = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate,

            Model model) {

        validateDates(startDate, endDate);

        List<TicketResponse> tickets =
                reportService.filterTickets(
                        status, startDate, endDate);

        ReportService.ReportStatistics stats =
                reportService.computeStatistics(tickets);

        model.addAttribute("totalTickets", stats.totalTickets());
        model.addAttribute("openTickets", stats.openTickets());
        model.addAttribute("inProgressTickets", stats.inProgressTickets());
        model.addAttribute("resolvedTickets", stats.resolvedTickets());
        model.addAttribute("closedTickets", stats.closedTickets());
        model.addAttribute("overdueTickets", stats.overdueTickets());
        model.addAttribute("resolutionRate", stats.resolutionRate());

        model.addAttribute("selectedStatus", status);
        model.addAttribute("startDate", startDate);
        model.addAttribute("endDate", endDate);

        return "reports/index";
    }

    @GetMapping("/reports/export/csv")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(name = "status", required = false)
            TicketStatus status,

            @RequestParam(name = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(name = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate) {

        validateDates(startDate, endDate);

        List<TicketResponse> tickets =
                reportService.filterTickets(
                        status, startDate, endDate);

        byte[] csv = reportService.exportCsv(tickets)
                .getBytes(StandardCharsets.UTF_8);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=rapport-tickets.csv")
                .contentType(MediaType.parseMediaType(
                        "text/csv;charset=UTF-8"))
                .body(csv);
    }

    private void validateDates(
            LocalDate startDate, LocalDate endDate) {

        if (startDate != null && endDate != null
                && startDate.isAfter(endDate)) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "La date de début doit précéder ou être égale à la date de fin.");
        }
    }
    @GetMapping("/reports/export/pdf")
    public ResponseEntity<byte[]> exportPdf(

            @RequestParam(name = "status", required = false)
            TicketStatus status,

            @RequestParam(name = "startDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate startDate,

            @RequestParam(name = "endDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate endDate) throws IOException {

        validateDates(startDate, endDate);

        List<TicketResponse> tickets =
                reportService.filterTickets(
                        status, startDate, endDate);

        byte[] pdf = reportPdfService.exportPdf(
                tickets, status, startDate, endDate);

        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=rapport-tickets.pdf")
                .contentType(MediaType.APPLICATION_PDF)
                .body(pdf);
    }
}