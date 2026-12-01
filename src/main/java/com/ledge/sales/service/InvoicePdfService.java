package com.ledge.sales.service;

import com.ledge.company.domain.Company;
import com.ledge.party.domain.Customer;
import com.ledge.sales.domain.SalesInvoice;
import com.ledge.sales.domain.SalesInvoiceItem;
import com.lowagie.text.Document;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Service;

import java.awt.Color;
import java.io.ByteArrayOutputStream;

@Service
public class InvoicePdfService {
    public byte[] renderTaxInvoicePdf(Company company, Customer customer, SalesInvoice invoice) {
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, baos);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, new Color(15, 23, 42));
            Font subFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, new Color(51, 65, 85));
            Font bodyFont = FontFactory.getFont(FontFactory.HELVETICA, 9, new Color(30, 41, 59));

            doc.add(new Paragraph(company.getName(), titleFont));
            doc.add(new Paragraph(
                    "GSTIN: " + safe(company.getGstin()) + " | State: " + company.getStateName()
                            + " (" + company.getStateCode() + ")", bodyFont));
            if (company.getBusinessAddress() != null) {
                doc.add(new Paragraph(company.getBusinessAddress(), bodyFont));
            }
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph(
                    invoice.getDocumentType().name().replace('_', ' ') + " : " + invoice.getInvoiceNumber(),
                    subFont
            ));
            doc.add(new Paragraph(
                    "Date: " + invoice.getInvoiceDate()
                            + " | Place of Supply: " + invoice.getPlaceOfSupplyStateCode()
                            + " (" + invoice.getSupplyType() + ")",
                    bodyFont
            ));
            doc.add(new Paragraph(
                    "Bill To: " + customer.getName()
                            + (customer.getGstin() != null ? " | GSTIN: " + customer.getGstin() : ""),
                    bodyFont
            ));
            doc.add(new Paragraph(" "));

            PdfPTable table = new PdfPTable(7);
            table.setWidthPercentage(100);
            table.setWidths(new float[]{3.2f, 1.2f, 1.0f, 1.3f, 1.3f, 1.3f, 1.5f});

            for (String col : new String[]{"Item", "HSN/SAC", "Qty", "Rate", "Taxable", "GST", "Total"}) {
                PdfPCell cell = new PdfPCell(new Phrase(col, subFont));
                cell.setBackgroundColor(new Color(241, 245, 249));
                cell.setPadding(6);
                table.addCell(cell);
            }

            for (SalesInvoiceItem item : invoice.getItems()) {
                table.addCell(new Phrase(safe(item.getDescription()), bodyFont));
                table.addCell(new Phrase(safe(item.getHsnSac()), bodyFont));
                table.addCell(new Phrase(item.getQuantity().stripTrailingZeros().toPlainString(), bodyFont));
                table.addCell(new Phrase(item.getUnitPrice().toPlainString(), bodyFont));
                table.addCell(new Phrase(item.getTaxableAmount().toPlainString(), bodyFont));
                var gstSum = item.getCgstAmount().add(item.getSgstAmount()).add(item.getIgstAmount());
                table.addCell(new Phrase(gstSum.toPlainString(), bodyFont));
                table.addCell(new Phrase(item.getLineTotal().toPlainString(), bodyFont));
            }
            doc.add(table);
            doc.add(new Paragraph(" "));

            doc.add(new Paragraph("Taxable Value: INR " + invoice.getTaxableAmount(), bodyFont));
            doc.add(new Paragraph("CGST: INR " + invoice.getCgstAmount()
                    + " | SGST: INR " + invoice.getSgstAmount()
                    + " | IGST: INR " + invoice.getIgstAmount(), bodyFont));
            doc.add(new Paragraph("Freight & Packing: INR " + invoice.getFreightCharge().add(invoice.getPackingCharge())
                    + " | Round Off: INR " + invoice.getRoundOff(), bodyFont));
            doc.add(new Paragraph("Grand Total: INR " + invoice.getGrandTotal(), titleFont));

            doc.close();
            return baos.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to generate invoice PDF", ex);
        }
    }

    private String safe(String s) {
        return s == null ? "-" : s;
    }
}
