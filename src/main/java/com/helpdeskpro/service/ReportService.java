package com.helpdeskpro.service;

import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.entity.TicketStatus;
import org.springframework.stereotype.Service;
import java.util.List;
import java.time.LocalDate;

@Service
public class ReportService {

    private final TicketService ticketService;

    public ReportService(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    public long countTickets() {
        return ticketService.findAll().size();
    }

    public long countOpenTickets() {
        return countByStatus(TicketStatus.OPEN);
    }

    public long countInProgressTickets() {
        return countByStatus(TicketStatus.IN_PROGRESS);
    }

    public long countResolvedTickets() {
        return countByStatus(TicketStatus.RESOLVED);
    }

    public long countClosedTickets() {
        return countByStatus(TicketStatus.CLOSED);
    }

    public long countOverdueTickets() {
        return ticketService.findAll()
                .stream()
                .filter(TicketResponse::overdue)
                .count();
    }

    private long countByStatus(TicketStatus status) {
        return ticketService.findAll()
                .stream()
                .filter(ticket -> ticket.status() == status)
                .count();
    }

    public long resolutionRate() {

        List<TicketResponse> tickets = ticketService.findAll();

        if (tickets.isEmpty()) {
            return 0;
        }

        long completed = tickets.stream()
                .filter(ticket ->
                        ticket.status() == TicketStatus.RESOLVED
                                || ticket.status() == TicketStatus.CLOSED)
                .count();

        return Math.round(completed * 100.0 / tickets.size());
    }
    public String exportCsv() {
        return exportCsv(ticketService.findAll());
    }

    public String exportCsv(List<TicketResponse> tickets) {

        StringBuilder csv = new StringBuilder("\uFEFF");

        csv.append("ID;Titre;Statut;Priorite;En retard\r\n");

        for (TicketResponse ticket : tickets) {
            csv.append(ticket.id()).append(";")
                    .append(escapeCsv(ticket.title())).append(";")
                    .append(ticket.status()).append(";")
                    .append(ticket.priority()).append(";")
                    .append(ticket.overdue() ? "Oui" : "Non")
                    .append("\r\n");
        }

        return csv.toString();
    }

    private String escapeCsv(String value) {

        if (value == null) {
            return "\"\"";
        }

        String text = value.stripLeading();

        if (text.startsWith("=") || text.startsWith("+")
                || text.startsWith("-") || text.startsWith("@")
                || value.startsWith("\t") || value.startsWith("\r")
                || value.startsWith("\n")) {
            value = "'" + value;
        }

        return "\"" + value.replace("\"", "\"\"") + "\"";
    }
    public List<TicketResponse> filterTickets(
            TicketStatus status,
            LocalDate startDate,
            LocalDate endDate) {

        return ticketService.findAll()
                .stream()

                .filter(ticket -> status == null
                        || ticket.status() == status)

                .filter(ticket -> startDate == null
                        || !LocalDate.from(ticket.createdAt())
                        .isBefore(startDate))

                .filter(ticket -> endDate == null
                        || !LocalDate.from(ticket.createdAt())
                        .isAfter(endDate))

                .toList();
    }
    public record ReportStatistics(
            long totalTickets,
            long openTickets,
            long inProgressTickets,
            long resolvedTickets,
            long closedTickets,
            long overdueTickets,
            long resolutionRate) {
    }

    public ReportStatistics computeStatistics(List<TicketResponse> tickets) {

        long total = tickets.size();

        long open = tickets.stream()
                .filter(t -> t.status() == TicketStatus.OPEN)
                .count();

        long inProgress = tickets.stream()
                .filter(t -> t.status() == TicketStatus.IN_PROGRESS)
                .count();

        long resolved = tickets.stream()
                .filter(t -> t.status() == TicketStatus.RESOLVED)
                .count();

        long closed = tickets.stream()
                .filter(t -> t.status() == TicketStatus.CLOSED)
                .count();

        long overdue = tickets.stream()
                .filter(TicketResponse::overdue)
                .count();

        long rate = total == 0 ? 0 :
                Math.round((resolved + closed) * 100.0 / total);

        return new ReportStatistics(
                total, open, inProgress,
                resolved, closed, overdue, rate);
    }
}