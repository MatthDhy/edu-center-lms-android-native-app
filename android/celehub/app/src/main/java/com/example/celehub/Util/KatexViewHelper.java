package com.example.celehub.Util;

import android.annotation.SuppressLint;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Helper hiển thị nội dung câu hỏi / đáp án / lời giải bằng KaTeX offline trong WebView,
 * hỗ trợ bảng Markdown table kèm công thức KaTeX bên trong từng ô,
 * dùng assets/katex/ và ImageDisplay.KATEX_WEBVIEW_CSS + ImageDisplay.katexImgTag.
 */
public final class KatexViewHelper {

    public interface OnImageClickListener {
        void onImageClick(String imageUrl);
    }

    private static final Pattern MD_SEPARATOR = Pattern.compile(
            "^\\|?(?:\\s*:?-{3,}:?\\s*\\|)+\\s*:?-{3,}:?\\s*\\|?$");

    private static final String TABLE_CSS =
            ".table-wrap { width: 100%; overflow-x: auto; margin: 8px 0; border-radius: 8px; border: 1px solid #D1D5DB; }\n"
            + ".quiz-table { width: 100%; border-collapse: collapse; font-size: 0.9em; background: #FFFFFF; }\n"
            + ".quiz-table th, .quiz-table td { border: 1px solid #E5E7EB; padding: 6px 8px; text-align: center; white-space: nowrap; }\n"
            + ".quiz-table th { background: #F3F4F6; font-weight: 700; color: #1F2A5C; }\n";

