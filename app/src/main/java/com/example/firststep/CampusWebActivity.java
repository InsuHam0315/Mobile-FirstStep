package com.example.firststep;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.firststep.game.composition.identity.SessionActivity;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/** In-app viewer for public campus resources. Authentication uses its own provider flow. */
public final class CampusWebActivity extends SessionActivity {
  private WebView web;
  private ProgressBar progress;
  private String failedUrl;

  public static Intent intent(Context context, String url) {
    return new Intent(context, CampusWebActivity.class).setData(Uri.parse(url));
  }

  static boolean allows(String url) {
    if (url == null) return false;
    try {
      URI uri = new URI(url);
      if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null
          || uri.getRawUserInfo() != null || (uri.getPort() != -1 && uri.getPort() != 443)) return false;
      String host = uri.getHost().toLowerCase(Locale.ROOT);
      return host.equals("kunsan.ac.kr") || host.endsWith(".kunsan.ac.kr")
          || (host.equals("www.openstreetmap.org") && "/copyright".equals(uri.getPath()));
    } catch (URISyntaxException invalid) {
      return false;
    }
  }

  @Override @SuppressLint("SetJavaScriptEnabled")
  protected void onCreate(Bundle state) {
    super.onCreate(state);
    String initial = getIntent().getDataString();
    if (!allows(initial)) { finish(); return; }
    setContentView(R.layout.activity_campus_web);
    ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.campus_web_root), (view, insets) -> {
      Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
      view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
      return insets;
    });
    web = findViewById(R.id.campus_web_content);
    progress = findViewById(R.id.campus_web_progress);
    findViewById(R.id.campus_web_back).setOnClickListener(v -> back());
    findViewById(R.id.campus_web_close).setOnClickListener(v -> finish());
    findViewById(R.id.campus_web_retry).setOnClickListener(v -> {
      if (allows(failedUrl)) web.loadUrl(failedUrl);
    });
    getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
      @Override public void handleOnBackPressed() { back(); }
    });

    WebSettings settings = web.getSettings();
    settings.setJavaScriptEnabled(true); // The university panorama uses JavaScript and WebGL.
    settings.setDomStorageEnabled(true);
    settings.setAllowFileAccess(false);
    settings.setAllowContentAccess(false);
    settings.setGeolocationEnabled(false);
    settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
    web.setDownloadListener((url, agent, disposition, mime, length) -> {
      if (!openBusDocument(initial, url)) Toast.makeText(this, R.string.campus_web_file, Toast.LENGTH_SHORT).show();
    });
    web.setWebChromeClient(new WebChromeClient() {
      @Override public void onProgressChanged(WebView view, int value) {
        progress.setProgress(value);
        progress.setVisibility(value < 100 && failedUrl == null ? View.VISIBLE : View.GONE);
      }
    });
    web.setWebViewClient(new WebViewClient() {
      @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
        if (!request.isForMainFrame()) return false;
        if (openBusDocument(initial, request.getUrl().toString())) return true;
        if (allows(request.getUrl().toString())) return false;
        Toast.makeText(CampusWebActivity.this, R.string.campus_web_blocked, Toast.LENGTH_SHORT).show();
        return true;
      }

      @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
        if (!allows(url)) { view.stopLoading(); showError(initial); return; }
        failedUrl = null;
        findViewById(R.id.campus_web_error).setVisibility(View.GONE);
        web.setVisibility(View.VISIBLE);
        ((TextView) findViewById(R.id.campus_web_origin)).setText(Uri.parse(url).getHost());
      }

      @Override public void onPageCommitVisible(WebView view, String url) {
        keepBusLinksInPage(view, url);
      }

      @Override public void onPageFinished(WebView view, String url) {
        keepBusLinksInPage(view, url);
      }

      @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
        if (request.isForMainFrame()) showError(request.getUrl().toString());
      }

      @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse response) {
        if (request.isForMainFrame()) showError(request.getUrl().toString());
      }
    });
    if (state == null || web.restoreState(state) == null) web.loadUrl(initial);
    else ((TextView) findViewById(R.id.campus_web_origin)).setText(Uri.parse(web.getUrl() == null ? initial : web.getUrl()).getHost());
  }

  private void keepBusLinksInPage(WebView view, String url) {
    if (!allows(url) || !"DOM_000000105006002003".equals(Uri.parse(url).getQueryParameter("menuCd"))) return;
    // The official board marks these downloads target=_blank. Route them through the same
    // WebView navigator so the app can recognize and open the university PDF.
    view.evaluateJavascript("Array.from(document.links).filter(a=>a.pathname==='/board/download.kunsan').forEach(a=>a.target='_self')", null);
  }

  private boolean openBusDocument(String initial, String target) {
    if (!CampusBusPdfActivity.isTimetableLink(initial, target)) return false;
    startActivity(new Intent(this, CampusBusPdfActivity.class).setData(Uri.parse(target)));
    return true;
  }

  private void showError(String url) {
    failedUrl = url;
    web.setVisibility(View.GONE);
    progress.setVisibility(View.GONE);
    findViewById(R.id.campus_web_error).setVisibility(View.VISIBLE);
  }

  private void back() {
    if (web.canGoBack()) web.goBack();
    else finish();
  }

  @Override protected void onSaveInstanceState(Bundle state) {
    super.onSaveInstanceState(state);
    if (web != null) web.saveState(state);
  }

  @Override protected void onDestroy() {
    if (web != null) {
      web.stopLoading();
      ((ViewGroup) web.getParent()).removeView(web);
      web.destroy();
    }
    super.onDestroy();
  }
}
