package com.example.lifesync;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.viewpager2.adapter.FragmentStateAdapter;
import androidx.viewpager2.widget.ViewPager2;

import com.example.lifesync.core.AppSettings;
import com.example.lifesync.core.Auth;
import com.example.lifesync.databinding.ActivityMainBinding;
import com.example.lifesync.ui.budget.BudgetFragment;
import com.example.lifesync.ui.home.HomeFragment;
import com.example.lifesync.ui.journal.JournalFragment;
import com.example.lifesync.ui.tasks.TasksFragment;

/**
 * App shell: five tabs you can tap in the bottom bar or swipe between. All tabs stay alive
 * (offscreen limit), so switching keeps scroll position and live data without reloading.
 */
public class MainActivity extends AppCompatActivity {

    /** Extra used by notifications/widget to open a specific tab, e.g. "tasks". */
    public static final String EXTRA_OPEN_TAB = "fragment";
    /** Optional extra: something to do once the tab is open (widget "+" buttons). */
    public static final String EXTRA_ACTION = "action";
    public static final String ACTION_ADD_TASK = "add_task";
    public static final String ACTION_ADD_EXPENSE = "add_expense";

    @Nullable private String pendingAction;

    private final ActivityResultLauncher<String> notificationPermission =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), granted -> { });

    private static final int[] TABS = {R.id.nav_home, R.id.nav_tasks, R.id.nav_budget, R.id.nav_journal, R.id.nav_profile};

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

        binding.pager.setAdapter(new FragmentStateAdapter(this) {
            @NonNull
            @Override
            public Fragment createFragment(int position) {
                switch (position) {
                    case 1: return new TasksFragment();
                    case 2: return new BudgetFragment();
                    case 3: return new JournalFragment();
                    case 4: return new ProfileFragment();
                    default: return new HomeFragment();
                }
            }

            @Override
            public int getItemCount() {
                return TABS.length;
            }
        });
        binding.pager.setOffscreenPageLimit(TABS.length - 1);
        binding.pager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                if (binding.bottomNav.getSelectedItemId() != TABS[position]) {
                    binding.bottomNav.setSelectedItemId(TABS[position]);
                }
                backToHome.setEnabled(position != 0);
            }
        });
        binding.bottomNav.setOnItemSelectedListener(item -> {
            int index = indexOf(item.getItemId());
            if (binding.pager.getCurrentItem() != index) {
                // Neighbouring tabs slide; distant ones jump without flashing through the ones between.
                boolean adjacent = Math.abs(binding.pager.getCurrentItem() - index) == 1;
                binding.pager.setCurrentItem(index, adjacent);
            }
            return true;
        });
        binding.bottomNav.setOnItemReselectedListener(item -> { /* no-op */ });

        backToHome = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                openTab(R.id.nav_home);
            }
        };
        getOnBackPressedDispatcher().addCallback(this, backToHome);

        if (savedInstanceState == null) {
            binding.pager.setCurrentItem(indexOf(tabFromIntent(getIntent())), false);
            pendingAction = getIntent().getStringExtra(EXTRA_ACTION);
            askForNotificationsOnce();
        }
        backToHome.setEnabled(binding.pager.getCurrentItem() != 0);
    }

    @Override
    protected void onNewIntent(@NonNull Intent intent) {
        super.onNewIntent(intent);
        if (binding != null && intent.hasExtra(EXTRA_OPEN_TAB)) {
            pendingAction = intent.getStringExtra(EXTRA_ACTION);
            openTab(tabFromIntent(intent));
        }
    }

    /** Returns true once if {@code action} was requested (e.g. by a widget), so the tab can act on it. */
    public boolean consumeAction(@NonNull String action) {
        if (!action.equals(pendingAction)) return false;
        pendingAction = null;
        return true;
    }

    /**
     * Android 13+: ask for notification permission once, so the daily reminder can be shown.
     * If declined, it can be turned on later from Profile → Reminders.
     */
    private void askForNotificationsOnce() {
        if (Build.VERSION.SDK_INT < 33 || !AppSettings.reminderOn(this) || AppSettings.askedNotifications(this)) return;
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED) return;
        AppSettings.setAskedNotifications(this);
        notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
    }

    /** Switches to a tab (used by Home's cards and Back). */
    public void openTab(@IdRes int id) {
        binding.bottomNav.setSelectedItemId(id);
    }

    private static int indexOf(@IdRes int id) {
        for (int i = 0; i < TABS.length; i++) if (TABS[i] == id) return i;
        return 0;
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
        ViewCompat.setOnApplyWindowInsetsListener(binding.pager, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, 0);
            return insets;
        });
    }
}
