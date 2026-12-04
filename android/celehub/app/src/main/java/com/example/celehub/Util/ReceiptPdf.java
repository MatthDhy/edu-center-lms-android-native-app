package com.example.celehub.Util;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.pdf.PdfDocument;

import com.example.celehub.Model.ReceiptResponse;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

public final class ReceiptPdf {

    private ReceiptPdf() { }

    public static String methodLabel(String method) {
        return "CASH".equals(method) ? "Tiền mặt" : "Chuyển khoản VietQR";
    }

    /** Tạo file PDF A4 trong cache/receipts và trả về file đó. */
    public static File create(Context ctx, ReceiptResponse r) throws IOException {
        PdfDocument doc = new PdfDocument();
        try {
            PdfDocument.Page page = doc.startPage(new PdfDocument.PageInfo.Builder(595, 842, 1).create());
            Canvas c = page.getCanvas();
            Paint brand = paint(22, 0xFF3B2A78, true);
            Paint sub = paint(14, 0xFF4B5563, false);
            Paint amount = paint(34, 0xFF1F7A3E, true);
            Paint label = paint(11, 0xFF6B7280, false);
            Paint value = paint(14, 0xFF111827, false);

            float x = 48;
            float y = 80;
            c.drawText("CeLeHub", x, y, brand);
            y += 24;
            c.drawText("Biên lai học phí", x, y, sub);
            y += 54;
            c.drawText(HomeFormat.money(r.getAmount()), x, y, amount);
            y += 44;

            String[][] rows = {
                    {"Số biên lai", r.getReceiptNo()},
                    {"Học viên", r.getStudentName()},
                    {"Khóa học", r.getCourseName()},
                    {"Khoản phí", r.getTitle()},
                    {"Hình thức", methodLabel(r.getMethod())},
                    {"Thời gian", HomeFormat.dateTime(r.getPaidAt())},
                    {"Nội dung chuyển khoản", r.getTransferContent()}};
            for (String[] row : rows) {
                if (row[1] == null || row[1].isEmpty()) continue;
                c.drawText(row[0], x, y, label);
                y += 18;
                c.drawText(row[1], x, y, value);
                y += 30;
            }
            doc.finishPage(page);

            File dir = new File(ctx.getCacheDir(), "receipts");
            dir.mkdirs();
            String safeNo = (r.getReceiptNo() == null || r.getReceiptNo().isEmpty())
                    ? "receipt"
                    : r.getReceiptNo().replaceAll("[^a-zA-Z0-9._-]", "_");
            File out = new File(dir, "BienLai_" + safeNo + ".pdf");
            try (FileOutputStream os = new FileOutputStream(out)) {
                doc.writeTo(os);
            }
            return out;
        } finally {
            doc.close();
        }
    }

    private static Paint paint(float size, int color, boolean bold) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setTextSize(size);
        p.setColor(color);
        p.setFakeBoldText(bold);
        return p;
    }
}