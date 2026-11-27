package com.example.lifesync.ui.analytics;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.ColorUtils;
import androidx.core.util.Pair;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.lifecycle.ViewModelProvider;

import com.example.lifesync.R;
import com.example.lifesync.core.BudgetColors;
import com.example.lifesync.core.DateRange;
import com.example.lifesync.core.FriendlyDates;
import com.example.lifesync.core.Money;
import com.example.lifesync.data.Expense;
import com.example.lifesync.databinding.ActivityAnalyticsBinding;
import com.github.mikephil.charting.components.XAxis;
import com.github.mikephil.charting.components.YAxis;
import com.github.mikephil.charting.data.BarData;
import com.github.mikephil.charting.data.BarDataSet;
import com.github.mikephil.charting.data.BarEntry;
import com.github.mikephil.charting.data.Entry;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.highlight.Highlight;
import com.github.mikephil.charting.listener.OnChartValueSelectedListener;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Full-screen spending analytics, opened from Budget. Read-only. */
public class AnalyticsActivity extends AppCompatActivity {

    public static final String EXTRA_RANGE = "range"; // DateRange.encode()

    private ActivityAnalyticsBinding b;
    private AnalyticsViewModel vm;
    private Report current;
    private int onSurface, onSurfaceVariant, gridColor, primary, cardColor, tertiary, error;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        b = ActivityAnalyticsBinding.inflate(getLayoutInflater());
        setContentView(b.getRoot());
        ViewCompat.setOnApplyWindowInsetsListener(b.scroll, (v, insets) -> {
            int bottom = insets.getInsets(WindowInsetsCompat.Type.systemBars()).bottom;
            v.setPadding(0, 0, 0, bottom);
            return insets;
        });
        b.toolbar.setNavigationOnClickListener(v -> finish());

        onSurface = MaterialColors.getColor(b.root, com.google.android.material.R.attr.colorOnSurface);
        onSurfaceVariant = MaterialColors.getColor(b.root, com.google.android.material.R.attr.colorOnSurfaceVariant);
        gridColor = MaterialColors.getColor(b.root, com.google.android.material.R.attr.colorOutlineVariant);
        primary = MaterialColors.getColor(b.root, androidx.appcompat.R.attr.colorPrimary);
        cardColor = MaterialColors.getColor(b.root, com.google.android.material.R.attr.colorSurfaceContainerLow);
        tertiary = MaterialColors.getColor(b.root, com.google.android.material.R.attr.colorTertiary);
        error = MaterialColors.getColor(b.root, androidx.appcompat.R.attr.colorError);
        setUpDonut();
        setUpTrend();

        vm = new ViewModelProvider(this).get(AnalyticsViewModel.class);
        String encoded = getIntent().getStringExtra(EXTRA_RANGE);
        vm.init(encoded != null ? DateRange.decode(encoded, LocalDate.now())
                : DateRange.of(DateRange.Preset.THIS_MONTH, LocalDate.now()));

