package com.example.lifesync.ui.journal;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.lifesync.R;
import com.example.lifesync.core.SwipeToDelete;
import com.example.lifesync.core.Undo;
import com.example.lifesync.data.JournalEntry;
import com.example.lifesync.databinding.FragmentJournalListBinding;

import java.util.Map;

/** Journal: search, entries grouped by month, full-screen editor, swipe to delete with undo. */
public class JournalFragment extends Fragment implements JournalAdapter.Listener {

    private FragmentJournalListBinding b;
    private JournalViewModel vm;
    private JournalAdapter adapter;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle state) {
        b = FragmentJournalListBinding.inflate(inflater, container, false);
        return b.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        vm = new ViewModelProvider(this).get(JournalViewModel.class);
        adapter = new JournalAdapter(this);
        b.list.setLayoutManager(new LinearLayoutManager(requireContext()));
        b.list.setAdapter(adapter);
        b.list.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 8) b.newEntry.shrink();
                else if (dy < -8) b.newEntry.extend();
            }
        });
        SwipeToDelete.attach(b.list, new SwipeToDelete.Callbacks() {
            @Override public boolean canSwipe(int position) { return adapter.isEntry(position); }
            @Override public void onSwiped(int position) { deleteWithUndo(adapter.entryAt(position)); }
        });

        b.search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int c, int d) {}
            @Override public void onTextChanged(CharSequence s, int a, int c, int d) { vm.setQuery(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });
        b.search.setOnEditorActionListener((v, id, e) -> {
            if (id == EditorInfo.IME_ACTION_SEARCH) {
                InputMethodManager imm = ContextCompat.getSystemService(requireContext(), InputMethodManager.class);
                if (imm != null) imm.hideSoftInputFromWindow(v.getWindowToken(), 0);
                v.clearFocus();
                return true;
            }
            return false;
        });
        b.newEntry.setOnClickListener(v -> startActivity(JournalEditorActivity.newEntry(requireContext())));

        vm.count().observe(getViewLifecycleOwner(), n -> b.summary.setText(
                getString(n == 1 ? R.string.journal_count_one : R.string.journal_count_many, n)));
        vm.rows().observe(getViewLifecycleOwner(), adapter::submitList);
    }

    @Override
    public void onEntryClick(@NonNull JournalEntry entry) {
        startActivity(JournalEditorActivity.open(requireContext(), entry.id));
    }

    private void deleteWithUndo(JournalEntry e) {
        Map<String, Object> original = vm.repo().delete(e.id);
        Undo.show(b.getRoot(), b.newEntry, R.string.journal_deleted,
                original == null ? null : () -> vm.repo().restore(e.id, original));
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        b = null;
    }
}
