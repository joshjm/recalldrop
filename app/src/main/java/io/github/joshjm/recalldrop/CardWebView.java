package io.github.joshjm.recalldrop;

import android.content.ContentResolver;
import android.content.Context;
import android.net.Uri;
import android.view.View;
import android.webkit.MimeTypeMap;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Locale;
import java.util.Map;

final class CardWebView extends WebView {
    CardWebView(Context context) {
        super(context);
        setBackgroundColor(context.getColor(R.color.card_background));
        setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        setLongClickable(false);
        setOnLongClickListener(v -> true);
        WebSettings web = getSettings();
        web.setJavaScriptEnabled(false);
        web.setAllowContentAccess(false);
        web.setAllowFileAccess(false);
        web.setBlockNetworkLoads(true);
        web.setCacheMode(WebSettings.LOAD_NO_CACHE);
        web.setTextZoom(Math.round(getResources().getConfiguration().fontScale * 100));
    }

    void show(CardHtml card, Map<String, Uri> files, Runnable ready, Runnable imageError) {
        ContentResolver resolver = getContext().getContentResolver();
        String page = "data:text/html;charset=utf-8;base64,"
                + Base64.getEncoder().encodeToString(card.html().getBytes(StandardCharsets.UTF_8));
        setWebViewClient(new WebViewClient() {
            private boolean presented;

            @Override public void onPageCommitVisible(WebView view, String url) {
                // The first frame can be ready well before a large image finishes loading.
                afterDraw(view);
            }

            @Override public void onPageFinished(WebView view, String url) {
                afterDraw(view);
            }

            private void afterDraw(WebView view) {
                if (view.getParent() == null) return;
                view.postVisualStateCallback(0, new VisualStateCallback() {
                    @Override public void onComplete(long id) {
                        if (view.getParent() == null) return;
                        int height = Math.round(view.getContentHeight() * getResources().getDisplayMetrics().density);
                        view.getLayoutParams().height = Math.max(view.getMinimumHeight(), height);
                        view.requestLayout();
                        if (!presented && height > 0) {
                            presented = true;
                            view.postOnAnimation(ready);
                        }
                    }
                });
            }

            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return true;
            }

            @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (request.isForMainFrame() && page.equals(request.getUrl().toString())) return null;
                String name = card.images().get(request.getUrl().toString());
                if (name != null && !request.isForMainFrame() && files.containsKey(name)) {
                    String extension = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
                    String mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension);
                    if (mime != null && mime.startsWith("image/") && !mime.equals("image/svg+xml")) {
                        try {
                            InputStream stream = resolver.openInputStream(files.get(name));
                            if (stream != null) return new WebResourceResponse(mime, null, stream);
                        } catch (IOException | SecurityException e) {
                            post(imageError);
                            return blocked();
                        }
                    }
                    post(imageError);
                }
                return blocked();
            }

            private WebResourceResponse blocked() {
                return new WebResourceResponse("text/plain", "utf-8", null);
            }
        });
        loadUrl(page);
    }
}
