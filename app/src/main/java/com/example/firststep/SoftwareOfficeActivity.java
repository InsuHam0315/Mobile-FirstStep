package com.example.firststep;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;
import com.example.firststep.game.composition.identity.SessionActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

/** Visit information published by the university's software department. */
public final class SoftwareOfficeActivity extends SessionActivity {
    public static Intent createIntent(Context context) {
        return new Intent(context, SoftwareOfficeActivity.class);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_software_office);
        ViewCompat.setAccessibilityHeading(findViewById(R.id.software_office_title), true);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.software_office_root),
                (view, insets) -> {
                    Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
                    view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
                    return insets;
                });
        findViewById(R.id.software_office_dial).setOnClickListener(view -> {
            try {
                startActivity(new Intent(Intent.ACTION_DIAL, Uri.fromParts("tel",
                        getString(R.string.software_office_number), null)));
            } catch (ActivityNotFoundException unavailable) {
                Toast.makeText(this, R.string.software_office_phone, Toast.LENGTH_SHORT).show();
            }
        });
        findViewById(R.id.software_office_map).setOnClickListener(
                view -> startActivity(RouteMapActivity.digitalInformationHallIntent(this)));
        findViewById(R.id.software_office_source_location).setOnClickListener(
                view -> openSource(R.string.software_office_source_location_url));
        findViewById(R.id.software_office_source_room).setOnClickListener(
                view -> openSource(R.string.software_office_source_room_url));
        findViewById(R.id.software_office_back).setOnClickListener(view -> finish());
    }

    private void openSource(int urlId) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(urlId))));
        } catch (ActivityNotFoundException unavailable) {
            Toast.makeText(this, R.string.software_office_browser_unavailable, Toast.LENGTH_SHORT)
                    .show();
        }
    }
}