        b.periods.setOnCheckedStateChangeListener((group, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.pThisMonth) vm.select(DateRange.Preset.THIS_MONTH);
            else if (id == R.id.pLastMonth) vm.select(DateRange.Preset.LAST_MONTH);
            else if (id == R.id.pThreeMonths) vm.select(DateRange.Preset.THREE_MONTHS);
            else if (id == R.id.pThisYear) vm.select(DateRange.Preset.THIS_YEAR);
        });
        b.pCustom.setOnClickListener(v -> pickCustomRange());

        vm.range().observe(this, this::renderRange);
        vm.report().observe(this, this::render);
    }

    private void renderRange(DateRange r) {
        int chip = r.preset == DateRange.Preset.LAST_MONTH ? R.id.pLastMonth
                : r.preset == DateRange.Preset.THREE_MONTHS ? R.id.pThreeMonths
                : r.preset == DateRange.Preset.THIS_YEAR ? R.id.pThisYear
                : r.preset == DateRange.Preset.CUSTOM ? R.id.pCustom : R.id.pThisMonth;
        if (b.periods.getCheckedChipId() != chip) b.periods.check(chip);
        b.pCustom.setText(r.preset == DateRange.Preset.CUSTOM ? r.label() : getString(R.string.analytics_custom));
        b.rangeLabel.setText(r.label());
    }

    private void pickCustomRange() {
        DateRange r = vm.range().getValue();
        MaterialDatePicker.Builder<Pair<Long, Long>> builder = MaterialDatePicker.Builder.dateRangePicker();
        if (r != null) {
            builder.setSelection(new Pair<>(utc(r.from), utc(r.to)))
                    .setCalendarConstraints(new CalendarConstraints.Builder().setOpenAt(utc(r.to)).build());
        }
        MaterialDatePicker<Pair<Long, Long>> picker = builder.build();
        picker.addOnPositiveButtonClickListener(sel -> vm.custom(local(sel.first), local(sel.second)));
        picker.addOnDismissListener(d -> renderRange(vm.range().getValue())); // cancel keeps the old range
        picker.show(getSupportFragmentManager(), "range");
    }

    private static long utc(LocalDate d) { return d.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(); }
    private static LocalDate local(Long ms) { return Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate(); }

    // ---------------------------------------------------------------- render

    private void render(Report r) {
        current = r;
        renderComparison(r);
        b.dailyAvg.setText(Money.format(r.dailyAverage));
        b.count.setText(String.valueOf(r.count));
        b.biggest.setText(r.biggest == null ? "—" : Money.format(r.biggest.amount));

        boolean empty = r.count == 0;
        b.empty.setVisibility(empty ? View.VISIBLE : View.GONE);
        b.details.setVisibility(empty ? View.GONE : View.VISIBLE);
        b.categoryCard.setVisibility(empty ? View.GONE : View.VISIBLE);
        if (empty) return;

        renderSavings(r);
        renderDonut(r);
        renderCategoryList(r);
        renderTrend(r);
        renderTop(r);
        renderInsights(r);
    }

    private void renderComparison(Report r) {
        if (r.previousTotal == null) {
            b.comparison.setText(R.string.analytics_vs_prev_none);
            b.comparison.setCompoundDrawablesRelative(null, null, null, null);
            return;
        }
        long pct = Math.round((r.total - r.previousTotal) * 100.0 / r.previousTotal);
        int icon = 0;
        if (pct > 0) {
            b.comparison.setText(getString(R.string.analytics_vs_prev_up, String.valueOf(pct)));
            icon = R.drawable.ic_trend_up;
        } else if (pct < 0) {
            b.comparison.setText(getString(R.string.analytics_vs_prev_down, String.valueOf(-pct)));
            icon = R.drawable.ic_trend_down;
        } else {
            b.comparison.setText(R.string.analytics_vs_prev_same);
        }
        b.comparison.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, 0, 0, 0);
        b.comparison.setCompoundDrawableTintList(ColorStateList.valueOf(onSurfaceVariant));
    }

    private void renderSavings(Report r) {
        if (r.periodIncome == null) {
            b.savingsCard.setVisibility(View.GONE);
            return;
        }
        b.savingsCard.setVisibility(View.VISIBLE);
        long income = r.periodIncome;
        long saved = income - r.total;
        if (saved >= 0) {
            int rate = (int) Math.round(saved * 100.0 / income);
            b.savingsText.setText(getString(R.string.analytics_saved_of, Money.format(saved), Money.format(income), rate));
            b.savingsBar.setIndicatorColor(BudgetColors.forUsage(this, r.total, income));
            b.savingsBar.setProgressCompat((int) (saved * 1000 / income), true);
        } else {
            b.savingsText.setText(getString(R.string.analytics_overspent_of, Money.format(-saved), Money.format(income)));
            b.savingsBar.setIndicatorColor(BudgetColors.forUsage(this, r.total, income));
            b.savingsBar.setProgressCompat(1000, true);
        }
    }

    // Donut: fixed colour per category, 2dp gaps, no slice labels (the list below is the legend + table).
    private void setUpDonut() {
        b.donut.getDescription().setEnabled(false);
        b.donut.getLegend().setEnabled(false);
        b.donut.setDrawEntryLabels(false);
        b.donut.setHoleRadius(70f);
        b.donut.setTransparentCircleRadius(0f);
        b.donut.setHoleColor(cardColor);
        b.donut.setRotationEnabled(false);
        b.donut.setNoDataText("");
        b.donut.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                Report.CategoryShare s = (Report.CategoryShare) e.getData();
                setDonutCenter(getString(s.category.label), Money.format(s.amount));
            }

            @Override
            public void onNothingSelected() {
                if (current != null) setDonutCenter(getString(R.string.analytics_total_spent), Money.format(current.total));
            }
        });
    }

    private void setDonutCenter(String label, String value) {
        SpannableString text = new SpannableString(label + "\n" + value);
        int split = label.length();
        float density = getResources().getDisplayMetrics().scaledDensity;
        text.setSpan(new AbsoluteSizeSpan((int) (12 * density)), 0, split, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(onSurfaceVariant), 0, split, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new AbsoluteSizeSpan((int) (18 * density)), split + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(onSurface), split + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        b.donut.setCenterText(text);
    }

    private void renderDonut(Report r) {
        List<PieEntry> entries = new ArrayList<>();
        List<Integer> colors = new ArrayList<>();
        for (Report.CategoryShare s : r.byCategoryFixed) {
            entries.add(new PieEntry(s.amount, getString(s.category.label), s));
            colors.add(ContextCompat.getColor(this, s.category.color));
        }
        PieDataSet set = new PieDataSet(entries, "");
        set.setColors(colors);
        set.setDrawValues(false);
        set.setSliceSpace(entries.size() > 1 ? 2f : 0f);
        set.setSelectionShift(4f);
        b.donut.setData(new PieData(set));
        b.donut.highlightValues(null);
        setDonutCenter(getString(R.string.analytics_total_spent), Money.format(r.total));
        b.donut.animateY(500);
    }

    private void renderCategoryList(Report r) {
        b.categoryList.removeAllViews();
        LayoutInflater inf = getLayoutInflater();
        for (Report.CategoryShare s : r.byCategoryRanked) {
            View row = inf.inflate(R.layout.item_analytics_category, b.categoryList, false);
            int color = ContextCompat.getColor(this, s.category.color);
            row.findViewById(R.id.swatch).setBackgroundTintList(ColorStateList.valueOf(color));
            ((TextView) row.findViewById(R.id.name)).setText(s.category.label);
            ((TextView) row.findViewById(R.id.amount)).setText(Money.format(s.amount));
            ((TextView) row.findViewById(R.id.percent)).setText(Math.round(s.share * 100) + "%");
            LinearProgressIndicator bar = row.findViewById(R.id.bar);
            bar.setIndicatorColor(color);
            bar.setProgressCompat((int) (s.share * 1000), false);
            b.categoryList.addView(row);
        }
    }

    // Trend: single series in primary, recessive horizontal grid only, no legend, tap a bar for its value.
    private void setUpTrend() {
        b.trend.getDescription().setEnabled(false);
        b.trend.getLegend().setEnabled(false);
        b.trend.setScaleEnabled(false);
        b.trend.setDoubleTapToZoomEnabled(false);
        b.trend.setPinchZoom(false);
        b.trend.setDrawGridBackground(false);
        b.trend.setNoDataText("");
        b.trend.getAxisRight().setEnabled(false);
        b.trend.setExtraBottomOffset(4f);

        XAxis x = b.trend.getXAxis();
        x.setPosition(XAxis.XAxisPosition.BOTTOM);
        x.setDrawGridLines(false);
        x.setDrawAxisLine(false);
        x.setTextColor(onSurfaceVariant);
        x.setGranularity(1f);

        YAxis y = b.trend.getAxisLeft();
        y.setAxisMinimum(0f);
        y.setDrawAxisLine(false);
        y.setGridColor(ColorUtils.setAlphaComponent(gridColor, 0x99));
        y.setGridLineWidth(0.8f);
        y.setTextColor(onSurfaceVariant);
        y.setLabelCount(4, false);
        y.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                if (value >= 100_000) return String.format(Locale.US, "%.0fk", value / 1000);
                if (value >= 1000) return String.format(Locale.US, "%.1fk", value / 1000).replace(".0k", "k");
                return String.valueOf((int) value);
            }
        });

        b.trend.setOnChartValueSelectedListener(new OnChartValueSelectedListener() {
            @Override
            public void onValueSelected(Entry e, Highlight h) {
                Report.Bucket bucket = (Report.Bucket) e.getData();
                String when = bucket.monthly
                        ? bucket.start.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault()))
                        : FriendlyDates.day(AnalyticsActivity.this, bucket.start);
                b.trendCaption.setText(when + " · " + Money.format(bucket.total));
                b.trendCaption.setTextColor(onSurface);
            }

            @Override
            public void onNothingSelected() {
                b.trendCaption.setText(R.string.analytics_trend_hint);
                b.trendCaption.setTextColor(onSurfaceVariant);
            }
        });
    }

    private void renderTrend(Report r) {
        List<BarEntry> entries = new ArrayList<>();
        for (int i = 0; i < r.trend.size(); i++) {
            Report.Bucket bk = r.trend.get(i);
            entries.add(new BarEntry(i, bk.total, bk));
        }
        BarDataSet set = new BarDataSet(entries, "");
        set.setColor(primary);
        set.setDrawValues(false);
        set.setHighLightColor(onSurface);
        set.setHighLightAlpha(40);
        BarData data = new BarData(set);
        data.setBarWidth(r.trend.size() > 20 ? 0.7f : 0.55f);

        final List<Report.Bucket> buckets = r.trend;
        XAxis x = b.trend.getXAxis();
        x.setLabelCount(Math.min(buckets.size(), buckets.size() > 12 ? 6 : buckets.size()), false);
        x.setValueFormatter(new ValueFormatter() {
            @Override
            public String getFormattedValue(float value) {
                int i = Math.round(value);
                if (i < 0 || i >= buckets.size()) return "";
                Report.Bucket bk = buckets.get(i);
                return bk.monthly ? bk.start.getMonth().getDisplayName(TextStyle.SHORT, Locale.getDefault())
                        : String.valueOf(bk.start.getDayOfMonth());
            }
        });
        b.trend.setData(data);
        b.trend.highlightValues(null);
        b.trendCaption.setText(R.string.analytics_trend_hint);
        b.trendCaption.setTextColor(onSurfaceVariant);
        b.trend.animateY(400);
    }

    private void renderTop(Report r) {
        b.topList.removeAllViews();
        for (Expense e : r.top) {
            View row = getLayoutInflater().inflate(R.layout.item_analytics_line, b.topList, false);
            ImageView icon = row.findViewById(R.id.icon);
            icon.setImageResource(e.category.icon);
            icon.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, e.category.color)));
            ((TextView) row.findViewById(R.id.primary)).setText(e.name.trim().isEmpty() ? getString(e.category.label) : e.name);
            String cat = e.hasCustomCategory() ? e.categoryRaw : getString(e.category.label);
            ((TextView) row.findViewById(R.id.secondary)).setText(FriendlyDates.day(this, e.date) + " · " + cat);
            ((TextView) row.findViewById(R.id.value)).setText(Money.format(e.amount));
            b.topList.addView(row);
        }
    }

    private void renderInsights(Report r) {
        List<String> lines = new ArrayList<>();
        if (!r.byCategoryRanked.isEmpty() && r.byCategoryRanked.size() > 1) {
            Report.CategoryShare top = r.byCategoryRanked.get(0);
            lines.add(getString(R.string.insight_top_category, getString(top.category.label), Math.round(top.share * 100)));
        }
        if (r.busiestWeekday != null) {
            lines.add(getString(R.string.insight_busiest_day,
                    r.busiestWeekday.getDisplayName(TextStyle.FULL, Locale.getDefault())));
        }
        long bigShare = r.total > 0 && r.biggest != null ? Math.round(r.biggest.amount * 100.0 / r.total) : 0;
        long topShare = r.byCategoryRanked.isEmpty() ? -1 : Math.round(r.byCategoryRanked.get(0).share * 100);
        if (r.biggest != null && r.count > 1 && bigShare != topShare) { // avoid repeating the category insight
            String name = r.biggest.name.trim().isEmpty() ? getString(r.biggest.category.label) : r.biggest.name;
            lines.add(getString(R.string.insight_big_expense, name, Math.round(r.biggest.amount * 100.0 / r.total)));
        }
        if (r.noSpendDays > 0) lines.add(getString(R.string.insight_no_spend_days, r.noSpendDays));

        b.insightsCard.setVisibility(lines.isEmpty() ? View.GONE : View.VISIBLE);
        b.insightsList.removeAllViews();
        for (String text : lines) {
            View row = getLayoutInflater().inflate(R.layout.item_analytics_line, b.insightsList, false);
            ImageView icon = row.findViewById(R.id.icon);
            icon.setImageResource(R.drawable.ic_insight);
            icon.setImageTintList(ColorStateList.valueOf(primary));
            TextView primaryText = row.findViewById(R.id.primary);
            primaryText.setText(text);
            primaryText.setTypeface(Typeface.DEFAULT);
            row.findViewById(R.id.secondary).setVisibility(View.GONE);
            row.findViewById(R.id.value).setVisibility(View.GONE);
            b.insightsList.addView(row);
        }
    }
}
