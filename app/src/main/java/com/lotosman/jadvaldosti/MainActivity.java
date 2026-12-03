package com.lotosman.jadvaldosti;

import android.app.Activity;
import android.os.Bundle;
import android.content.Intent;
import android.net.Uri;
import android.webkit.WebResourceRequest;
import android.widget.Toast;
import android.speech.tts.TextToSpeech;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import java.util.Locale;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;

public class MainActivity extends Activity {
    private WebView webView;
    private TextToSpeech tts;
    private volatile boolean ttsReady = false;
    private volatile boolean ttsChecked = false;

    @Override public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF173F2B);
        getWindow().setNavigationBarColor(0xFF103B2A);

        installWordBank();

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
        webView.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return handleExternalLink(request.getUrl());
            }
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleExternalLink(Uri.parse(url));
            }
        });
        webView.setWebChromeClient(new WebChromeClient());
        webView.getSettings().setJavaScriptEnabled(true);
        webView.getSettings().setDomStorageEnabled(true);
        webView.addJavascriptInterface(new TtsBridge(), "AndroidTTS");
        setContentView(webView);
        webView.loadUrl("file:///android_asset/index.html");
    }

    private boolean handleExternalLink(Uri uri) {
        if (uri == null) return false;
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if ("file".equals(scheme) || "about".equals(scheme) || "javascript".equals(scheme)) return false;
        try {
            Intent intent;
            if ("mailto".equals(scheme)) {
                intent = new Intent(Intent.ACTION_SENDTO, uri);
                intent = Intent.createChooser(intent, "ارسال ایمیل با...");
            } else if ("https".equals(scheme) || "http".equals(scheme) ||
                       "tg".equals(scheme) || "telegram".equals(scheme)) {
                intent = new Intent(Intent.ACTION_VIEW, uri);
            } else {
                return false;
            }
            startActivity(intent);
            return true;
        } catch (Exception e) {
            Toast.makeText(MainActivity.this,
                "برنامه‌ای برای باز کردن این پیوند پیدا نشد.", Toast.LENGTH_LONG).show();
            return true;
        }
    }

    private void installWordBank() {
        File folder = new File(getFilesDir(), "wordbank");
        if (!folder.exists()) folder.mkdirs();
        File target = new File(folder, "words.json");
        try (InputStream in = getAssets().open("words.json");
             FileOutputStream out = new FileOutputStream(target, false)) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            out.flush();
        } catch (Exception e) {
            android.util.Log.e("JadvalDosti", "Could not install offline word bank", e);
        }
    }

    private String readWordBank() {
        File source = new File(new File(getFilesDir(), "wordbank"), "words.json");
        try (FileInputStream in = new FileInputStream(source);
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            return out.toString("UTF-8");
        } catch (Exception e) {
            android.util.Log.e("JadvalDosti", "Could not read offline word bank", e);
            return "{\"version\":0,\"words\":[]}";
        }
    }

    private class TtsBridge {
        @JavascriptInterface public String getWordBank() { return readWordBank(); }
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