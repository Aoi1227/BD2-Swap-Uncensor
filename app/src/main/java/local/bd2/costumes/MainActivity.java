package local.bd2.costumes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.json.JSONArray;

public final class MainActivity extends Activity {
    private static final int INK = 0xfff0f5ef;
    private static final int MUTED = 0xffb3c3bc;
    private static final int ACCENT = 0xff9af1d0;
    private static final int SURFACE = 0xff172721;
    private static final int BACKGROUND = 0xff101b17;
    private static final String[] SECTIONS = {"skin", "skill", "lobby"};
    private static final String[] TAB_NAMES = {"皮肤替换", "技能动画替换", "大厅 CG 替换"};
    private final List<CheckBox> checks = new ArrayList<>();
    private final List<LinearLayout> cards = new ArrayList<>();
    private final List<TextView> badges = new ArrayList<>();
    private final List<List<Spinner>> cgSelectors = new ArrayList<>();
    private final List<CheckBox> variantChecks = new ArrayList<>();
    private final List<SkinVariant> variants = new ArrayList<>();
    private final List<View> controls = new ArrayList<>();
    private final List<Button> tabs = new ArrayList<>();
    private CatalogPatch patch, legacy;
    private PhoneCatalog phone;
    private ShizukuLink link;
    private TextView status, sectionTitle, selectionCount, empty;
    private LinearLayout checklist, variantList;
    private ScrollView scroll;
    private EditText search;
    private Button restore, restoreAll, readStatus, applyButton, cancelButton;
    private Button variantToggle;
    private int category;
    private boolean variantTab;
    private boolean running;
    private boolean catalogRead, variantsRead;
    private boolean legacyLoaded;
    private UpdateCheck updates;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(10), dp(16), dp(8));
        page.setBackgroundColor(BACKGROUND);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        page.setFocusableInTouchMode(true);
        getWindow().setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        setContentView(page);

        updates = new UpdateCheck(this);
        LinearLayout masthead = row();
        TextView heading = label(getApplicationInfo().loadLabel(getPackageManager()).toString(), 21);
        heading.setTypeface(null, Typeface.BOLD);
        masthead.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        Button project = button("项目与更新", this::projectInfo);
        masthead.addView(project, new LinearLayout.LayoutParams(-2, -2));
        page.addView(masthead);
        TextView author = label(ShareWatermark.SHARING + " · " + ShareWatermark.AUTHOR, 13);
        author.setTextColor(ACCENT);
        author.setPadding(0, 0, 0, dp(10));
        page.addView(author);
        LinearLayout device = vertical();
        device.setPadding(dp(12), dp(6), dp(12), dp(8));
        device.setBackground(shape(SURFACE, 14));
        readStatus = button("读取手机状态", () -> work("正在检查游戏文件…", variantTab ? this::showVariants : this::showState));
        style(readStatus, true);
        device.addView(readStatus, new LinearLayout.LayoutParams(-1, -2));
        status = label("请先启动 Shizuku，再读取手机状态。", 13);
        status.setTextColor(MUTED);
        status.setPadding(0, dp(6), 0, 0);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        device.addView(status);
        page.addView(device);
        readStatus.setEnabled(false);
        try {
            patch = new CatalogPatch(readAsset("groups.json"));
            legacy = new CatalogPatch(readAsset("legacy-groups.json"));
            try {
                JSONArray list = new JSONArray(readAsset("variants.json"));
                for (int i = 0; i < list.length(); i++) variants.add(new SkinVariant(list.getJSONObject(i)));
                SkinVariant.sortByCharacter(variants);
            } catch (java.io.FileNotFoundException absent) {
                // The source edition can be built with the catalog tools alone.
            }
            link = new ShizukuLink(this);
            phone = new PhoneCatalog(getFilesDir(), link);
        } catch (Exception failure) {
            status.setText("读取补丁失败：" + failure.getMessage());
            return;
        }

        LinearLayout switcher = row();
        switcher.setPadding(0, dp(8), 0, dp(4));
        for (int i = 0; i < SECTIONS.length; i++) {
            int tab = i;
            Button item = button(TAB_NAMES[i], () -> showTab(tab, false));
            tabs.add(item);
            switcher.addView(item);
        }
        page.addView(switcher);

        LinearLayout filter = row();
        sectionTitle = label("", 16);
        sectionTitle.setTypeface(null, Typeface.BOLD);
        filter.addView(sectionTitle, new LinearLayout.LayoutParams(0, -2, 1));
        variantToggle = button("", () -> showTab(0, !variantTab));
        filter.addView(variantToggle, new LinearLayout.LayoutParams(-2, -2));
        page.addView(filter);
        search = new EditText(this);
        search.setSingleLine();
        search.setTextSize(14);
        search.setTextColor(INK);
        search.setHintTextColor(MUTED);
        search.setHint("搜索角色或服装");
        search.setContentDescription("搜索角色或服装");
        search.setBackground(shape(SURFACE, 8));
        search.setPadding(dp(12), 0, dp(12), 0);
        search.setMinimumHeight(dp(48));
        page.addView(search, new LinearLayout.LayoutParams(-1, -2));
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { filterRows(); }
            @Override public void afterTextChanged(android.text.Editable s) {}
        });
        LinearLayout filters = row();
        selectionCount = label("", 13);
        selectionCount.setTextColor(MUTED);
        filters.addView(selectionCount, new LinearLayout.LayoutParams(0, -2, 1));
        filters.addView(button("全选可见", () -> select(true)), new LinearLayout.LayoutParams(-2, -2));
        filters.addView(button("清空选择", () -> select(false)), new LinearLayout.LayoutParams(-2, -2));
        page.addView(filters);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout lists = vertical();
        checklist = vertical();
        for (CatalogPatch.Group group : patch.groups) {
            LinearLayout card = vertical();
            card.setPadding(dp(8), 0, dp(8), dp(8));
            card.setBackground(shape(0xe5192b24, 12));
            LinearLayout main = row();
            CheckBox item = checkbox(group.character);
            item.setContentDescription(group.character + "，" + group.base + "和" + group.costume);
            item.setTypeface(null, Typeface.BOLD);
            checks.add(item);
            main.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
            TextView badge = label("", 12);
            badge.setTextColor(ACCENT);
            main.addView(badge, new LinearLayout.LayoutParams(-2, -2));
            badges.add(badge);
            card.addView(main);
            TextView pairing = label(group.base + "  ↔  " + group.costume, 14);
            pairing.setPadding(dp(36), 0, 0, dp(3));
            card.addView(pairing);
            List<Spinner> selectors = new ArrayList<>();
            if (!group.inlets.isEmpty()) {
                LinearLayout choices = vertical();
                for (CatalogPatch.CgInlet inlet : group.inlets) selectors.add(addCgSelector(choices, inlet));
                choices.setVisibility(View.GONE);
                card.addView(choices);
                item.setOnCheckedChangeListener((button, checked) -> {
                    choices.setVisibility(checked ? View.VISIBLE : View.GONE);
                    countSelection();
                });
            }
            cgSelectors.add(selectors);
            cards.add(card);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(6);
            checklist.addView(card, lp);
        }
        variantList = vertical();
        for (SkinVariant variant : variants) {
            CheckBox box = checkbox(variant.display());
            variantChecks.add(box);
            variantList.addView(box);
        }
        lists.addView(checklist);
        lists.addView(variantList);
        empty = label("找不到符合条件的角色或服装。", 15);
        empty.setPadding(dp(10), dp(16), dp(10), 0);
        lists.addView(empty);
        scroll.addView(lists);
        FrameLayout listArea = new FrameLayout(this);
        listArea.setBackground(new ShareWatermark(getResources().getDisplayMetrics().density));
        listArea.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        page.addView(listArea, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout actions = row();
        applyButton = button("应用所选", () -> change(true));
        cancelButton = button("取消所选对调", () -> change(false));
        actions.addView(applyButton);
        actions.addView(cancelButton);
        page.addView(actions);
        LinearLayout recovery = row();
        restore = button("撤销上次索引写入", () -> work("正在检查备份并恢复…", this::restore));
        recovery.addView(restore);
        restoreAll = button("一键恢复游戏资源", () -> work("正在恢复本工具管理的游戏资源…", this::restoreAll));
        recovery.addView(restoreAll);
        page.addView(recovery);
        showTab(0, false);
        if (state == null) showStartupNotice();
    }

    private void showStartupNotice() {
        new AlertDialog.Builder(this)
                .setTitle("封号风险与免费分享")
                .setMessage("修改游戏客户端资源可能违反游戏服务条款，游戏方可能限制登录或封停账号。请自行决定是否使用。\n\n"
                        + "本工具免费分享，请勿花钱购买。\n" + ShareWatermark.AUTHOR)
                .setPositiveButton("我已了解", (dialog, which) -> updates.check(false))
                .show();
    }

    private CheckBox checkbox(String title) {
        CheckBox item = new CheckBox(this);
        item.setText(title);
        item.setTextSize(15);
        item.setMinHeight(dp(48));
        item.setTextColor(INK);
        item.setButtonTintList(ColorStateList.valueOf(ACCENT));
        item.setOnCheckedChangeListener((button, checked) -> countSelection());
        controls.add(item);
        return item;
    }

    private Spinner addCgSelector(LinearLayout card, CatalogPatch.CgInlet inlet) {
        LinearLayout field = row();
        field.setPadding(dp(32), 0, dp(4), 0);
        field.addView(label(inlet.label, 13), new LinearLayout.LayoutParams(0, -2, 1));
        Spinner selector = new Spinner(this, Spinner.MODE_DROPDOWN);
        String[] stages = new String[inlet.options];
        for (int i = 0; i < stages.length; i++) stages[i] = "第 " + inlet.stages[i] + " 段";
        ArrayAdapter<String> choices = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, stages);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selector.setAdapter(choices);
        selector.setSelection(inlet.defaultChoice);
        selector.setContentDescription(inlet.label);
        selector.setMinimumHeight(dp(48));
        controls.add(selector);
        field.addView(selector, new LinearLayout.LayoutParams(-2, -2));
        card.addView(field);
        return selector;
    }

    private void showTab(int tab, boolean settings) {
        category = tab;
        variantTab = settings;
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).setSelected(i == tab);
            style(tabs.get(i), i == tab);
        }
        sectionTitle.setText(settings ? "皮肤反和谐" : "服装配对");
        variantToggle.setText(settings ? "返回服装配对" : "皮肤反和谐");
        variantToggle.setVisibility(tab == 0 && !variants.isEmpty() ? View.VISIBLE : View.GONE);
        checklist.setVisibility(settings ? View.GONE : View.VISIBLE);
        variantList.setVisibility(settings ? View.VISIBLE : View.GONE);
        restore.setVisibility(settings ? View.GONE : View.VISIBLE);
        applyButton.setText(settings ? "安装所选差分" : "应用所选");
        style(applyButton, true);
        cancelButton.setText(settings ? "恢复所选资源" : "恢复所选");
        boolean read = settings ? variantsRead : catalogRead;
        status.setText(read ? (legacyLoaded && !settings ? "已读取旧版对调，写入时可迁移。" : "已读取设备。写入前请关闭游戏。")
                : "请先点击「读取手机状态」。");
        filterRows();
        scroll.scrollTo(0, 0);
        updateControls();
    }

    private void filterRows() {
        String query = search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int visible = 0;
        for (int i = 0; i < cards.size(); i++) {
            CatalogPatch.Group group = patch.groups.get(i);
            boolean show = !variantTab && group.category.equals(SECTIONS[category])
                    && (group.character + " " + group.base + " " + group.costume + " " + group.aliases)
                            .toLowerCase(Locale.ROOT).contains(query);
            cards.get(i).setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) visible++;
        }
        for (int i = 0; i < variants.size(); i++) {
            boolean show = variantTab && variants.get(i).display().toLowerCase(Locale.ROOT).contains(query);
            variantChecks.get(i).setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) visible++;
        }
        empty.setVisibility(visible == 0 ? View.VISIBLE : View.GONE);
        countSelection();
    }

    private void countSelection() {
        if (selectionCount == null || applyButton == null) return;
        int total = 0;
        for (int i = 0; i < checks.size(); i++) {
            if (!variantTab && inCategory(i) && checks.get(i).isChecked()) total++;
        }
        if (variantTab) for (CheckBox box : variantChecks) if (box.isChecked()) total++;
        selectionCount.setText("已选 " + total + " 项");
        boolean ready = !running && total > 0 && (variantTab ? variantsRead : catalogRead);
        applyButton.setEnabled(ready);
        cancelButton.setEnabled(ready);
    }

    private boolean inCategory(int index) { return patch.groups.get(index).category.equals(SECTIONS[category]); }

    private void updateControls() {
        for (View view : controls) view.setEnabled(!running);
        countSelection();
        restore.setEnabled(!running && catalogRead);
        restoreAll.setEnabled(!running && (catalogRead || variantsRead));
    }

    private void select(boolean selected) {
        if (variantTab) {
            for (CheckBox box : variantChecks) if (!selected || box.getVisibility() == View.VISIBLE) box.setChecked(selected);
            return;
        }
        for (int i = 0; i < checks.size(); i++) {
            if (inCategory(i) && (!selected || cards.get(i).getVisibility() == View.VISIBLE)) checks.get(i).setChecked(selected);
        }
    }

    private void change(boolean swap) {
        if (variantTab) { changeVariants(swap); return; }
        if (legacyLoaded) {
            new AlertDialog.Builder(this).setTitle("迁移旧版对调")
                    .setMessage("旧版启用的服装会转为对应的三类替换。大厅 CG 会采用新配对的默认段落，本次选择会同时生效。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("迁移并继续", (dialog, which) -> changeCatalog(swap, true)).show();
            return;
        }
        changeCatalog(swap, false);
    }

    private void changeCatalog(boolean swap, boolean allowMigration) {
        boolean[] selected = new boolean[checks.size()];
        int count = 0;
        for (int i = 0; i < checks.size(); i++) {
            selected[i] = inCategory(i) && checks.get(i).isChecked();
            if (selected[i]) count++;
        }
        if (count == 0) { status.setText("请先勾选至少一组服装。"); return; }
        int[][] wanted = new int[checks.size()][];
        for (int i = 0; i < wanted.length; i++) {
            List<Spinner> selectors = cgSelectors.get(i);
            wanted[i] = new int[selectors.size()];
            for (int j = 0; j < selectors.size(); j++) wanted[i][j] = selectors.get(j).getSelectedItemPosition();
        }
        work("正在读取索引…", () -> {
            phone.read();
            byte[] catalog = Files.readAllBytes(phone.current.toPath());
            String from = CatalogPatch.hash(catalog);
            boolean[] installed;
            boolean migrated = false;
            try { installed = patch.inspect(catalog); }
            catch (java.io.IOException incompatible) {
                boolean[] previous = legacy.inspect(catalog);
                if (!allowMigration) throw new java.io.IOException("检测到旧版对调，请重新读取手机状态后确认迁移。");
                installed = migrate(catalog, previous);
                migrated = true;
            }
            int changed = 0;
            for (int i = 0; i < selected.length; i++) {
                if (!selected[i]) continue;
                boolean changeSegment = swap && !Arrays.equals(wanted[i], patch.cgChoices(catalog, i));
                if (installed[i] == swap && !changeSegment) continue;
                patch.setGroup(catalog, i, swap, wanted[i]);
                changed++;
            }
            if (changed == 0 && !migrated) { updateLabels(installed, catalog, false); return "所选资源已经是目标状态。"; }
            boolean[] result = patch.inspect(catalog);
            Files.write(phone.next.toPath(), catalog);
            phone.apply(from, CatalogPatch.hash(catalog));
            legacyLoaded = false;
            updateLabels(result, catalog, migrated);
            return (migrated ? "旧版对调已迁移。" : "") + (swap ? "已替换 " : "已恢复 ") + changed + " 项，校验通过。";
        });
    }

    private boolean[] migrate(byte[] catalog, boolean[] previous) throws Exception {
        Set<String> active = new HashSet<>();
        for (int i = 0; i < previous.length; i++) {
            if (!previous[i]) continue;
            active.add(legacy.groups.get(i).id);
            legacy.setGroup(catalog, i, false);
        }
        patch.inspect(catalog);
        for (int i = 0; i < patch.groups.size(); i++) {
            if (active.contains(patch.groups.get(i).id)) patch.setGroup(catalog, i, true);
        }
        return patch.inspect(catalog);
    }

    private String showVariants() {
        int installed = 0, unknown = 0, readable = 0;
        for (int i = 0; i < variants.size(); i++) {
            SkinVariant row = variants.get(i);
            try {
                phone.read(row.path);
                readable++;
                String current = PhoneCatalog.hash(phone.current);
                if (current.equals(row.after)) { installed++; variantStatus(i, "已安装"); }
                else if (row.previous.containsKey(current)) variantStatus(i, "已装旧差分，可升级");
                else if (current.equals(row.before)) variantStatus(i, "可安装");
                else if (isOfficial(row)) variantStatus(i, "官方原版，差分待适配");
                else { unknown++; variantStatus(i, "版本不符"); }
            } catch (Exception error) { unknown++; variantStatus(i, "读取失败"); }
        }
        variantsRead = readable != 0;
        return "已安装 " + installed + " / " + variants.size() + " 项。"
                + (unknown == 0 ? "" : " 有 " + unknown + " 项资源不可用或版本不符。");
    }

    private void changeVariants(boolean install) {
        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < variantChecks.size(); i++) if (variantChecks.get(i).isChecked()) selected.add(i);
        if (selected.isEmpty()) { status.setText("请先勾选至少一个资源项。"); return; }
        work(install ? "正在核验并安装所选差分…" : "正在核验并恢复所选资源…", () -> {
            VariantResult result = processVariants(selected, install, false);
            return "成功 " + result.changed + " 项，已有 " + result.already + " 项处于目标状态，跳过或失败 " + result.problems.size() + " 项。";
        });
    }

    private static final class VariantResult {
        int changed, already;
        final List<String> problems = new ArrayList<>();
    }

    private VariantResult processVariants(List<Integer> selected, boolean install, boolean officialOnly) {
        VariantResult result = new VariantResult();
        for (int index : selected) {
            SkinVariant row = variants.get(index);
            try {
                phone.read(row.path);
                if (!row.pristine && officialOnly) {
                    if (!isOfficial(row)) throw new IllegalStateException("缺少官方底包，已跳过");
                    result.already++;
                    variantStatus(index, "已是官方原版");
                    continue;
                }
                String from = PhoneCatalog.hash(phone.current);
                String expected = install ? row.before : row.after;
                String target = install ? row.after : row.before;
                String mark = install ? "已安装" : "已恢复";
                if (from.equals(target)) { result.already++; variantStatus(index, mark); continue; }
                String previous = row.previous.get(from);
                if (previous != null && install) {
                    File baseline = File.createTempFile("bd2-base-", ".tmp", getCacheDir());
                    try {
                        applyDelta(previous, phone.current, baseline);
                        if (!PhoneCatalog.hash(baseline).equals(row.before)) throw new IllegalStateException("升级前的底包校验失败");
                        applyDelta(row.apply, baseline, phone.next);
                    } finally { baseline.delete(); }
                } else if (previous != null) {
                    applyDelta(previous, phone.current, phone.next);
                } else {
                    if (!from.equals(expected)) throw new IllegalStateException("资源版本不符，已跳过");
                    applyDelta(install ? row.apply : row.restore, phone.current, phone.next);
                }
                if (!PhoneCatalog.hash(phone.next).equals(target)) throw new IllegalStateException("成品校验失败");
                phone.replaceBundle(row.path, from, target);
                result.changed++;
                variantStatus(index, mark);
            } catch (Exception failure) {
                String detail = failure.getMessage();
                variantStatus(index, detail == null ? "操作失败" : detail);
                result.problems.add(row.label);
            } finally {
                phone.current.delete();
                phone.next.delete();
            }
        }
        return result;
    }

    private boolean isOfficial(SkinVariant row) throws Exception {
        return !row.officialMd5.isEmpty() && PhoneCatalog.md5(phone.current).equalsIgnoreCase(row.officialMd5);
    }

    private void applyDelta(String asset, File input, File output) throws Exception {
        try (InputStream data = getAssets().open("variants/" + asset)) {
            BundleDelta.apply(data, input, output);
        }
    }

    private String restoreAll() {
        String catalogResult;
        try {
            phone.read();
            byte[] catalog = Files.readAllBytes(phone.current.toPath());
            CatalogPatch source = patch;
            boolean[] installed;
            try { installed = source.inspect(catalog); }
            catch (java.io.IOException incompatible) {
                source = legacy;
                installed = source.inspect(catalog);
            }
            String from = CatalogPatch.hash(catalog);
            int restored = 0;
            for (int i = 0; i < installed.length; i++) {
                if (installed[i]) { source.setGroup(catalog, i, false); restored++; }
            }
            boolean[] result = patch.inspect(catalog);
            if (restored != 0) {
                Files.write(phone.next.toPath(), catalog);
                phone.apply(from, CatalogPatch.hash(catalog));
            }
            catalogRead = true;
            legacyLoaded = false;
            updateLabels(result, catalog, true);
            catalogResult = "已恢复 " + restored + " 项索引替换";
        } catch (Exception failure) {
            catalogResult = "服装索引未恢复：" + failure.getMessage();
        }
        if (variants.isEmpty()) return catalogResult + "。";
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < variants.size(); i++) all.add(i);
        VariantResult result = processVariants(all, false, true);
        String summary = catalogResult + "。皮肤差分恢复 " + result.changed + " 项，已是原版 " + result.already + " 项。";
        if (!result.problems.isEmpty()) {
            runOnUiThread(() -> new android.app.AlertDialog.Builder(this).setTitle("未恢复的皮肤资源")
                    .setMessage(String.join("\n", result.problems)).setPositiveButton("知道了", null).show());
            summary += " 另有 " + result.problems.size() + " 项未恢复。";
        }
        return summary;
    }

    private void variantStatus(int index, String detail) {
        runOnUiThread(() -> variantChecks.get(index).setText(variants.get(index).display() + "  ·  " + detail));
    }

    private String showState() throws Exception {
        catalogRead = false;
        legacyLoaded = false;
        phone.read();
        byte[] catalog = Files.readAllBytes(phone.current.toPath());
        boolean[] installed;
        try { installed = patch.inspect(catalog); }
        catch (java.io.IOException incompatible) {
            boolean[] previous = legacy.inspect(catalog);
            installed = migrate(catalog, previous);
            legacyLoaded = true;
        }
        catalogRead = true;
        updateLabels(installed, catalog, true);
        int count = 0;
        for (boolean active : installed) if (active) count++;
        return legacyLoaded ? "检测到旧版对调。应用时可以迁移，也可以一键恢复。"
                : "资源索引版本匹配。已替换 " + count + " / " + installed.length + " 项，可继续选择。";
    }

    private String restore() throws Exception {
        phone.read();
        boolean restored = phone.restore();
        showState();
        if (legacyLoaded) return "已恢复到上一次写入前的旧版对调状态。";
        return restored ? "已恢复到上一次写入前的状态，手机文件校验通过。" : "索引已经处于备份状态。";
    }

    private void updateLabels(boolean[] state, byte[] catalog, boolean syncChoice) {
        int[][] cg = new int[state.length][];
        for (int i = 0; i < state.length; i++) cg[i] = patch.cgChoices(catalog, i);
        boolean old = legacyLoaded;
        runOnUiThread(() -> {
            for (int i = 0; i < state.length; i++) {
                badges.get(i).setText(state[i] ? (old ? "旧版待迁移" : "已替换") : "");
                if (syncChoice) for (int j = 0; j < cg[i].length; j++) cgSelectors.get(i).get(j).setSelection(cg[i][j]);
            }
        });
    }

    private void work(String message, Operation operation) {
        if (running) return;
        try {
            String authorization = ShizukuLink.authorizationMessage();
            if (authorization != null) { status.setText(authorization); return; }
        } catch (RuntimeException stopped) {
            status.setText("Shizuku 未连接，请启动服务后重试。");
            return;
        }
        running = true;
        status.setText(message);
        updateControls();
        new Thread(() -> {
            String result;
            try { result = operation.run(); }
            catch (Exception failure) { result = failure.getMessage(); }
            finally {
                // Each successful write has its own verified backup.
                phone.current.delete();
                phone.next.delete();
                link.close();
            }
            String text = result;
            runOnUiThread(() -> {
                running = false;
                status.setText(text == null ? "操作失败。请检查设备权限。" : text);
                updateControls();
            });
        }, "bd2-catalog").start();
    }

    private String readAsset(String name) throws Exception {
        try (InputStream input = getAssets().open(name)) {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] bytes = new byte[8192];
            for (int read; (read = input.read(bytes)) >= 0;) output.write(bytes, 0, read);
            return new String(output.toByteArray(), StandardCharsets.UTF_8);
        }
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    private LinearLayout vertical() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private Button button(String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setMinHeight(dp(48));
        button.setMinimumHeight(dp(48));
        button.setMinWidth(0);
        button.setMinimumWidth(0);
        button.setPadding(dp(7), 0, dp(7), 0);
        button.setStateListAnimator(null);
        button.setOnClickListener(view -> action.run());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(dp(2), 0, dp(2), 0);
        button.setLayoutParams(lp);
        style(button, false);
        controls.add(button);
        return button;
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private void style(Button button, boolean primary) {
        int[][] states = {{-android.R.attr.state_enabled}, {}};
        button.setTextColor(new ColorStateList(states, new int[]{0xff8b9e95, primary ? BACKGROUND : INK}));
        GradientDrawable fill = shape(primary ? ACCENT : 0xff23372f, 9);
        fill.setColor(new ColorStateList(states, new int[]{0xff24332d, primary ? ACCENT : 0xff23372f}));
        RippleDrawable feedback = new RippleDrawable(ColorStateList.valueOf(primary ? 0x280a2519 : 0x329af1d0), fill, null);
        button.setBackground(feedback);
    }

    private void projectInfo() {
        new AlertDialog.Builder(this).setTitle(getApplicationInfo().loadLabel(getPackageManager()) + " " + updates.currentVersion())
                .setMessage(ShareWatermark.SHARING + "，请勿花钱购买。\n" + ShareWatermark.AUTHOR)
                .setPositiveButton("检查更新", (dialog, which) -> updates.check(true))
                .setNeutralButton("打开 GitHub", (dialog, which) -> {
                    try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(UpdateCheck.PROJECT))); }
                    catch (android.content.ActivityNotFoundException missing) {
                        status.setText("没有可打开项目链接的浏览器。");
                    }
                })
                .setNegativeButton("关闭", null).show();
    }

    private TextView label(String text, int size) {
        TextView value = new TextView(this);
        value.setText(text);
        value.setTextSize(size);
        value.setTextColor(INK);
        return value;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private interface Operation { String run() throws Exception; }
}
