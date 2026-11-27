package com.example.lifesync.ui.journal;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.WindowManager;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.lifesync.R;
import com.example.lifesync.data.JournalEntry;
import com.example.lifesync.data.JournalRepository;
import com.example.lifesync.databinding.ActivityJournalEditorBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Full-screen journal editor. Saves automatically when you leave (back, up arrow or ✓);
 * an untouched or empty new entry is simply discarded.
 */
public class JournalEditorActivity extends AppCompatActivity {

    private static final String EXTRA_ID = "entry_id";

    private ActivityJournalEditorBinding b;
    private JournalRepository repo;
    private String id; // null = new entry
    private String originalTitle = "", originalBody = "";
    private boolean deleted;

    public static Intent newEntry(@NonNull Context c) {
        return new Intent(c, JournalEditorActivity.class);
    }

    public static Intent open(@NonNull Context c, @NonNull String id) {
        return new Intent(c, JournalEditorActivity.class).putExtra(EXTRA_ID, id);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        b = ActivityJournalEditorBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(b.root, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.ime());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });

        // Defensive: never show an entry while the journal is locked (e.g. reopened from Recents).
        if (com.example.lifesync.core.JournalLock.isLocked(this)) { finish(); return; }
        repo = JournalRepository.get(this);
        id = getIntent().getStringExtra(EXTRA_ID);
        LocalDate date = LocalDate.now();
        if (id != null) {
            JournalEntry e = repo.find(id);
            if (e == null) { finish(); return; } // deleted elsewhere
            originalTitle = e.title;
            originalBody = e.body;
            if (e.date != null) date = e.date;
            if (savedInstanceState == null) {
                b.title.setText(e.title);
                b.body.setText(e.body);
            }
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        } else {
            getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
            b.title.requestFocus();
        }
        b.toolbar.setTitle(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.getDefault())));
        b.toolbar.inflateMenu(R.menu.journal_editor);
        b.toolbar.getMenu().findItem(R.id.action_delete).setVisible(id != null);
        b.toolbar.setNavigationOnClickListener(v -> saveAndClose());
        b.toolbar.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.action_done) { saveAndClose(); return true; }
            if (item.getItemId() == R.id.action_delete) { confirmDelete(); return true; }
            return false;
        });
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() { saveAndClose(); }
        });
    }

    private void saveAndClose() {
        save();
        finish();
    }

    private void save() {
        if (deleted) return;
        String title = b.title.getText().toString().trim();
        String body = b.body.getText().toString().trim();
        if (id == null) {
            if (!title.isEmpty() || !body.isEmpty()) repo.add(title, body);
        } else if (!title.equals(originalTitle.trim()) || !body.equals(originalBody.trim())) {
            repo.update(id, title, body);
        }
    }

    private void confirmDelete() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.journal_delete_title)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    deleted = true;
                    repo.delete(id);
                    finish();
                })
                .show();
    }
}
