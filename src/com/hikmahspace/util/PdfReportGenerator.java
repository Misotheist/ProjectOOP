package com.hikmahspace.util;

import com.hikmahspace.model.Booking;
import com.hikmahspace.model.Equipment;
import com.hikmahspace.model.Room;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Font;
import com.lowagie.text.Paragraph;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/** Creates the booking slip and the monthly facility report with OpenPDF. */
public final class PdfReportGenerator {

    private static final Font TITLE = new Font(Font.HELVETICA, 16, Font.BOLD);
    private static final Font BOLD = new Font(Font.HELVETICA, 11, Font.BOLD);
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private PdfReportGenerator() {
    }

    public static void bookingSlip(Booking b, List<Equipment> equipment, File file)
            throws IOException, DocumentException {
        Document doc = new Document();
        try (FileOutputStream out = new FileOutputStream(file)) {
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph("UTeM HikmahSpace - Room Booking Slip", TITLE));
            doc.add(new Paragraph("Generated " + LocalDateTime.now().format(STAMP)));
            doc.add(new Paragraph(" "));
            PdfPTable t = new PdfPTable(2);
            row(t, "Booking ID", String.valueOf(b.getBookingId()));
            row(t, "Booked by", b.getUserName());
            row(t, "Room", b.getRoomCode() + " - " + b.getRoomName());
            row(t, "Zone / Level", "Zone " + b.getZone() + " / Level " + b.getLevel());
            row(t, "Date", b.getDate().toString());
            row(t, "Time", b.getStartTime() + " - " + b.getEndTime());
            row(t, "Group size", String.valueOf(b.getGroupSize()));
            row(t, "Purpose", b.getPurpose() == null ? "" : b.getPurpose());
            row(t, "Status", b.getStatus());
            doc.add(t);
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Assigned equipment", BOLD));
            if (equipment.isEmpty()) {
                doc.add(new Paragraph("None listed."));
            }
            for (Equipment e : equipment) {
                doc.add(new Paragraph("- " + e.getAssetTag() + "  " + e.getName() + "  (" + e.getStatus() + ")"));
            }
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Please bring your student or staff card. Laman Hikmah Library, Universiti Teknikal Malaysia Melaka."));
            doc.close();
        }
    }

    /** rooms must carry booked hours for the month; utilization is computed by the caller. */
    public static void monthlyReport(YearMonth month, List<Room> roomsByUsage, Map<Integer, Double> utilization,
                                     Map<String, Double> hoursByBlock, List<Equipment> needingAttention, File file)
            throws IOException, DocumentException {
        Document doc = new Document();
        try (FileOutputStream out = new FileOutputStream(file)) {
            PdfWriter.getInstance(doc, out);
            doc.open();
            doc.add(new Paragraph("UTeM HikmahSpace - Monthly Room Utilization Report - " + month, TITLE));
            doc.add(new Paragraph("Generated " + LocalDateTime.now().format(STAMP)));
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("Room utilization (most used first)", BOLD));
            PdfPTable rooms = new PdfPTable(new float[] {2, 5, 1.5f, 2, 2});
            for (String h : new String[] {"Code", "Name", "Zone", "Booked h", "Util. %"}) {
                rooms.addCell(new Paragraph(h, BOLD));
            }
            for (Room r : roomsByUsage) {
                rooms.addCell(r.getRoomCode());
                rooms.addCell(r.getRoomName());
                rooms.addCell(r.getZone());
                rooms.addCell(String.format("%.1f", r.getBookedHours()));
                rooms.addCell(String.format("%.1f", utilization.get(r.getRoomId())));
            }
            doc.add(rooms);
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("Booked hours by zone", BOLD));
            if (hoursByBlock.isEmpty()) {
                doc.add(new Paragraph("No bookings this month."));
            }
            hoursByBlock.forEach((block, h) -> doc.add(new Paragraph("Zone " + block + ": " + String.format("%.1f", h) + " h")));
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("Equipment requiring maintenance", BOLD));
            if (needingAttention.isEmpty()) {
                doc.add(new Paragraph("All equipment available."));
            }
            for (Equipment e : needingAttention) {
                doc.add(new Paragraph("- " + e.getRoomCode() + ": " + e.getAssetTag() + " " + e.getName()
                        + " (" + e.getStatus() + (e.isCore() ? ", core" : "") + ")"));
            }
            doc.close();
        }
    }

    private static void row(PdfPTable t, String label, String value) {
        t.addCell(new Paragraph(label, BOLD));
        t.addCell(value);
    }
}