    private KatexViewHelper() { }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    public static void bind(@NonNull WebView webView,
                            @Nullable String rawText,
                            @Nullable String imageUrl,
                            @Nullable Integer imageWidth,
                            @Nullable OnImageClickListener imageClickListener) {
        bindStyled(webView, rawText, imageUrl, imageWidth, "#1F2A5C", 18, imageClickListener);
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    public static void bindCompact(@NonNull WebView webView,
                                   @Nullable String rawText,
                                   @Nullable String imageUrl,
                                   @Nullable Integer imageWidth,
                                   @Nullable OnImageClickListener imageClickListener) {
        bindStyled(webView, rawText, imageUrl, imageWidth, "#1F2A5C", 17, imageClickListener);
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    public static void bindStyled(@NonNull WebView webView,
                                  @Nullable String rawText,
                                  @Nullable String imageUrl,
                                  @Nullable Integer imageWidth,
                                  @NonNull String textColorHex,
                                  int fontSizePx,
                                  @Nullable OnImageClickListener imageClickListener) {
        String html = buildHtml(rawText, imageUrl, imageWidth, textColorHex, fontSizePx);
        loadHtmlIntoWebView(webView, html, imageClickListener);
    }

    /** Hiển thị đoạn HTML tổng hợp (câu hỏi + đáp án + lời giải trong 1 WebView duy nhất) với KaTeX offline. */
    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    public static void bindCompositeHtml(@NonNull WebView webView,
                                         @NonNull String bodyHtml,
                                         @Nullable String extraCss,
                                         int fontSizePx,
                                         @Nullable OnImageClickListener imageClickListener) {
        String html = "<!DOCTYPE html><html><head>"
                + "<meta charset=\"utf-8\"/>"
                + ImageDisplay.KATEX_VIEWPORT_META
                + "<link rel=\"stylesheet\" href=\"katex.min.css\"/>"
                + "<style>\n"
                + ImageDisplay.KATEX_WEBVIEW_CSS + "\n"
                + TABLE_CSS
                + "html, body { background: transparent; color: #1F2A5C; font-family: -apple-system, BlinkMacSystemFont, sans-serif; font-size: "
                + fontSizePx + "px; line-height: " + (fontSizePx >= 18 ? "1.6" : "1.55") + "; }\n"
                + ".content { width: 100%; }\n"
                + ".img-wrap { margin-top: 8px; text-align: center; }\n"
                + (extraCss != null ? extraCss : "")
                + "</style>"
                + "<script src=\"katex.min.js\"></script>"
                + "<script src=\"contrib/auto-render.min.js\"></script>"
                + "</head><body>"
                + "<div id=\"math-root\" class=\"content\">" + bodyHtml + "</div>"
                + "<script>"
                + "document.addEventListener('DOMContentLoaded', function() {"
                + "  if (typeof renderMathInElement === 'function') {"
                + "    renderMathInElement(document.getElementById('math-root'), {"
                + "      delimiters: ["
                + "        {left: '$$', right: '$$', display: true},"
                + "        {left: '$', right: '$', display: false},"
                + "        {left: '\\\\[', right: '\\\\]', display: true},"
                + "        {left: '\\\\(', right: '\\\\)', display: false}"
                + "      ],"
                + "      throwOnError: false"
                + "    });"
                + "  }"
                + "});"
                + "</script>"
                + "</body></html>";
        loadHtmlIntoWebView(webView, html, imageClickListener);
    }

    @SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
    private static void loadHtmlIntoWebView(@NonNull WebView webView,
                                            @NonNull String html,
                                            @Nullable OnImageClickListener imageClickListener) {
        WebSettings settings = webView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setAllowFileAccess(true);
        settings.setAllowContentAccess(false);
        settings.setDisplayZoomControls(false);
        settings.setBuiltInZoomControls(false);
        settings.setSupportZoom(false);
        webView.setBackgroundColor(Color.TRANSPARENT);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);

        webView.removeJavascriptInterface("AndroidImageBridge");
        if (imageClickListener != null) {
            webView.addJavascriptInterface(new ImageBridge(imageClickListener), "AndroidImageBridge");
        }

        webView.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                view.postDelayed(view::requestLayout, 80);
            }
        });

        webView.loadDataWithBaseURL("file:///android_asset/katex/", html, "text/html", "UTF-8", null);
    }

    public static String escapeHtml(@Nullable String s) {
        return formatMarkdownAndEscape(s == null ? "" : s);
    }

    public static String clickableImgHtml(@Nullable String imageUrl, @Nullable Integer imageWidth) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) return "";
        String escapedJsUrl = imageUrl.trim()
                .replace("\\", "\\\\")
                .replace("'", "\\'")
                .replace("\"", "&quot;");
        String rawTag = ImageDisplay.katexImgTag(imageUrl.trim(), imageWidth);
        String clickableTag = rawTag.replace("<img ", "<img onclick=\"if(window.AndroidImageBridge){AndroidImageBridge.onImageClick('"
                + escapedJsUrl + "');}\" ");
        return "<div class=\"img-wrap\">" + clickableTag + "</div>";
    }

    public static void destroy(@Nullable WebView webView) {
        if (webView == null) return;
        webView.stopLoading();
        webView.removeJavascriptInterface("AndroidImageBridge");
        if (webView.getParent() instanceof ViewGroup) {
            ((ViewGroup) webView.getParent()).removeView(webView);
        }
        webView.destroy();
    }

    private static String buildHtml(@Nullable String rawText,
                                    @Nullable String imageUrl,
                                    @Nullable Integer imageWidth,
                                    @NonNull String textColorHex,
                                    int fontSizePx) {
        String text = rawText == null ? "" : rawText;
        String safeText = formatMarkdownAndEscape(text);
        String imgSection = "";
        if (imageUrl != null && !imageUrl.trim().isEmpty()) {
            String escapedJsUrl = imageUrl.trim()
                    .replace("\\", "\\\\")
                    .replace("'", "\\'");
            String rawTag = ImageDisplay.katexImgTag(imageUrl.trim(), imageWidth);
            String clickableTag = rawTag.replace("<img ", "<img onclick=\"if(window.AndroidImageBridge){AndroidImageBridge.onImageClick('"
                    + escapedJsUrl + "');}\" ");
            imgSection = "<div class=\"img-wrap\">" + clickableTag + "</div>";
        }

        return "<!DOCTYPE html><html><head>"
                + "<meta charset=\"utf-8\"/>"
                + ImageDisplay.KATEX_VIEWPORT_META
                + "<link rel=\"stylesheet\" href=\"katex.min.css\"/>"
                + "<style>\n"
                + ImageDisplay.KATEX_WEBVIEW_CSS + "\n"
                + TABLE_CSS
                + "html, body { background: transparent; color: " + textColorHex
                + "; font-family: -apple-system, BlinkMacSystemFont, sans-serif; font-size: " + fontSizePx
                + "px; line-height: " + (fontSizePx >= 18 ? "1.6" : "1.55") + "; }\n"
                + ".content { width: 100%; }\n"
                + ".img-wrap { margin-top: 8px; text-align: center; }\n"
                + "</style>"
                + "<script src=\"katex.min.js\"></script>"
                + "<script src=\"contrib/auto-render.min.js\"></script>"
                + "</head><body>"
                + "<div id=\"math-root\" class=\"content\">" + safeText + "</div>"
                + imgSection
                + "<script>"
                + "document.addEventListener('DOMContentLoaded', function() {"
                + "  if (typeof renderMathInElement === 'function') {"
                + "    renderMathInElement(document.getElementById('math-root'), {"
                + "      delimiters: ["
                + "        {left: '$$', right: '$$', display: true},"
                + "        {left: '$', right: '$', display: false},"
                + "        {left: '\\\\[', right: '\\\\]', display: true},"
                + "        {left: '\\\\(', right: '\\\\)', display: false}"
                + "      ],"
                + "      throwOnError: false"
                + "    });"
                + "  }"
                + "});"
                + "</script>"
                + "</body></html>";
    }

    private static String formatMarkdownAndEscape(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        String[] lines = raw.split("\\r?\\n", -1);
        StringBuilder out = new StringBuilder(raw.length());
        StringBuilder textBuf = new StringBuilder();

        int i = 0;
        while (i < lines.length) {
            String line = lines[i];
            String next = (i + 1 < lines.length) ? lines[i + 1] : null;
            if (line.trim().contains("|") && next != null && MD_SEPARATOR.matcher(next.trim()).matches()) {
                if (textBuf.length() > 0) {
                    out.append(escapeHtmlPreserveLatex(textBuf.toString()).replace("\n", "<br/>"));
                    textBuf.setLength(0);
                }
                List<String> bodyLines = new ArrayList<>();
                int j = i + 2;
                while (j < lines.length && lines[j].trim().startsWith("|") && lines[j].trim().contains("|")) {
                    bodyLines.add(lines[j]);
                    j++;
                }
                out.append(buildHtmlTable(line, bodyLines));
                i = j;
                continue;
            }
            if (textBuf.length() > 0) textBuf.append('\n');
            textBuf.append(line);
            i++;
        }
        if (textBuf.length() > 0) {
            out.append(escapeHtmlPreserveLatex(textBuf.toString()).replace("\n", "<br/>"));
        }
        return out.toString();
    }

    private static String buildHtmlTable(String headerLine, List<String> bodyLines) {
        List<String> headers = splitMarkdownCells(headerLine);
        int cols = headers.size();
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"table-wrap\"><table class=\"quiz-table\"><thead><tr>");
        for (String h : headers) {
            sb.append("<th>").append(escapeHtmlPreserveLatex(h)).append("</th>");
        }
        sb.append("</tr></thead>");
        if (!bodyLines.isEmpty()) {
            sb.append("<tbody>");
            for (String line : bodyLines) {
                List<String> cells = splitMarkdownCells(line);
                sb.append("<tr>");
                for (int c = 0; c < cols; c++) {
                    String val = c < cells.size() ? cells.get(c) : "";
                    sb.append("<td>").append(escapeHtmlPreserveLatex(val)).append("</td>");
                }
                sb.append("</tr>");
            }
            sb.append("</tbody>");
        }
        sb.append("</table></div>");
        return sb.toString();
    }

    private static List<String> splitMarkdownCells(String line) {
        String trimmed = line.trim();
        List<String> cells = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (ch == '\\' && i + 1 < trimmed.length() && trimmed.charAt(i + 1) == '|') {
                cur.append('|');
                i++;
                continue;
            }
            if (ch == '|') {
                cells.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        cells.add(cur.toString().trim());
        if (trimmed.startsWith("|") && !cells.isEmpty() && cells.get(0).isEmpty()) {
            cells.remove(0);
        }
        if (trimmed.endsWith("|") && !cells.isEmpty() && cells.get(cells.size() - 1).isEmpty()) {
            cells.remove(cells.size() - 1);
        }
        return cells;
    }

    private static String escapeHtmlPreserveLatex(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    private static class ImageBridge {
        private final Handler main = new Handler(Looper.getMainLooper());
        private final OnImageClickListener listener;

        ImageBridge(OnImageClickListener listener) {
            this.listener = listener;
        }

        @JavascriptInterface
        public void onImageClick(String url) {
            main.post(() -> {
                if (url != null && !url.isEmpty()) listener.onImageClick(url);
            });
        }
    }
}
