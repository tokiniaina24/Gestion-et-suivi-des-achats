package mg.udx.projet_gest.purchasing.reception;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Procès-verbal de réception PDF (FR-P6). */
@Service
public class ReceptionPdfService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DecimalFormat QTY;

    static {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        QTY = new DecimalFormat("#,##0.###", symbols);
    }

    public byte[] render(ReceptionEntity reception) {
        Document document = new Document(PageSize.A4, 42, 42, 48, 42);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter.getInstance(document, out);
            document.open();

            Font title = new Font(Font.HELVETICA, 15, Font.BOLD);
            Font subtitle = new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(90, 90, 90));
            Font section = new Font(Font.HELVETICA, 10, Font.BOLD);
            Font normal = new Font(Font.HELVETICA, 9, Font.NORMAL);
            Font small = new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(90, 90, 90));

            Paragraph heading = new Paragraph("PROCÈS-VERBAL DE RÉCEPTION", title);
            heading.setAlignment(Element.ALIGN_RIGHT);
            document.add(heading);

            Paragraph number = new Paragraph(reception.getReceptionNumber(), new Font(Font.HELVETICA, 12, Font.BOLD));
            number.setAlignment(Element.ALIGN_RIGHT);
            document.add(number);

            Paragraph app = new Paragraph("Gestion et suivi des achats — agence de "
                    + (reception.getOrder().getRequest().getAgency() == null
                    ? "—" : reception.getOrder().getRequest().getAgency().getName()), subtitle);
            app.setSpacingAfter(14);
            document.add(app);

            PdfPTable parties = new PdfPTable(2);
            parties.setWidthPercentage(100);
            parties.setWidths(new float[]{1f, 1f});

            parties.addCell(block("FOURNISSEUR", new String[]{
                    reception.getOrder().getSupplier().getCompanyName(),
                    nullSafe(reception.getOrder().getSupplier().getPhone()),
                    nullSafe(reception.getOrder().getSupplier().getEmail())
            }, section, normal));

            parties.addCell(block("RÉFÉRENCES", new String[]{
                    "Commande : " + reception.getOrder().getOrderNumber(),
                    "Réception : " + reception.getReceptionDate().format(DATE),
                    "Bon de livraison : " + nullSafe(reception.getDeliveryNoteNo()),
                    "Reçu par : " + reception.getReceivedBy().getFirstName() + " "
                            + reception.getReceivedBy().getLastName(),
                    "Statut : " + reception.getStatus().name()
            }, section, normal));
            document.add(parties);

            Paragraph spacer = new Paragraph(" ", small);
            spacer.setSpacingAfter(8);
            document.add(spacer);

            PdfPTable table = new PdfPTable(4);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{2.6f, 1.1f, 1.1f, 2.2f});
            headerCell(table, "Désignation", section);
            headerCell(table, "Quantité reçue", section);
            headerCell(table, "État", section);
            headerCell(table, "Observations", section);

            int damaged = 0;
            for (ReceptionLineEntity line : reception.getLines()) {
                bodyCell(table, line.getOrderLine().getDesignation(), normal, Element.ALIGN_LEFT);
                bodyCell(table, QTY.format(line.getQuantityReceived()) + " " + unitLabel(line.getOrderLine().getUnit()),
                        normal, Element.ALIGN_RIGHT);
                bodyCell(table, line.getCondition(), normal, Element.ALIGN_LEFT);
                bodyCell(table, nullSafe(line.getObservations()), normal, Element.ALIGN_LEFT);
                if (line.getCondition().equals("ENDOMMAGE") || line.getCondition().equals("DEFECTUEUX")) {
                    damaged++;
                }
            }
            document.add(table);

            Paragraph summary = new Paragraph("\n" + reception.getLines().size()
                    + " ligne(s) réceptionnée(s) — " + damaged + " signalée(s) endommagée(s) ou défectueuse(s).",
                    small);
            document.add(summary);

            if (reception.getObservations() != null && !reception.getObservations().isBlank()) {
                Paragraph observations = new Paragraph("\nObservations\n" + reception.getObservations(), normal);
                observations.setSpacingBefore(10);
                document.add(observations);
            }

            Paragraph mention = new Paragraph(
                    "\nLe présent procès-verbal atteste la réception des quantités indiquées ci-dessus. "
                            + "Toute réserve doit être formulée par écrit dans les 48 heures.", small);
            document.add(mention);

            Paragraph signature = new Paragraph(
                    "\n\n\nLe réceptionnaire                                    Le fournisseur", normal);
            signature.setSpacingBefore(24);
            document.add(signature);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Génération du procès-verbal impossible", e);
        }
    }

    private static PdfPCell block(String title, String[] rows, Font section, Font normal) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(Rectangle.NO_BORDER);
        cell.addElement(new Paragraph(title, section));
        for (String row : rows) {
            if (row != null && !row.isBlank() && !row.equals("—")) {
                cell.addElement(new Paragraph(row, normal));
            }
        }
        return cell;
    }

    private static void headerCell(PdfPTable table, String text, Font font) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setBackgroundColor(new Color(238, 238, 238));
        cell.setPadding(5);
        table.addCell(cell);
    }

    private static void bodyCell(PdfPTable table, String text, Font font, int alignment) {
        PdfPCell cell = new PdfPCell(new Phrase(text, font));
        cell.setHorizontalAlignment(alignment);
        cell.setPadding(5);
        table.addCell(cell);
    }

    private static String nullSafe(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private static String unitLabel(String unit) {
        return switch (unit) {
            case "UNITE" -> "unité";
            case "LITRE" -> "litre";
            case "METRE" -> "mètre";
            case "KG" -> "kg";
            case "LOT" -> "lot";
            default -> unit.toLowerCase(Locale.FRANCE);
        };
    }

    static BigDecimal sum(ReceptionEntity reception) {
        return reception.getLines().stream()
                .map(ReceptionLineEntity::getQuantityReceived)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
