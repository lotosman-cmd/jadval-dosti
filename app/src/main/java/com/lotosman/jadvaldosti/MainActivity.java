package com.lotosman.jadvaldosti;

import android.app.Activity;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.util.Locale;

public class MainActivity extends Activity {
    private WebView webView;
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private volatile boolean ttsChecked = false;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF173F2B);
        getWindow().setNavigationBarColor(0xFF103B2A);

        tts = new TextToSpeech(this, status -> {
            ttsChecked = true;
            if (status == TextToSpeech.SUCCESS && tts != null) {
                int result = tts.setLanguage(new Locale("fa", "IR"));
                if (result == TextToSpeech.LANG_MISSING_DATA ||
                    result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    result = tts.setLanguage(new Locale("fa"));
                }
                ttsReady = result != TextToSpeech.LANG_MISSING_DATA &&
                           result != TextToSpeech.LANG_NOT_SUPPORTED;
                if (ttsReady) {
                    tts.setSpeechRate(0.82f);
                    tts.setPitch(1.0f);
                }
            }
        });

        webView = new WebView(this);
        webView.setWebViewClient(new WebViewClient());
        webView.setWebChromeClient(new WebChromeClient());
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.addJavascriptInterface(new TtsBridge(), "AndroidTTS");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    private class TtsBridge {
        @JavascriptInterface public boolean isReady() {
            return ttsReady && tts != null;
        }
        @JavascriptInterface public String getStatus() {
            if (!ttsChecked) return "loading";
            return ttsReady ? "ready" : "missing";
        }
        @JavascriptInterface public boolean speak(String text) {
            if (!ttsReady || tts == null || text == null || text.trim().isEmpty()) return false;
            runOnUiThread(() -> {
                if (tts != null && ttsReady) {
                    tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jadval-dosti-utterance");
                }
            });
            return true;
        }
        @JavascriptInterface public void stop() {
            runOnUiThread(() -> { if (tts != null) tts.stop(); });
        }
    }

    @Override public void onBackPressed() {
        if (webView != null && webView.canGoBack()) webView.goBack(); else super.onBackPressed();
    }
    @Override protected void onDestroy() {
        if (webView != null) { webView.removeJavascriptInterface("AndroidTTS"); webView.destroy(); }
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}