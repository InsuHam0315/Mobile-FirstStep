package com.example.firststep;

import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.pdf.PdfRenderer;
import android.net.Uri;
import android.os.Bundle;
import android.os.ParcelFileDescriptor;
import android.util.Base64;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebView;
import android.widget.TextView;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.firststep.game.composition.identity.SessionActivity;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** In-app viewer for the image-based route documents published on the public bus timetable. */
public final class CampusBusPdfActivity extends SessionActivity {
    private static final int MAX_BYTES = 24 * 1024 * 1024;
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private WebView page;
    private TextView status;
    // The document is opened, read and closed exclusively on the worker.
    private PdfRenderer document;
    private int selected;
    private volatile boolean closed;

    static boolean isTimetableLink(String source, String target) {
        if (!CampusWebActivity.allows(source) || !officialAttachment(target)) return false;
        return "DOM_000000105006002003".equals(Uri.parse(source).getQueryParameter("menuCd"));
    }

    private static boolean officialAttachment(String url) {
        if (!CampusWebActivity.allows(url)) return false;
        Uri uri = Uri.parse(url);
        return "www.kunsan.ac.kr".equalsIgnoreCase(uri.getHost())
                && "/board/download.kunsan".equals(uri.getPath())
                && "CNT_ATCHDOWN".equals(uri.getQueryParameter("boardId"))
                && digits(uri.getQueryParameter("dataSid")) && digits(uri.getQueryParameter("fileSid"));
    }

    private static boolean digits(String value) {
        return value != null && value.matches("[0-9]{1,12}");
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        String url = getIntent().getDataString();
        if (!officialAttachment(url)) { finish(); return; }
        selected = state == null ? 0 : state.getInt("page");
        setContentView(R.layout.activity_campus_bus_pdf);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.bus_pdf_root), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        status = findViewById(R.id.bus_pdf_state);
        page = findViewById(R.id.bus_pdf_page);
        page.getSettings().setAllowFileAccess(false);
        page.getSettings().setAllowContentAccess(false);
        page.getSettings().setBlockNetworkLoads(true);
        page.getSettings().setBuiltInZoomControls(true);
        page.getSettings().setDisplayZoomControls(false);
        page.getSettings().setUseWideViewPort(true);
        findViewById(R.id.bus_pdf_close).setOnClickListener(v -> finish());
        findViewById(R.id.bus_pdf_retry).setOnClickListener(v -> showPage(selected));
        findViewById(R.id.bus_pdf_prev).setOnClickListener(v -> showPage(selected - 1));
        findViewById(R.id.bus_pdf_next).setOnClickListener(v -> showPage(selected + 1));
        showPage(selected);
    }

    private void showPage(int requested) {
        status.setText(R.string.campus_bulletin_loading);
        findViewById(R.id.bus_pdf_retry).setVisibility(View.GONE);
        findViewById(R.id.bus_pdf_navigation).setVisibility(View.INVISIBLE);
        page.setVisibility(View.INVISIBLE);
        worker.execute(() -> {
            try {
                if (closed) return;
                if (document == null) document = openDocument(getIntent().getDataString());
                int count = document.getPageCount();
                int index = Math.max(0, Math.min(count - 1, requested));
                if (closed) return;
                String image = render(index);
                runOnUiThread(() -> {
                    if (closed) return;
                    selected = index;
                    String label = getString(R.string.bus_pdf_page_count, index + 1, count);
                    status.setText(label);
                    // Only a locally rendered bitmap is supplied to this non-network zoom surface.
                    String html = "<meta name='viewport' content='width=device-width,initial-scale=1,maximum-scale=5'>"
                            + "<body style='margin:0'><img width='100%' alt='" + label
                            + "' src='data:image/png;base64," + image + "'></body>";
                    page.loadDataWithBaseURL(null, html, "text/html", "UTF-8", null);
                    page.setVisibility(View.VISIBLE);
                    findViewById(R.id.bus_pdf_prev).setEnabled(index > 0);
                    findViewById(R.id.bus_pdf_next).setEnabled(index + 1 < count);
                    findViewById(R.id.bus_pdf_navigation).setVisibility(View.VISIBLE);
                });
            } catch (IOException | RuntimeException error) {
                runOnUiThread(() -> {
                    if (closed) return;
                    status.setText(R.string.bus_pdf_error);
                    findViewById(R.id.bus_pdf_retry).setVisibility(View.VISIBLE);
                });
            }
        });
    }

    private PdfRenderer openDocument(String url) throws IOException {
        File file = File.createTempFile("bus-route-", ".pdf", getCacheDir());
        HttpURLConnection request = (HttpURLConnection) new URL(url).openConnection();
        try {
            request.setInstanceFollowRedirects(false);
            request.setConnectTimeout(8000);
            request.setReadTimeout(15000);
            if (request.getResponseCode() != 200 || request.getContentLength() > MAX_BYTES) {
                throw new IOException("Unavailable bus route document");
            }
            try (InputStream in = request.getInputStream(); FileOutputStream out = new FileOutputStream(file)) {
                byte[] buffer = new byte[16384];
                int total = 0;
                int size;
                while ((size = in.read(buffer)) != -1) {
                    total += size;
                    if (closed || total > MAX_BYTES) throw new IOException("Route transfer stopped");
                    out.write(buffer, 0, size);
                }
            }
            ParcelFileDescriptor descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY);
            try {
                return new PdfRenderer(descriptor);
            } catch (IOException | RuntimeException invalid) {
                descriptor.close();
                throw invalid;
            }
        } finally {
            request.disconnect();
            // The renderer owns its open descriptor; no named file needs to remain after opening.
            file.delete();
        }
    }

    private String render(int index) throws IOException {
        try (PdfRenderer.Page sheet = document.openPage(index)) {
            float scale = 1900f / Math.max(sheet.getWidth(), sheet.getHeight());
            int width = Math.max(1, Math.round(scale * sheet.getWidth()));
            int height = Math.max(1, Math.round(scale * sheet.getHeight()));
            Bitmap image = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            try {
                image.eraseColor(Color.WHITE);
                sheet.render(image, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY);
                ByteArrayOutputStream data = new ByteArrayOutputStream();
                if (!image.compress(Bitmap.CompressFormat.PNG, 100, data)) throw new IOException("Page unavailable");
                return Base64.encodeToString(data.toByteArray(), Base64.NO_WRAP);
            } finally {
                image.recycle();
            }
        }
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("page", selected);
    }

    @Override protected void onDestroy() {
        closed = true;
        worker.execute(() -> { if (document != null) document.close(); });
        worker.shutdown();
        if (page != null) {
            ((ViewGroup) page.getParent()).removeView(page);
            page.destroy();
        }
        super.onDestroy();
    }
}
