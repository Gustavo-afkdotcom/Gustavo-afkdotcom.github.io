package co.gustavo.fluidoled;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Color;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import java.io.IOException;

/** Configura un WebView que carga la página desde los assets con un origen https fijo. */
final class Page {
    static final String HOST = "appassets.androidplatform.net";
    static final String URL = "https://" + HOST + "/fluido/index.html";

    private Page() {}

    @SuppressLint("SetJavaScriptEnabled")
    static WebView create(Context ctx) {
        WebView w = new WebView(ctx);
        w.setBackgroundColor(Color.BLACK);
        WebSettings s = w.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setAllowFileAccess(false);
        s.setCacheMode(WebSettings.LOAD_NO_CACHE);   // siempre la versión de la página que viene en la app
        w.setVerticalScrollBarEnabled(false);
        w.setHorizontalScrollBarEnabled(false);
        w.setOverScrollMode(WebView.OVER_SCROLL_NEVER);
        w.setWebViewClient(new WebViewClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest req) {
                if (HOST.equals(req.getUrl().getHost()) && req.getUrl().getPath() != null
                        && req.getUrl().getPath().startsWith("/fluido/")) {
                    try {
                        return new WebResourceResponse("text/html", "utf-8", view.getContext().getAssets().open("index.html"));
                    } catch (IOException e) {
                        return null;
                    }
                }
                return null;
            }
        });
        return w;
    }
}
