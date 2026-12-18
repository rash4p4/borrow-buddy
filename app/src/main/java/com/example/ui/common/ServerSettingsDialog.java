package com.example.ui.common;

import android.content.Context;
import android.util.Patterns;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.example.R;
import com.example.data.remote.ApiClient;
import com.example.data.remote.BorrowBuddyApiRepository;
import com.example.data.remote.SessionManager;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

/**
 * Dialog for configuring the Apache Tomcat base URL, testing /api/health,
 * or toggling local offline SQLite mode.
 */
public final class ServerSettingsDialog {

    private ServerSettingsDialog() {
    }

    public static void show(Context context) {
        BorrowBuddyApiRepository apiRepo = BorrowBuddyApiRepository.getInstance(context);
        SessionManager session = apiRepo.getSession();

        int padding = context.getResources().getDimensionPixelSize(R.dimen.spacing_md);
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setPadding(padding, padding, padding, 0);

        EditText etUrl = new EditText(context);
        etUrl.setHint(R.string.hint_server_url);
        etUrl.setText(session.getBaseUrl());
        etUrl.setSingleLine(true);
        layout.addView(etUrl);

        CheckBox cbLocal = new CheckBox(context);
        cbLocal.setText(R.string.label_use_local_sqlite);
        cbLocal.setChecked(session.isLocalSqliteMode());
        cbLocal.setPadding(0, padding / 2, 0, 0);
        layout.addView(cbLocal);

        AlertDialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.server_settings_title)
                .setView(layout)
                .setNeutralButton(R.string.btn_test_connection, null)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (d, which) -> {
                    String url = etUrl.getText().toString().trim();
                    if (!cbLocal.isChecked() && (!Patterns.WEB_URL.matcher(url).matches()
                            || (!url.startsWith("http://") && !url.startsWith("https://")))) {
                        Toast.makeText(context, R.string.error_server_url_invalid, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    session.setBaseUrl(url);
                    session.setLocalSqliteMode(cbLocal.isChecked());
                    Toast.makeText(context, R.string.msg_server_saved, Toast.LENGTH_SHORT).show();
                })
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> {
            String url = etUrl.getText().toString().trim();
            if (!url.startsWith("http://") && !url.startsWith("https://")) {
                Toast.makeText(context, R.string.error_server_url_invalid, Toast.LENGTH_SHORT).show();
                return;
            }
            apiRepo.testHealth(url, new ApiClient.ApiCallback<Boolean>() {
                @Override
                public void onSuccess(Boolean ok) {
                    Toast.makeText(
                            context,
                            Boolean.TRUE.equals(ok) ? R.string.msg_server_connected : R.string.error_network_connection,
                            Toast.LENGTH_SHORT
                    ).show();
                }

                @Override
                public void onError(String message) {
                    Toast.makeText(context, message, Toast.LENGTH_LONG).show();
                }
            });
        }));

        dialog.show();
    }
}
