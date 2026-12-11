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

/**
 * Helper hiển thị nội dung câu hỏi / đáp án / lời giải bằng KaTeX offline trong WebView,
 * dùng assets/katex/ và ImageDisplay.KATEX_WEBVIEW_CSS + ImageDisplay.katexImgTag.
 */
public final class KatexViewHelper {

    public interface OnImageClickListener {
        void onImageClick(String imageUrl);
    }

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
        return escapeHtmlPreserveLatex(s == null ? "" : s).replace("\n", "<br/>");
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
        String safeText = escapeHtmlPreserveLatex(text).replace("\n", "<br/>");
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
