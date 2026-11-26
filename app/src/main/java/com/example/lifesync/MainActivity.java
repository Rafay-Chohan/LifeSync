package com.example.lifesync;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.example.lifesync.core.Auth;
import com.example.lifesync.databinding.ActivityMainBinding;
import com.example.lifesync.ui.home.HomeFragment;

/**
 * App shell: five tabs in a Material 3 bottom bar. Each tab's fragment is created once and then
 * shown/hidden, so switching tabs keeps scroll position and doesn't reload data.
 */
public class MainActivity extends AppCompatActivity {

    /** Extra used by notifications/widget to open a specific tab, e.g. "tasks". */
    public static final String EXTRA_OPEN_TAB = "fragment";

    private static final String STATE_SELECTED = "selected_tab";

    private ActivityMainBinding binding;
    private OnBackPressedCallback backToHome;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Route before inflating anything, so no screen queries Firestore without a user.
        if (Auth.currentUser() == null) {
            startActivity(new Intent(this, SignIn.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
            finish();
            return;
        }

        EdgeToEdge.enable(this);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applyInsets();

        binding.bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });
        binding.bottomNav.setOnItemReselectedListener(item -> { /* no-op */ });
        binding.refresh.setOnClickListener(v -> {
            Fragment current = currentFragment();
            if (current instanceof RefreshableFragment) ((RefreshableFragment) current).refreshContent();
        });

        backToHome = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                binding.bottomNav.setSelectedItemId(R.id.nav_home);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backToHome);

        int initial = savedInstanceState != null
                ? savedInstanceState.getInt(STATE_SELECTED, R.id.nav_home)
                : tabFromIntent(getIntent());
        binding.bottomNav.setSelectedItemId(initial);
        showTab(initial);
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        if (binding != null && intent.hasExtra(EXTRA_OPEN_TAB)) {
            binding.bottomNav.setSelectedItemId(tabFromIntent(intent));
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        if (binding != null) outState.putInt(STATE_SELECTED, binding.bottomNav.getSelectedItemId());
    }

    private void showTab(@IdRes int id) {
        FragmentManager fm = getSupportFragmentManager();
        String tag = tagFor(id);
        Fragment target = fm.findFragmentByTag(tag);
        FragmentTransaction tx = fm.beginTransaction().setReorderingAllowed(true);
        for (Fragment f : fm.getFragments()) {
            if (f != target && f.isAdded() && !f.isHidden()) tx.hide(f);
        }
        if (target == null) {
            tx.add(R.id.fragmentContainer, createFragment(id), tag);
        } else {
            tx.show(target);
        }
        tx.commitNow();

        boolean legacyTab = id == R.id.nav_tasks || id == R.id.nav_budget || id == R.id.nav_journal;
        binding.refresh.setVisibility(legacyTab ? View.VISIBLE : View.GONE);
        backToHome.setEnabled(id != R.id.nav_home);
    }

    /** Switches tab; with {@code openAdd}, also opens that tab's "add" sheet (used by Home quick actions). */
    public void openTab(@IdRes int id, boolean openAdd) {
        binding.bottomNav.setSelectedItemId(id);
        if (!openAdd) return;
        Fragment f = currentFragment();
        View root = f == null ? null : f.getView();
        if (root == null) return;
        // Interim: v1 screens expose their add button; replaced by a proper API as each screen is rebuilt.
        int addId = id == R.id.nav_tasks ? R.id.btnAddTask
                : id == R.id.nav_budget ? R.id.btnAddExpense
                : id == R.id.nav_journal ? R.id.btnAddJournal : View.NO_ID;
        View add = root.findViewById(addId);
        if (add != null) add.performClick();
    }

    private Fragment currentFragment() {
        return getSupportFragmentManager().findFragmentByTag(tagFor(binding.bottomNav.getSelectedItemId()));
    }

    private static Fragment createFragment(@IdRes int id) {
        if (id == R.id.nav_tasks) return new TaskFragment();
        if (id == R.id.nav_budget) return new ExpenseFragment();
        if (id == R.id.nav_journal) return new JournalFragment();
        if (id == R.id.nav_profile) return new ProfileFragment();
        return new HomeFragment();
    }

    private static String tagFor(@IdRes int id) {
        return "tab_" + id;
    }

    private static int tabFromIntent(Intent intent) {
        String tab = intent == null ? null : intent.getStringExtra(EXTRA_OPEN_TAB);
        if ("tasks".equals(tab)) return R.id.nav_tasks;
        if ("budget".equals(tab)) return R.id.nav_budget;
        if ("journal".equals(tab)) return R.id.nav_journal;
        if ("profile".equals(tab)) return R.id.nav_profile;
        return R.id.nav_home;
    }

    /** Edge-to-edge: content starts below the status bar; the bottom bar pads itself for the nav bar. */
    private void applyInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.fragmentContainer, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) binding.refresh.getLayoutParams();
            int base = getResources().getDimensionPixelSize(R.dimen.space_16);
            lp.topMargin = base + bars.top;
            lp.rightMargin = base + bars.right;
            binding.refresh.setLayoutParams(lp);
            return insets;
        });
    }
}
