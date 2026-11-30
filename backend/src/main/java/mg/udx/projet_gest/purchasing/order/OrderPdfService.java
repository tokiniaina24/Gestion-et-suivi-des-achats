package mg.udx.projet_gest.purchasing.order;

import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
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

/** Génération du bon de commande PDF (T5.4). */
@Service
public class OrderPdfService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DecimalFormat AMOUNT;

    static {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.FRANCE);
        symbols.setGroupingSeparator(' ');
        AMOUNT = new DecimalFormat("#,##0.00", symbols);
    }

    public byte[] render(PurchaseOrderEntity order) {
        Document document = new Document(PageSize.A4, 42, 42, 48, 42);
        ByteArrayOutputStream out = new ByteArrayOutputStream();

        try {
            PdfWriter.getInstance(document, out);
            document.open();

            Font title = new Font(Font.HELVETICA, 16, Font.BOLD);
            Font subtitle = new Font(Font.HELVETICA, 9, Font.NORMAL, new Color(90, 90, 90));
            Font section = new Font(Font.HELVETICA, 10, Font.BOLD);
            Font normal = new Font(Font.HELVETICA, 9, Font.NORMAL);
            Font small = new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(90, 90, 90));

            Paragraph heading = new Paragraph("BON DE COMMANDE", title);
            heading.setAlignment(Element.ALIGN_RIGHT);
            document.add(heading);

            Paragraph number = new Paragraph(order.getOrderNumber(), new Font(Font.HELVETICA, 12, Font.BOLD));
            number.setAlignment(Element.ALIGN_RIGHT);
            document.add(number);

            Paragraph app = new Paragraph("Gestion et suivi des achats — agence de "
                    + (order.getRequest().getAgency() == null ? "—" : order.getRequest().getAgency().getName()), subtitle);
            app.setSpacingAfter(14);
            document.add(app);

            PdfPTable parties = new PdfPTable(2);
            parties.setWidthPercentage(100);
            parties.setWidths(new float[]{1f, 1f});

            parties.addCell(block("FOURNISSEUR", new String[]{
                    order.getSupplier().getCompanyName(),
                    nullSafe(order.getSupplier().getContactName()),
                    nullSafe(order.getSupplier().getAddress()),
                    nullSafe(order.getSupplier().getPhone()),
                    nullSafe(order.getSupplier().getEmail()),
                    nullSafe(order.getSupplier().getIdentificationNo())
            }, section, normal));

            parties.addCell(block("RÉFÉRENCES", new String[]{
                    "Demande : " + order.getRequest().getRequestNumber(),
                    "Objet : " + order.getRequest().getSubject(),
                    "Date : " + order.getOrderDate().format(DATE),
                    "Livraison prévue : " + (order.getExpectedDelivery() == null
                            ? "—" : order.getExpectedDelivery().format(DATE)),
                    "Statut : " + order.getStatus().name()
            }, section, normal));
            document.add(parties);

            Paragraph spacer = new Paragraph(" ", small);
            spacer.setSpacingAfter(6);
            document.add(spacer);

            PdfPTable table = new PdfPTable(5);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{0.5f, 3f, 0.9f, 1.2f, 1.4f});
            headerCell(table, "#", section);
            headerCell(table, "Désignation", section);
            headerCell(table, "Qté", section);
            headerCell(table, "Prix unitaire", section);
            headerCell(table, "Montant", section);

            for (PurchaseOrderLineEntity line : order.getLines()) {
                bodyCell(table, String.valueOf(line.getLineNo()), normal, Element.ALIGN_LEFT);
                bodyCell(table, line.getDesignation(), normal, Element.ALIGN_LEFT);
                bodyCell(table, stripZeros(line.getQuantity()) + " " + unitLabel(line.getUnit()), normal,
                        Element.ALIGN_RIGHT);
                bodyCell(table, AMOUNT.format(line.getUnitPrice()) + " Ar", normal, Element.ALIGN_RIGHT);
                bodyCell(table, AMOUNT.format(line.getLineAmount()) + " Ar", normal, Element.ALIGN_RIGHT);
            }

            PdfPCell totalLabel = new PdfPCell(new Phrase("TOTAL", section));
            totalLabel.setColspan(4);
            totalLabel.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalLabel.setBorder(com.lowagie.text.Rectangle.TOP);
            totalLabel.setPadding(6);
            table.addCell(totalLabel);

            PdfPCell totalValue = new PdfPCell(new Phrase(AMOUNT.format(total(order)) + " Ar", section));
            totalValue.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totalValue.setBorder(com.lowagie.text.Rectangle.TOP);
            totalValue.setPadding(6);
            table.addCell(totalValue);

            document.add(table);

            Paragraph mention = new Paragraph(
                    "\nMontant total : " + AMOUNT.format(total(order))
                            + " Ariary. Le présent bon de commande engage le fournisseur sur les quantités, "
                            + "prix et délais indiqués ci-dessus.", small);
            document.add(mention);

            Paragraph signature = new Paragraph("\n\n\nPour l'acheteur                                      Pour le fournisseur", normal);
            signature.setSpacingBefore(24);
            document.add(signature);

            document.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("Génération du PDF impossible", e);
        }
    }

    private static PdfPCell block(String title, String[] rows, Font section, Font normal) {
        PdfPCell cell = new PdfPCell();
        cell.setBorder(com.lowagie.text.Rectangle.NO_BORDER);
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

    private static BigDecimal total(PurchaseOrderEntity order) {
        return order.getLines().stream()
                .map(PurchaseOrderLineEntity::getLineAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static String nullSafe(String value) {
        return value == null || value.isBlank() ? "—" : value;
    }

    private static String stripZeros(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString();
    }

    private static String unitLabel(String unit) {
        return switch (unit) {
            case "UNITE" -> "unité";
            case "LITRE" -> "litre";
            case "METRE" -> "mètre";
            case "KG" -> "kg";
            case "LOT" -> "lot";
            case "JOUR" -> "jour";
            case "MOIS" -> "mois";
            case "HEURE" -> "heure";
            default -> unit.toLowerCase(Locale.FRANCE);
        };
    }
}
