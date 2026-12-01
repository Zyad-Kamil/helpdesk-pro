package com.helpdeskpro.service;

import com.helpdeskpro.dto.TicketResponse;
import com.helpdeskpro.entity.TicketStatus;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDFont;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;

import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
public class ReportPdfService {

    private final ReportService reportService;

    public ReportPdfService(ReportService reportService) {
        this.reportService = reportService;
    }

    public byte[] exportPdf(
            List<TicketResponse> tickets,
            TicketStatus status,
            LocalDate startDate,
            LocalDate endDate) throws IOException {

        ReportService.ReportStatistics stats =
                reportService.computeStatistics(tickets);

        List<String> lines = new ArrayList<>();

        lines.add("Date de début : " +
                (startDate == null ? "Toutes" : startDate));

        lines.add("Date de fin : " +
                (endDate == null ? "Toutes" : endDate));

        lines.add("Statut : " +
                (status == null ? "Tous" : status));

        lines.add("");
        lines.add("STATISTIQUES DU RAPPORT");
        lines.add("");

        lines.add("Total des tickets : " + stats.totalTickets());
        lines.add("Tickets ouverts : " + stats.openTickets());
        lines.add("En cours : " + stats.inProgressTickets());
        lines.add("Résolus : " + stats.resolvedTickets());
        lines.add("Clôturés : " + stats.closedTickets());
        lines.add("En retard : " + stats.overdueTickets());
        lines.add("Taux de résolution : " +
                stats.resolutionRate() + " %");

        lines.add("");
        lines.add("LISTE DES INCIDENTS");
        lines.add("");

        if (tickets.isEmpty()) {
            lines.add("Aucun ticket trouvé.");
        }

        for (TicketResponse ticket : tickets) {

            lines.add("Ticket n° " + ticket.id());

            lines.add("Titre : " + ticket.title());

            lines.add("Statut : " + ticket.status()
                    + " | Priorité : " + ticket.priority()
                    + " | Retard : "
                    + (ticket.overdue() ? "Oui" : "Non"));

            lines.add("");
        }

        try (PDDocument document = new PDDocument();
             ByteArrayOutputStream output =
                     new ByteArrayOutputStream()) {

            PDFont font = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA);

            PDFont bold = new PDType1Font(
                    Standard14Fonts.FontName.HELVETICA_BOLD);

            List<String> wrappedLines = new ArrayList<>();

            for (String line : lines) {
                wrappedLines.addAll(wrapLine(font, line));
            }

            int linesPerPage = 35;

            for (int i = 0; i < wrappedLines.size();
                 i += linesPerPage) {

                PDPage page = new PDPage(PDRectangle.A4);
                document.addPage(page);

                try (PDPageContentStream content =
                             new PDPageContentStream(
                                     document, page)) {

                    content.beginText();
                    content.setFont(bold, 20);
                    content.newLineAtOffset(50, 790);
                    content.showText("HelpDesk Pro");

                    content.setFont(font, 14);
                    content.newLineAtOffset(0, -25);
                    content.showText("Smart Reporting");

                    content.setFont(font, 11);
                    content.newLineAtOffset(0, -30);

                    int end = Math.min(
                            i + linesPerPage,
                            wrappedLines.size());

                    for (int j = i; j < end; j++) {
                        content.showText(wrappedLines.get(j));
                        content.newLineAtOffset(0, -18);
                    }

                    content.endText();

                    content.beginText();
                    content.setFont(font, 10);
                    content.newLineAtOffset(50, 35);
                    content.showText(
                            "Smart Reporting | Page "
                                    + document.getNumberOfPages());
                    content.endText();
                }
            }

            document.save(output);

            return output.toByteArray();
        }
    }

    private List<String> wrapLine(PDFont font, String text)
            throws IOException {

        List<String> result = new ArrayList<>();
        StringBuilder line = new StringBuilder();

        float width = 0;

        for (int codePoint : text.codePoints().toArray()) {

            String character =
                    new String(Character.toChars(codePoint));

            if (Character.isISOControl(codePoint)) {
                character = " ";
            }

            float characterWidth;

            try {
                characterWidth =
                        font.getStringWidth(character) * 11 / 1000;
            } catch (IllegalArgumentException exception) {
                character = "?";
                characterWidth =
                        font.getStringWidth(character) * 11 / 1000;
            }

            if (width + characterWidth > 490) {
                result.add(line.toString());
                line.setLength(0);
                width = 0;
            }

            line.append(character);
            width += characterWidth;
        }

        result.add(line.toString());

        return result;
    }
}