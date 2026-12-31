package local.bd2.costumes;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final int INK = 0xff20243a;
    private static final int MUTED = 0xff566078;
    private static final int ACCENT = 0xff59458e;
    private static final int SURFACE = 0xf5ffffff;
    private static final int LAVENDER = 0xffeee8f9;
    private static final int TEAL = 0xffdef1f4;
    private static final String[] SECTIONS = {"skin", "skill", "lobby"};
    private final List<CheckBox> checks = new ArrayList<>();
    private final List<LinearLayout> cards = new ArrayList<>();
    private final List<TextView> badges = new ArrayList<>();
    private final List<List<Spinner>> cgSelectors = new ArrayList<>();
    private final List<CheckBox> variantChecks = new ArrayList<>();
    private final List<SkinVariant> variants = new ArrayList<>();
    private final List<View> controls = new ArrayList<>();
    private final List<Button> tabs = new ArrayList<>();
    private CatalogPatch patch;
    private CatalogMigration migration;
    private PhoneCatalog phone;
    private ShizukuLink link;
    private TextView status, deviceTitle, listTitle, listStatus, selectionCount;
    private View statusDot, mastheadIcon;
    private ReadProgressRing readRing;
    private Button updateButton;
    private ScrollView homeScroll;
    private LinearLayout listPage;
    private Button backButton;
    private LinearLayout checklist, variantList, subTabs, selectionBar, actions;
    private ScrollView scroll;
    private Button restore, restoreAll, readStatus, applyButton, cancelButton;
    private ModeTile swapMode, variantMode;
    private Button errorLog, chooseDirectory;
    private Button languageButton;
    private int category = -1;
    private int availableGroups;
    private boolean variantTab;
    private boolean running;
    private boolean catalogRead, variantsRead;
    private boolean catalogMismatch;
    private final Map<String, VariantState> variantStates = new java.util.HashMap<>();
    private TextView progressLabel;
    private Dialog progressDialog;
    private android.widget.ProgressBar progressBar;
    private Button manageBackups;
    private static final Object FILE_LOCK = new Object();
    private boolean deviceRead, noticeAccepted, readAttempted, readIssue;
    private boolean legacyLoaded;
    private UpdateCheck updates;
    private ResourceStore resources;
    private int loadedRevision;
    private boolean checkingResources, showCheckResult;
    private DiagnosticLog diagnostics;
    private UiLanguage language;
    private JSONObject englishGroups, englishVariants;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = vertical();
        page.setPadding(dp(18), dp(6), dp(18), dp(7));
        page.setBackground(new AppBackdrop());
        setContentView(page);

        language = new UiLanguage(this);
        updates = new UpdateCheck(this, language);
        diagnostics = new DiagnosticLog(getFilesDir(), diagnosticEnvironment());
        readAttempted = state != null && state.getBoolean("readAttempted");
        readIssue = state != null && state.getBoolean("readIssue");

        LinearLayout masthead = row();
        backButton = iconButton(R.drawable.ic_back, t("返回首页", "Back to Home"), this::goHome);
        backButton.setVisibility(View.GONE);
        addRowItem(masthead, backButton, dp(44), dp(44), 0, 8);
        ImageView appIcon = new ImageView(this);
        mastheadIcon = appIcon;
        appIcon.setImageResource(R.drawable.ic_launcher);
        appIcon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        appIcon.setBackground(shape(0xffebe1f2, 10));
        appIcon.setClipToOutline(true);
        addRowItem(masthead, appIcon, dp(34), dp(34), 0, 8);
        TextView heading = label(getApplicationInfo().loadLabel(getPackageManager()).toString(), 14);
        heading.setTypeface(null, Typeface.BOLD);
        masthead.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        Button project = headerButton(t("更新", "Update"), this::projectInfo);
        updateButton = project;
        controls.add(project);
        project.setEnabled(false);
        addRowItem(masthead, project, -2, -2, 4, 0);
        languageButton = languageSwitcher(() -> {});
        addRowItem(masthead, languageButton, -2, -2, 4, 0);
        addBlock(page, masthead, 0, 9);

        homeScroll = new ScrollView(this);
        homeScroll.setFillViewport(true);
        homeScroll.setVerticalScrollBarEnabled(false);
        LinearLayout home = vertical();
        home.setPadding(0, dp(1), 0, dp(8));
        homeScroll.addView(home, new ScrollView.LayoutParams(-1, -2));
        page.addView(homeScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        LinearLayout device = vertical();
        device.setGravity(Gravity.CENTER_HORIZONTAL);
        device.setPadding(dp(16), dp(15), dp(16), dp(13));
        device.setBackground(panel(SURFACE, 24));
        device.setElevation(dp(2));
        LinearLayout.LayoutParams orbSize = new LinearLayout.LayoutParams(dp(96), dp(96));
        orbSize.bottomMargin = dp(6);
        device.addView(deviceOrb(), orbSize);
        deviceTitle = title(t("等待读取", "Ready to Check"), 20);
        deviceTitle.setGravity(Gravity.CENTER);
        deviceTitle.setMinHeight(deviceTitle.getLineHeight());
        addBlock(device, deviceTitle, 0, 0);
        status = label(t("请先启动 Shizuku，再读取手机状态。", "Start Shizuku, then read your phone status."), 12);
        status.setTextColor(MUTED);
        status.setGravity(Gravity.CENTER);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addBlock(device, status, 4, 11);
        readStatus = actionButton(t("读取手机状态", "Read Phone Status"), this::readDevice);
        style(readStatus, true);
        setButtonIcon(readStatus, R.drawable.ic_read, 17);
        addBlock(device, readStatus, 0, 0);
        addBlock(home, device, 0, 0);

        addBlock(home, title(t("资源工具", "Resource Tools"), 14), 14, 7);
        LinearLayout modes = row();
        swapMode = new ModeTile(t("皮肤替换", "Costume Swap"),
                R.drawable.ic_swap, TEAL, this::openSwap);
        variantMode = new ModeTile(t("皮肤反和谐", "Uncensor"),
                R.drawable.ic_layers, LAVENDER, this::openVariants);
        LinearLayout.LayoutParams firstTile = new LinearLayout.LayoutParams(0, -1, 1);
        firstTile.setMarginEnd(dp(8));
        modes.addView(swapMode, firstTile);
        modes.addView(variantMode, new LinearLayout.LayoutParams(0, -1, 1));
        addBlock(home, modes, 0, 9);

        LinearLayout utilities = vertical();
        utilities.setPadding(dp(8), dp(3), dp(8), dp(3));
        utilities.setBackground(panel(SURFACE, 20));
        chooseDirectory = utility(t("选择游戏目录", "Choose Game Folder"), R.drawable.ic_folder, this::browseGameDirectories);
        addBlock(utilities, chooseDirectory, 0, 0);
        errorLog = utility(t("报错日志", "Error Log"), R.drawable.ic_log, this::showErrorLog);
        addBlock(utilities, errorLog, 0, 0);
        manageBackups = utility(t("备份管理", "Manage Backups"), R.drawable.ic_folder, () -> scanBackups(null));
        manageBackups.setEnabled(false);
        addBlock(utilities, manageBackups, 0, 0);
        restoreAll = utility(t("一键恢复游戏资源", "Restore Game Resources"), R.drawable.ic_restore,
                () -> work("正在恢复本工具管理的游戏资源…", this::restoreAll));
        addBlock(utilities, restoreAll, 0, 0);
        addBlock(home, utilities, 0, 0);
        TextView sharingLabel = label(t("免费分享 · 请勿付费购买", "Free to share · Please do not pay"), 11);
        sharingLabel.setTextColor(MUTED);
        sharingLabel.setGravity(Gravity.CENTER);
        addBlock(home, sharingLabel, 11, 0);
        addBlock(home, authorNote(), 12, 0);

        chooseDirectory.setEnabled(false);
        restoreAll.setEnabled(false);
        updateLogButton();
        readStatus.setEnabled(false);
        try {
            resources = new ResourceStore(new File(getNoBackupFilesDir(), "resource-updates"),
                    name -> getAssets().open(name), getPackageManager().getPackageInfo(getPackageName(), 0).versionCode);
            loadedRevision = resources.revision();
            if (resources.recovered) Toast.makeText(this, t("资源校验失败，已回退到可用版本。",
                    "Resource check failed. A usable version has been restored."), Toast.LENGTH_LONG).show();
            JSONObject english = new JSONObject(readAsset("labels-en.json"));
            if (language.english) englishGroups = english.getJSONObject("groups");
            englishVariants = english.getJSONObject("variants");
            patch = new CatalogPatch(readAsset("groups.json"));
            CatalogPatch builtIn = loadedRevision == 0 ? patch :
                    new CatalogPatch(ResourceStore.text(getAssets().open("groups.json"), 2_000_000));
            migration = new CatalogMigration(patch, builtIn, new CatalogPatch(readAsset("groups-2.2.2.json")),
                    new CatalogPatch(readAsset("groups-2.0.15.json")),
                    new CatalogPatch(readAsset("groups-2.0.13.json")),
                    new CatalogPatch(readAsset("groups-2.0.2.json")),
                    new CatalogPatch(readAsset("legacy-groups.json")));
            try {
                JSONArray list = new JSONArray(readAsset("variants.json"));
                for (int i = 0; i < list.length(); i++) variants.add(new SkinVariant(list.getJSONObject(i)));
                if (language.english) variants.sort(Comparator.comparing(this::variantName, String.CASE_INSENSITIVE_ORDER));
                else SkinVariant.sortByCharacter(variants);
            } catch (java.io.FileNotFoundException absent) {
                // The source edition can be built with the catalog tools alone.
            }
            link = new ShizukuLink(this, diagnostics);
            String path = getPreferences(MODE_PRIVATE).getString("gameDirectory", GameDirectory.DEFAULT);
            phone = new PhoneCatalog(getFilesDir(), link, diagnostics, path);
        } catch (Exception failure) {
            readIssue = true;
            setStatus(t("读取补丁失败：", "Could not load patches: ") + language.error(failure.getMessage()));
            refreshDeviceTitle();
            diagnostics.start("初始化 App");
            diagnostics.failure("无法初始化资源规则", failure);
            diagnostics.finish();
            readAttempted = true;
            updateLogButton();
            showTroubleshooting();
            return;
        }

        listPage = vertical();
        listPage.setVisibility(View.GONE);
        page.addView(listPage, new LinearLayout.LayoutParams(-1, 0, 1));
        listTitle = title("", 28);
        addBlock(listPage, listTitle, 3, 1);
        listStatus = label(status.getText().toString(), 12);
        listStatus.setTextColor(MUTED);
        listStatus.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addBlock(listPage, listStatus, 2, 7);

        subTabs = row();
        subTabs.setPadding(dp(3), dp(3), dp(3), dp(3));
        subTabs.setBackground(panel(0xc9ffffff, 16));
        String[] tabNames = {t("皮肤替换", "Costume Swap"), t("技能动画替换", "Skill Animations"), t("大厅 CG 替换", "Lobby CG")};
        for (int i = 0; i < SECTIONS.length; i++) {
            int tab = i;
            Button item = button(tabNames[i], () -> showTab(tab, false));
            item.setTextSize(12);
            tabs.add(item);
            subTabs.addView(item);
        }
        addBlock(listPage, subTabs, 0, 1);

        selectionBar = row();
        selectionCount = label("", 13);
        selectionCount.setTextColor(MUTED);
        selectionBar.addView(selectionCount, new LinearLayout.LayoutParams(0, -2, 1));
        selectionBar.addView(button(t("全选", "Select All"), () -> select(true)), new LinearLayout.LayoutParams(-2, -2));
        selectionBar.addView(button(t("清空选择", "Clear"), () -> select(false)), new LinearLayout.LayoutParams(-2, -2));
        addBlock(listPage, selectionBar, 0, 3);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        scroll.setPadding(0, 0, 0, dp(3));
        LinearLayout lists = vertical();
        checklist = vertical();
        List<CostumeLabel> displayOrder = new ArrayList<>();
        for (CatalogPatch.Group group : patch.groups) {
            boolean lobby = "lobby".equals(group.category);
            CostumeLabel names = new CostumeLabel(cards.size(), group, englishGroups);
            displayOrder.add(names);
            String pairingText = lobby ? names.costume : names.original + "  ↔  " + names.costume;
            LinearLayout card = vertical();
            card.setPadding(dp(10), dp(3), dp(10), dp(9));
            card.setBackground(panel(SURFACE, 19));
            LinearLayout main = row();
            CheckBox item = checkbox(names.character);
            item.setContentDescription(names.character + ", " + pairingText);
            item.setTypeface(null, Typeface.BOLD);
            checks.add(item);
            main.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
            TextView badge = label("", 12);
            badge.setTextColor(ACCENT);
            main.addView(badge, new LinearLayout.LayoutParams(-2, -2));
            badges.add(badge);
            card.addView(main);
            TextView pairing = label(pairingText, 13);
            pairing.setTextColor(MUTED);
            pairing.setPadding(dp(34), 0, 0, dp(4));
            card.addView(pairing);
            List<Spinner> selectors = new ArrayList<>();
            LinearLayout choices = vertical();
            if (!group.inlets.isEmpty()) {
                for (CatalogPatch.CgInlet inlet : group.inlets) selectors.add(addCgSelector(choices, inlet));
                choices.setVisibility(View.GONE);
                card.addView(choices);
            }
            item.setOnCheckedChangeListener((button, checked) -> {
                if (!group.inlets.isEmpty()) choices.setVisibility(checked ? View.VISIBLE : View.GONE);
                markSelected(card, checked);
                countSelection();
            });
            cgSelectors.add(selectors);
            cards.add(card);
        }
        // Only reorder the views. Selection, restore and CG choices use catalog indices.
        CostumeLabel.sortForDisplay(displayOrder, language.english);
        for (CostumeLabel names : displayOrder) {
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(8);
            checklist.addView(cards.get(names.index), lp);
        }
        variantList = vertical();
        for (SkinVariant variant : variants) {
            CheckBox box = checkbox(variantLabel(variant));
            variantChecks.add(box);
            box.setPadding(dp(10), dp(9), dp(10), dp(9));
            box.setMinimumHeight(dp(60));
            box.setBackground(panel(SURFACE, 19));
            box.setOnCheckedChangeListener((button, checked) -> {
                markSelected(box, checked);
                countSelection();
            });
            addBlock(variantList, box, 0, 8);
        }
        lists.addView(checklist);
        lists.addView(variantList);
        scroll.addView(lists);
        FrameLayout listArea = new FrameLayout(this);
        listArea.setBackground(new ShareWatermark(getResources().getDisplayMetrics().density, sharing()));
        listArea.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        listPage.addView(listArea, new LinearLayout.LayoutParams(-1, 0, 1));

        actions = row();
        actions.setPadding(dp(6), dp(5), dp(6), dp(5));
        actions.setBackground(panel(SURFACE, 21));
        actions.setElevation(dp(2));
        applyButton = button(t("应用所选", "Apply Selected"), () -> change(true));
        cancelButton = button(t("恢复所选", "Restore Selected"), () -> change(false));
        actions.addView(cancelButton);
        actions.addView(applyButton);
        addBlock(listPage, actions, 4, 0);
        restore = utility(t("撤销上次索引写入", "Undo Last Catalog Write"), R.drawable.ic_restore,
                () -> work("正在检查备份并恢复…", this::restore));
        addBlock(listPage, restore, 1, 0);
        noticeAccepted = state != null && state.getBoolean("noticeAccepted");
        boolean sameResources = state == null || state.getInt("resourceRevision") == loadedRevision;
        if (!sameResources) readAttempted = readIssue = false;
        restoreInterface(sameResources ? state : null);
        if (!noticeAccepted) showStartupNotice();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("noticeAccepted", noticeAccepted);
        state.putInt("resourceRevision", loadedRevision);
        state.putBoolean("readAttempted", readAttempted);
        state.putBoolean("readIssue", readIssue);
        state.putBoolean("deviceRead", deviceRead);
        state.putBoolean("catalogRead", catalogRead);
        state.putBoolean("catalogMismatch", catalogMismatch);
        Bundle states = new Bundle();
        for (Map.Entry<String, VariantState> entry : variantStates.entrySet())
            states.putString(entry.getKey(), entry.getValue().name());
        state.putBundle("variantStates", states);
        state.putInt("availableGroups", availableGroups);
        state.putBoolean("variantsRead", variantsRead);
        state.putBoolean("legacyLoaded", legacyLoaded);
        state.putInt("category", category);
        state.putBoolean("variantTab", variantTab);
        int[] rows = new int[checks.size()];
        ArrayList<String> selectedVariants = new ArrayList<>();
        for (int i = 0; i < rows.length; i++) {
            rows[i] = (checks.get(i).isChecked() ? 1 : 0) | (badges.get(i).length() > 0 ? 2 : 0);
            int[] clips = new int[cgSelectors.get(i).size()];
            for (int j = 0; j < clips.length; j++) clips[j] = cgSelectors.get(i).get(j).getSelectedItemPosition();
            if (clips.length > 0) state.putIntArray("clips" + i, clips);
        }
        for (int i = 0; i < variants.size() && i < variantChecks.size(); i++) {
            if (variantChecks.get(i).isChecked()) selectedVariants.add(variants.get(i).path);
        }
        state.putIntArray("catalogRows", rows);
        state.putStringArrayList("selectedVariants", selectedVariants);
        super.onSaveInstanceState(state);
    }

    private void restoreInterface(Bundle state) {
        if (state == null) {
            showTab(-1, false);
            return;
        }
        deviceRead = state.getBoolean("deviceRead");
        catalogRead = state.getBoolean("catalogRead");
        catalogMismatch = state.getBoolean("catalogMismatch");
        Bundle states = state.getBundle("variantStates");
        if (states != null) for (String path : states.keySet())
            variantStates.put(path, VariantState.valueOf(states.getString(path)));
        availableGroups = state.getInt("availableGroups");
        variantsRead = state.getBoolean("variantsRead");
        legacyLoaded = state.getBoolean("legacyLoaded");
        int[] rows = state.getIntArray("catalogRows");
        if (rows != null && rows.length == checks.size()) {
            for (int i = 0; i < rows.length; i++) {
                checks.get(i).setChecked((rows[i] & 1) != 0);
                if ((rows[i] & 2) != 0) badges.get(i).setText(swapBadge(legacyLoaded));
                int[] clips = state.getIntArray("clips" + i);
                if (clips != null && clips.length == cgSelectors.get(i).size()) {
                    for (int j = 0; j < clips.length; j++) cgSelectors.get(i).get(j).setSelection(clips[j]);
                }
            }
        }
        List<String> selectedVariants = state.getStringArrayList("selectedVariants");
        if (selectedVariants != null) {
            for (int i = 0; i < variants.size(); i++) {
                variantChecks.get(i).setChecked(selectedVariants.contains(variants.get(i).path));
            }
        }
        showTab(state.getInt("category", -1), state.getBoolean("variantTab"));
    }

    private void showStartupNotice() {
        Dialog notice = new Dialog(this);
        notice.setCancelable(false);
        LinearLayout body = vertical();
        body.setPadding(dp(17), dp(18), dp(17), dp(10));

        LinearLayout header = row();
        ImageView warning = icon(R.drawable.ic_warning, 23);
        warning.setBackground(shape(0xfff9ead8, 13));
        warning.setPadding(dp(9), dp(9), dp(9), dp(9));
        addRowItem(header, warning, dp(42), dp(42), 0, 10);
        TextView heading = title(t("封号风险", "Account Ban Risk"), 21);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        addRowItem(header, languageSwitcher(notice::dismiss), -2, -2, 5, 0);
        addBlock(body, header, 0, 13);

        String emphasis = t("限制登录或封停账号", "restrict or ban your account");
        String warningText = t("修改游戏客户端资源可能违反游戏服务条款，游戏方可能限制登录或封停账号。请自行决定是否使用。",
                "Modifying game resources may violate the game's terms of service. The publisher may restrict or ban your account. Use at your discretion.");
        TextView risk = label("", 14);
        SpannableString riskText = new SpannableString(warningText);
        int start = warningText.indexOf(emphasis);
        riskText.setSpan(new StyleSpan(Typeface.BOLD), start, start + emphasis.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        risk.setText(riskText);
        risk.setTextColor(0xff623c26);
        risk.setLineSpacing(dp(3), 1);
        risk.setPadding(dp(11), dp(9), dp(11), dp(9));
        risk.setBackground(outlined(0xfffff6eb, 14, 0xfff0dcc5));
        addBlock(body, risk, 0, 12);

        TextView graphics = label(t("请在游戏设置中将画质调到最高。",
                "Set the in-game graphics quality to its highest setting."), 13);
        graphics.setTextColor(INK);
        addBlock(body, graphics, 0, 9);

        TextView free = title(t("本工具免费分享，请勿花钱购买。", "This tool is free. Please do not pay for it."), 13);
        free.setTextColor(ACCENT);
        addBlock(body, free, 0, 11);

        LinearLayout decisions = row();
        Button github = actionButton(t("跳转 GitHub", "Open GitHub"), this::openProject);
        github.setCompoundDrawablesRelative(null, null, buttonIcon(R.drawable.ic_external, 14), null);
        github.setCompoundDrawablePadding(dp(4));
        decisions.addView(github);
        Button agree = actionButton(t("我已了解", "I Understand"), () -> {
            noticeAccepted = true;
            notice.dismiss();
            updates.check(false, () -> checkResources(false));
        });
        style(agree, true);
        decisions.addView(agree);
        addBlock(body, decisions, 0, 3);
        Button decline = utility(t("我不了解", "Exit"), 0, () -> {
            notice.dismiss();
            finishAndRemoveTask();
        });
        decline.setGravity(Gravity.CENTER);
        addBlock(body, decline, 0, 0);
        showPanel(notice, body, false, heading.getText());
    }

    private CheckBox checkbox(String title) {
        CheckBox item = new CheckBox(this);
        item.setText(title);
        item.setTextSize(15);
        item.setMinHeight(dp(48));
        item.setTextColor(INK);
        item.setButtonTintList(new ColorStateList(
                new int[][] {{-android.R.attr.state_enabled}, {android.R.attr.state_checked}, {}},
                new int[] {0xffa8a4b6, 0xff6954a6, 0xff8d87a5}));
        item.setCompoundDrawablePadding(dp(4));
        item.setOnCheckedChangeListener((button, checked) -> countSelection());
        controls.add(item);
        return item;
    }

    private Spinner addCgSelector(LinearLayout card, CatalogPatch.CgInlet inlet) {
        LinearLayout field = row();
        field.setPadding(dp(32), 0, dp(4), 0);
        String name = language.english ? inlet.label.replace("大厅入口", "Lobby slot") : inlet.label;
        field.addView(label(name, 13), new LinearLayout.LayoutParams(0, -2, 1));
        Spinner selector = new Spinner(this, Spinner.MODE_DROPDOWN);
        String[] stages = new String[inlet.options];
        for (int i = 0; i < stages.length; i++) stages[i] = fmt("第 %d 段", "Clip %d", inlet.stages[i]);
        ArrayAdapter<String> choices = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, stages);
        choices.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selector.setAdapter(choices);
        selector.setSelection(inlet.defaultChoice);
        selector.setContentDescription(name);
        selector.setMinimumHeight(dp(44));
        selector.setPopupBackgroundDrawable(panel(0xfffaf7ff, 13));
        selector.setBackgroundTintList(ColorStateList.valueOf(ACCENT));
        controls.add(selector);
        field.addView(selector, new LinearLayout.LayoutParams(-2, -2));
        card.addView(field);
        return selector;
    }

    private void showTab(int tab, boolean settings) {
        category = tab;
        variantTab = settings;
        boolean swapping = !settings && tab >= 0;
        boolean inList = swapping || settings;
        homeScroll.setVisibility(inList ? View.GONE : View.VISIBLE);
        listPage.setVisibility(inList ? View.VISIBLE : View.GONE);
        backButton.setVisibility(inList ? View.VISIBLE : View.GONE);
        mastheadIcon.setVisibility(inList ? View.GONE : View.VISIBLE);
        updateButton.setVisibility(inList ? View.GONE : View.VISIBLE);
        languageButton.setVisibility(inList ? View.GONE : View.VISIBLE);
        listTitle.setText(settings ? t("皮肤反和谐", "Uncensor") : t("皮肤替换", "Costume Swap"));
        subTabs.setVisibility(swapping ? View.VISIBLE : View.GONE);
        for (int i = 0; i < tabs.size(); i++) {
            Button item = tabs.get(i);
            item.setSelected(i == tab);
            styleTab(item, i == tab);
        }
        checklist.setVisibility(swapping ? View.VISIBLE : View.GONE);
        variantList.setVisibility(settings ? View.VISIBLE : View.GONE);
        restore.setVisibility(swapping ? View.VISIBLE : View.GONE);
        applyButton.setText(settings ? t("安装所选差分", "Install Selected Patches") : t("应用所选", "Apply Selected"));
        style(applyButton, true);
        cancelButton.setText(settings ? t("恢复所选资源", "Restore Selected Resources") : t("恢复所选", "Restore Selected"));
        if (deviceRead && (catalogRead || variantsRead)) {
            boolean verified = settings ? variantsRead : catalogRead;
            if (!inList || verified) {
                setStatus(legacyLoaded && !settings && inList
                        ? t("已读取旧版对调，写入时可迁移。", "Legacy swaps detected. You can migrate them when you apply changes.")
                        : t("已读取手机状态。写入前请关闭游戏。", "Phone status read. Close the game before applying changes."));
            } else {
                listStatus.setText(t("本类资源未校验通过，请读取手机状态。", "These resources are not verified. Read your phone status."));
            }
        }
        refreshSwapCards();
        scroll.scrollTo(0, 0);
        updateControls();
    }

    private void goHome() {
        if (!running) showTab(-1, false);
    }

    @Override public void onBackPressed() {
        if (listPage != null && listPage.getVisibility() == View.VISIBLE) {
            goHome();
        } else {
            super.onBackPressed();
        }
    }

    private void openSwap() {
        showTab(category < 0 ? 0 : category, false);
        if (!catalogRead) readDevice();
    }

    private void openVariants() {
        showTab(category, true);
        if (!variantsRead) readDevice();
    }

    private void scanStep(int done, int total, String heading, String detail) {
        runOnUiThread(() -> {
            if (!running || isFinishing() || isDestroyed()) return;
            // A retry from a list has no visible phone icon. Keep its existing progress panel.
            if (homeScroll.getVisibility() != View.VISIBLE) {
                progress(t("读取手机状态", "Read Phone Status"), done, total, heading + "  " + detail);
                return;
            }
            if (readRing.getVisibility() != View.VISIBLE) {
                homeScroll.scrollTo(0, 0);
                statusDot.setVisibility(View.INVISIBLE);
                deviceTitle.setMaxLines(1);
                deviceTitle.setAutoSizeTextTypeUniformWithConfiguration(11, 20, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
                status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_NONE);
            }
            readRing.showStep(done, total);
            deviceTitle.setText(heading);
            String count = total == 0 ? "" : "  ·  " + done + "/" + total + "  ·  " + (100 * done / total) + "%";
            status.setText(detail + count);
        });
    }

    private void progress(String phase, int done, int total, String detail) {
        runOnUiThread(() -> {
            if (!running || isDestroyed() || isFinishing()) return;
            if (progressDialog == null) {
                progressDialog = new Dialog(this);
                progressDialog.setCancelable(false);
                LinearLayout content = vertical();
                content.setPadding(dp(20), dp(18), dp(20), dp(18));
                progressLabel = title("", 15);
                addBlock(content, progressLabel, 0, 10);
                progressBar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
                addBlock(content, progressBar, 0, 0);
                showPanel(progressDialog, content, false, phase);
            }
            progressBar.setIndeterminate(total == 0);
            if (total > 0) {
                progressBar.setMax(total);
                progressBar.setProgress(done);
            }
            String count = total == 0 ? "" : "   " + done + "/" + total + "  ·  " + (100 * done / total) + "%";
            progressLabel.setText(phase + count + (detail.isEmpty() ? "" : "\n" + detail));
        });
    }

    private void hideProgress() {
        if (readRing != null && readRing.getVisibility() == View.VISIBLE) {
            readRing.reset();
            statusDot.setVisibility(View.VISIBLE);
            deviceTitle.setAutoSizeTextTypeWithDefaults(TextView.AUTO_SIZE_TEXT_TYPE_NONE);
            deviceTitle.setMaxLines(Integer.MAX_VALUE);
            deviceTitle.setTextSize(20);
            status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        }
        if (progressDialog != null) progressDialog.dismiss();
        progressDialog = null;
    }

    @Override protected void onDestroy() {
        hideProgress();
        super.onDestroy();
    }

    private void scanBackups(BackupInventory approved) {
        if (running) return;
        running = true;
        updateControls();
        progress(t("备份管理", "Manage Backups"), 0, 0, approved == null
                ? t("正在核对备份和撤销记录…", "Checking backups and undo records…")
                : t("正在重新校验并清理…", "Rechecking and cleaning up…"));
        new Thread(() -> {
            try {
                BackupInventory report;
                long freed;
                synchronized (FILE_LOCK) {
                    freed = approved == null ? 0 : approved.clean(getFilesDir(), migration);
                    report = BackupInventory.scan(getFilesDir(), migration);
                }
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    hideProgress();
                    running = false;
                    updateControls();
                    if (approved != null) Toast.makeText(this, t("已释放 ", "Freed ") + storageSize(freed),
                            Toast.LENGTH_LONG).show();
                    String summary = fmt("备份总计 %d 份，%s\n可清理 %d 份，%s",
                            "%d backups · %s\n%d eligible · %s", report.count, storageSize(report.total),
                            report.eligible.size(), storageSize(report.reclaimable));
                    String tip = report.uncertain
                            ? t("撤销记录缺失或不完整，已保护所有备份。", "Undo records missing or incomplete. All backups are protected.")
                            : t("只清理已验证且不再用于撤销的历史索引。保留原版、各目录的撤销备份、差分备份和未知文件。",
                            "Only verified, unused modified catalogs can be removed. Originals, undo files for every folder, patch backups and unknown files are kept.");
                    AlertDialog.Builder info = new AlertDialog.Builder(this).setTitle(t("备份管理", "Manage Backups"))
                            .setMessage(summary + "\n\n" + tip).setNegativeButton(t("关闭", "Close"), null);
                    if (report.reclaimable > 0) info.setPositiveButton(t("清理历史备份", "Clean Up"), (d,w) ->
                            new AlertDialog.Builder(this).setTitle(t("确认清理", "Confirm Cleanup"))
                                    .setMessage(fmt("将永久删除 %d 份历史索引，最多释放 %s。游戏文件不会被修改。",
                                            "Permanently delete %d old catalog backups and free up to %s? Game files stay unchanged.",
                                            report.eligible.size(), storageSize(report.reclaimable)))
                                    .setNegativeButton(t("取消", "Cancel"), null)
                                    .setPositiveButton(t("确认删除", "Delete"), (a,b) -> scanBackups(report)).show());
                    info.show();
                });
            } catch (Exception failure) {
                diagnostics.start("备份管理");
                diagnostics.failure("备份检查失败", failure);
                diagnostics.finish();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    running = false;
                    hideProgress();
                    updateControls();
                    showTroubleshooting();
                });
            }
        }, "bd2-backups").start();
    }

    private String storageSize(long bytes) {
        return android.text.format.Formatter.formatFileSize(this, bytes);
    }

    private void refreshAppliedCounts() {
        // Only confirmed changes count. Pending checkbox selections are excluded.
        int swaps = 0;
        for (int i = 0; i < Math.min(availableGroups, badges.size()); i++) {
            if (badges.get(i).length() > 0) swaps++;
        }
        swapMode.setApplied(deviceRead && catalogRead && !catalogMismatch ? swaps : -1);

        int installed = 0;
        for (VariantState state : variantStates.values()) if (state.installed) installed++;
        boolean scanned = deviceRead && variantsRead && !variants.isEmpty() && variantStates.size() == variants.size();
        variantMode.setApplied(scanned ? installed : -1);
    }

    private String readOverview() throws Exception {
        variantsRead = false;
        scanStep(0, 0, t("正在检查服装索引", "Checking costume catalog"), t("正在读取手机状态…", "Reading phone status…"));
        runOnUiThread(variantStates::clear);
        String catalog;
        try { catalog = showState(); }
        catch (IOException mismatch) {
            if (!catalogMismatch || variants.isEmpty()) throw mismatch;
            diagnostics.failure("服装索引校验失败", mismatch);
            catalog = language.error(mismatch.getMessage());
        }
        if (variants.isEmpty()) return catalog;
        phone.current.delete();
        try {
            showVariants(true);
        } catch (PhoneCatalog.ResourceReadException missing) {
            if (!catalogRead || Troubleshooting.classify("", missing) != Troubleshooting.MISSING) throw missing;
            return t("服装索引可用，未找到反和谐资源。请检查下载状态。", "Catalog ready. Check game downloads for missing Uncensor resources.");
        }
        return catalogRead ? t("检查完成，写入前请关闭游戏。", "Check complete. Close the game before applying changes.") : catalog;
    }

    private void readDevice() { readDevice(true); }

    private void readDevice(boolean offerDirectory) {
        readAttempted = true;
        boolean fullScan = !variantTab;
        Operation read = fullScan ? this::readOverview : () -> showVariants(false);
        List<String> directories = new ArrayList<>();
        work("正在检查游戏文件…", () -> {
            try {
                return read.run();
            } catch (PhoneCatalog.ResourceReadException failure) {
                Troubleshooting reason = Troubleshooting.classify("", failure);
                if (offerDirectory && fullScan && !catalogRead
                        && (reason == Troubleshooting.MISSING || reason == Troubleshooting.ACCESS)) {
                    scanStep(0, 0, t("正在查找游戏目录", "Looking for game folders"),
                            t("检查独立安装和加速器空间…", "Checking standalone and hosted installations…"));
                    try { directories.addAll(Arrays.asList(phone.findGameDirectories())); }
                    catch (Exception unavailable) { diagnostics.failure("无法查找游戏目录", unavailable); }
                    // Only retry a missing standalone default automatically. Never redirect a saved host.
                    if (reason == Troubleshooting.MISSING && directories.size() == 1
                            && GameDirectory.DEFAULT.equals(phone.gameDirectory())
                            && !GameDirectory.DEFAULT.equals(directories.get(0))) {
                        String path = directories.get(0);
                        phone.setGameDirectory(path);
                        runOnUiThread(this::clearDirectoryViews);
                        String result = read.run();
                        return folderName(path) + " · " + result;
                    }
                }
                throw failure;
            } finally { deviceRead = true; }
        }, failure -> {
            if (failure == null && fullScan && (catalogRead || variantStates.values().stream().anyMatch(s -> s.available))) {
                getPreferences(MODE_PRIVATE).edit().putString("gameDirectory", phone.gameDirectory()).apply();
            }
            if (offerDirectory && fullScan && failure instanceof PhoneCatalog.ResourceReadException
                    && (diagnostics.hints().containsKey(Troubleshooting.MISSING)
                    || diagnostics.hints().containsKey(Troubleshooting.ACCESS))) showDirectoryPicker(directories, false);
            else showTroubleshooting();
        }, true);
    }

    private void browseGameDirectories() { browseGameDirectories(null); }

    private void browseGameDirectories(String host) {
        List<String> directories = new ArrayList<>();
        work("正在查找游戏目录…", () -> {
            progress(t("正在查找游戏目录", "Looking for game folders"), 0, 0,
                    host == null ? t("检查独立安装和加速器空间…", "Checking standalone and hosted installations…")
                            : t("正在搜索指定加速器…", "Searching the selected booster…"));
            directories.addAll(Arrays.asList(host == null ? phone.findGameDirectories() : phone.findHostedDirectories(host)));
            return t("请选择实际使用的游戏数据目录。", "Choose the folder used by your game installation.");
        }, failure -> {
            if (failure != null) showTroubleshooting();
            else if (host != null && directories.size() == 1) selectGameDirectory(directories.get(0));
            else showDirectoryPicker(directories, host != null);
        });
    }

    private String folderName(String path) {
        if (GameDirectory.DEFAULT.equals(path)) return t("独立安装", "Standalone");
        if (GameDirectory.isUuPath(path)) return t("UU 空间", "UU Space");
        try {
            String host = GameDirectory.parse(path).packageName;
            return "com.excean.gspace".equals(host) ? "OurPlay" : host;
        } catch (IOException invalid) { return t("游戏目录", "Game folder"); }
    }

    private void showDirectoryPicker(List<String> directories, boolean focused) {
        Dialog sheet = new Dialog(this);
        LinearLayout content = vertical();
        content.setPadding(dp(18), dp(8), dp(18), dp(16));
        View handle = new View(this);
        handle.setBackground(shape(0xffd7cde2, 4));
        LinearLayout.LayoutParams grip = new LinearLayout.LayoutParams(dp(34), dp(4));
        grip.gravity = Gravity.CENTER_HORIZONTAL;
        grip.bottomMargin = dp(6);
        content.addView(handle, grip);
        LinearLayout header = row();
        TextView heading = title(t("选择游戏目录", "Choose Game Folder"), 22);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        header.addView(iconButton(R.drawable.ic_close, t("关闭", "Close"), sheet::dismiss),
                new LinearLayout.LayoutParams(dp(44), dp(44)));
        addBlock(content, header, 0, 3);

        addTroubleshooting(content);
        String guidance = directories.isEmpty()
                ? t("未发现可读的游戏索引。请在加速器内启动游戏并下载资源，再搜索加速器包名或粘贴游戏路径。私有空间可能无法访问。",
                "No readable catalog found. Open the game inside the booster and finish downloads. Search by booster package or paste the game path. Private storage may be inaccessible.")
                : t("请选择实际启动游戏的那一份。目录中应包含 com.unity.addressables/catalog_alpha.json。",
                "Choose the copy you launch. Its folder should contain com.unity.addressables/catalog_alpha.json.");
        TextView instructions = label(guidance, 13);
        instructions.setTextColor(MUTED);
        addBlock(content, instructions, 0, 13);

        for (String directory : directories) {
            String name = folderName(directory);
            if (directory.equals(phone.gameDirectory())) name += t(" · 当前", " · Current");
            Button choice = folderOption(name, directory, GameDirectory.isUuPath(directory) ? R.drawable.ic_uu : R.drawable.ic_folder,
                    LAVENDER, () -> selectFrom(sheet, directory));
            choice.setTextDirection(View.TEXT_DIRECTION_LTR);
            addBlock(content, choice, 0, 8);
        }
        if (!focused && directories.stream().noneMatch(GameDirectory::isUuPath)) {
            addBlock(content, folderOption(t("UU 空间", "UU Space"), t("尝试 UU 默认位置", "Try the default UU path"),
                    R.drawable.ic_uu, 0xfff6f6fb, () -> selectFrom(sheet, GameDirectory.UU_DEFAULT)), 0, 8);
        }
        if (!focused && !directories.contains(GameDirectory.DEFAULT)) {
            addBlock(content, folderOption(t("使用默认目录", "Use Default Folder"),
                    t("尝试独立安装位置", "Try the standalone location"), R.drawable.ic_folder, 0xfff6f6fb,
                    () -> selectFrom(sheet, GameDirectory.DEFAULT)), 0, 8);
        }
        addBlock(content, folderOption(t("搜索指定加速器", "Search a Booster"),
                t("粘贴加速器包名或它在 Android/data 下的路径", "Paste a booster package or its Android/data path"),
                R.drawable.ic_folder, TEAL, () -> {
                    sheet.dismiss();
                    showDirectoryInput(true);
                }), 0, 8);
        addBlock(content, folderOption(t("输入或粘贴路径", "Enter or Paste Path"),
                t("使用文件管理器复制的完整路径", "Use the full path from your file manager"), R.drawable.ic_edit,
                0xfff6f6fb, () -> {
                    sheet.dismiss();
                    showDirectoryInput(false);
                }), 0, 0);
        if (!diagnostics.hints().isEmpty()) addBlock(content, logAction(sheet), 10, 0);
        showPanel(sheet, content, true, heading.getText());
    }

    private void selectFrom(Dialog sheet, String path) {
        sheet.dismiss();
        selectGameDirectory(path);
    }

    private void showDirectoryInput(boolean search) {
        LinearLayout content = vertical();
        content.setPadding(dp(20), dp(8), dp(20), dp(4));
        content.addView(label(search
                ? t("输入加速器包名或粘贴其目录，只在该加速器中查找游戏。", "Enter the booster package or folder to search only that host.")
                : t("请粘贴游戏包名目录、files 或 com.unity.addressables 的完整路径。", "Paste the full game package, files or com.unity.addressables path."), 13));
        EditText path = new EditText(this);
        path.setSingleLine(true);
        path.setTextDirection(View.TEXT_DIRECTION_LTR);
        path.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        path.setHint(search ? "com.netease.uu" : GameDirectory.DEFAULT);
        content.addView(path, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(search ? t("搜索指定加速器", "Search a Booster") : t("输入游戏目录", "Enter Game Folder"))
                .setView(content)
                .setNegativeButton(t("取消", "Cancel"), null)
                .setPositiveButton(search ? t("搜索", "Search") : t("重新读取", "Read Again"), null)
                .create();
        dialog.setOnShowListener(sheet -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                String value = path.getText().toString();
                String resolved = search ? GameDirectory.searchRoot(value) : GameDirectory.parse(value).path;
                dialog.dismiss();
                if (search) browseGameDirectories(resolved);
                else selectGameDirectory(resolved);
            } catch (IOException invalid) {
                path.setError(language.error(invalid.getMessage()));
            }
        }));
        dialog.show();
    }

    private void selectGameDirectory(String path) {
        String primary = Environment.getExternalStorageDirectory().getPath() + "/";
        if (path.startsWith(primary)) path = "/sdcard/" + path.substring(primary.length());
        if (!path.equals(phone.gameDirectory())) {
            phone.setGameDirectory(path);
            clearDirectoryState();
        }
        readDevice(false);
    }

    private void clearDirectoryState() {
        deviceRead = catalogRead = variantsRead = legacyLoaded = catalogMismatch = false;
        clearDirectoryViews();
    }

    private void clearDirectoryViews() {
        variantStates.clear();
        availableGroups = 0;
        refreshSwapCards();
        for (TextView badge : badges) badge.setText("");
        for (int i = 0; i < variants.size(); i++) {
            variantChecks.get(i).setChecked(false);
            variantChecks.get(i).setText(variantLabel(variants.get(i)));
        }
    }

    private void countSelection() {
        if (selectionCount == null || applyButton == null) return;
        int total = 0;
        for (int i = 0; i < checks.size(); i++) {
            if (!variantTab && inCategory(i) && checks.get(i).isChecked()) total++;
        }
        if (variantTab) for (CheckBox box : variantChecks) if (box.isChecked()) total++;
        selectionCount.setText(fmt("已选 %d 项", "Selected: %d", total));
        boolean ready = deviceRead && !running && total > 0 && (variantTab ? variantsRead : catalogRead);
        applyButton.setEnabled(ready);
        cancelButton.setEnabled(ready);
    }

    private boolean inCategory(int index) {
        return index < availableGroups && category >= 0 && patch.groups.get(index).category.equals(SECTIONS[category]);
    }

    private void refreshSwapCards() {
        for (int i = 0; i < cards.size(); i++) {
            cards.get(i).setVisibility(!variantTab && inCategory(i) ? View.VISIBLE : View.GONE);
            if (i >= availableGroups) {
                checks.get(i).setChecked(false);
                badges.get(i).setText("");
            }
        }
    }

    private void updateControls() {
        boolean enabled = (catalogRead || variantsRead) && !running;
        for (View view : controls) view.setEnabled(enabled);
        readStatus.setEnabled(!running);
        updateButton.setEnabled(!running);
        languageButton.setEnabled(!running);
        backButton.setEnabled(!running);
        swapMode.setAvailable(catalogRead && !running && !catalogMismatch);
        variantMode.setAvailable((enabled || catalogMismatch) && !running && !variants.isEmpty());
        for (int i = 0; i < variantChecks.size(); i++) {
            SkinVariant row = variants.get(i);
            VariantState state = variantStates.get(row.path);
            CheckBox box = variantChecks.get(i);
            if (state != null) box.setText(variantLabel(row) + "  ·  " + t(state.zh, state.en));
            if (state == null || !state.available || !variantsRead) {
                box.setChecked(false);
                box.setEnabled(false);
            }
        }
        countSelection();
        restore.setEnabled(enabled && catalogRead);
        restoreAll.setEnabled(enabled);
        chooseDirectory.setEnabled(readAttempted && !running);
        manageBackups.setEnabled(readAttempted && !running);
        if (!running) refreshAppliedCounts();
        refreshDeviceTitle();
        updateLogButton();
    }

    private void updateLogButton() {
        boolean available = readAttempted && diagnostics.latest() != null;
        errorLog.setEnabled(available && !running);
    }

    private void select(boolean selected) {
        if (variantTab) {
            for (CheckBox box : variantChecks) box.setChecked(selected && box.isEnabled());
            return;
        }
        for (int i = 0; i < checks.size(); i++) {
            if (inCategory(i)) checks.get(i).setChecked(selected);
        }
    }

    private void change(boolean swap) {
        if (variantTab) { changeVariants(swap); return; }
        if (legacyLoaded) {
            new AlertDialog.Builder(this).setTitle(t("迁移旧版对调", "Migrate Legacy Swaps"))
                    .setMessage(t("新版大厅 CG 会将替换皮肤的动画装到原皮入口。迁移会恢复旧版的反向替换，并同时应用本次选择。", "Lobby CG now uses the selected costume's animation in the original costume slot. Migration reverses the old reverse mappings and applies your current selection."))
                    .setNegativeButton(t("取消", "Cancel"), null)
                    .setPositiveButton(t("迁移并继续", "Migrate and Continue"), (dialog, which) -> changeCatalog(swap, true)).show();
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
        if (count == 0) { setStatus(t("请先勾选至少一组服装。", "Select at least one costume pair.")); return; }
        int expectedGroups = availableGroups;
        int[][] wanted = new int[checks.size()][];
        for (int i = 0; i < wanted.length; i++) {
            List<Spinner> selectors = cgSelectors.get(i);
            wanted[i] = new int[selectors.size()];
            for (int j = 0; j < selectors.size(); j++) wanted[i][j] = selectors.get(j).getSelectedItemPosition();
        }
        work("正在读取索引…", () -> {
            String phase = t("服装索引", "Costume catalog");
            progress(phase, 0, 3, t("检查游戏进程和存储空间…", "Checking game processes and storage…"));
            phone.preflight(0);
            phone.read();
            progress(phase, 1, 3, t("核验索引和已选项目…", "Checking catalog and selection…"));
            byte[] catalog = Files.readAllBytes(phone.current.toPath());
            String from = CatalogPatch.hash(catalog);
            CatalogMigration.State state = migration.inspect(catalog);
            boolean migrated = state.needsMigration();
            CatalogPatch rules = state.target;
            if (rules.groups.size() != expectedGroups) {
                catalogRead = false;
                throw new IOException(t("游戏资源索引已更新，请重新读取手机状态。",
                        "The game catalog changed. Read phone status again."));
            }
            if (migrated && !allowMigration) {
                throw new java.io.IOException(t("检测到旧版对调，请重新读取手机状态后确认迁移。", "Legacy swaps detected. Read your phone status again to confirm migration."));
            }
            boolean[] installed = migration.convert(catalog, state);
            int changed = 0;
            for (int i = 0; i < installed.length; i++) {
                if (!selected[i]) continue;
                boolean changeSegment = swap && !Arrays.equals(wanted[i], rules.cgChoices(catalog, i));
                if (installed[i] == swap && !changeSegment) continue;
                rules.setGroup(catalog, i, swap, wanted[i]);
                changed++;
            }
            if (changed == 0 && !migrated) { updateLabels(rules, installed, catalog, false); return t("所选资源已经是目标状态。", "The selected resources are already in the requested state."); }
            boolean[] result = rules.inspect(catalog);
            progress(phase, 2, 3, t("备份并写入…", "Backing up and writing…"));
            phone.requireSpace(catalog.length);
            Files.write(phone.next.toPath(), catalog);
            phone.apply(from, CatalogPatch.hash(catalog));
            progress(phase, 3, 3, "");
            legacyLoaded = false;
            updateLabels(rules, result, catalog, migrated);
            return (migrated ? t("旧版对调已迁移。", "Legacy swaps migrated. ") : "")
                    + (swap ? fmt("已替换 %d 项，校验通过。", "Swapped and verified %d item(s).", changed)
                    : fmt("已恢复 %d 项，校验通过。", "Restored and verified %d item(s).", changed));
        });
    }

    private BundleVersions bundleVersions() {
        BundleVersions versions;
        try {
            phone.read(GameDirectory.BUNDLE_LIST);
            versions = new BundleVersions(new String(Files.readAllBytes(phone.current.toPath()), StandardCharsets.UTF_8));
        } catch (Exception unavailable) {
            // Older clients may not have file.json. The exact bundle SHA-256 is still required.
            diagnostics.event("版本清单不可用，逐项校验文件");
            versions = new BundleVersions();
        } finally {
            phone.current.delete();
        }
        diagnostics.event("游戏资源版本 " + versions.version);
        return versions;
    }

    private String showVariants(boolean checkedCatalog) throws Exception {
        variantsRead = false;
        int offset = checkedCatalog ? 2 : 1;
        int total = variants.size() + offset;
        scanStep(offset - 1, total, t("正在检查资源清单", "Checking resource list"), t("校验资源", "Checking files"));
        link.connect();
        BundleVersions versions = bundleVersions();
        runOnUiThread(variantStates::clear);
        int installed = 0, unknown = 0, readable = 0;
        PhoneCatalog.ResourceReadException firstReadFailure = null;
        for (int i = 0; i < variants.size(); i++) {
            SkinVariant row = variants.get(i);
            String[] parts = scanLabel(variantName(row), language.english);
            scanStep(i + offset, total, parts[0], parts[1]);
            BundleCheck check = new BundleCheck(row, versions, true);
            if (versions.changed(row.path)) {
                variantStatus(i, VariantState.UPDATED);
                check.report(diagnostics, "底包已更新", null);
                unknown++;
                continue;
            }
            try {
                phone.read(row.path);
                readable++;
                String current = check.capture(phone.current);
                VariantState state = VariantState.known(row, current);
                if (state.installed) installed++;
                if (!state.available) {
                    unknown++;
                    if (check.isOfficial()) {
                        state = VariantState.ORIGINAL;
                        check.report(diagnostics, "官方原版，差分待适配", null);
                    } else check.report(diagnostics, "资源底包不匹配", null);
                }
                variantStatus(i, state);
            } catch (Exception error) {
                if (firstReadFailure == null && error instanceof PhoneCatalog.ResourceReadException) {
                    firstReadFailure = (PhoneCatalog.ResourceReadException) error;
                }
                unknown++;
                check.report(diagnostics, "资源读取失败", error);
                variantStatus(i, VariantState.FAILED);
                if (globalFailure(error)) throw error;
            }
        }
        scanStep(total, total, t("正在汇总结果", "Finishing scan"), t("校验资源", "Checking files"));
        variantsRead = readable != 0 || (firstReadFailure == null && !variants.isEmpty());
        if (!variantsRead && firstReadFailure != null) throw firstReadFailure;
        return fmt("已安装 %d / %d 项。", "Installed: %d of %d.", installed, variants.size())
                + (unknown == 0 ? "" : fmt(" 有 %d 项资源不可用或版本不符。",
                " %d item(s) are unavailable or have a version mismatch.", unknown));
    }

    private static boolean globalFailure(Exception failure) {
        Troubleshooting reason = Troubleshooting.classify("", failure);
        return reason == Troubleshooting.SPACE || reason == Troubleshooting.BIND || reason == Troubleshooting.ACCESS
                || reason == Troubleshooting.OFFLINE || failure instanceof android.os.RemoteException;
    }

    private void changeVariants(boolean install) {
        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < variantChecks.size(); i++) if (variantChecks.get(i).isChecked()) selected.add(i);
        if (selected.isEmpty()) { setStatus(t("请先勾选至少一个资源项。", "Select at least one resource.")); return; }
        work(install ? "正在核验并安装所选差分…" : "正在核验并恢复所选资源…", () -> {
            try (PreparedBatch batch = new PreparedBatch(getFilesDir())) {
                prepareVariants(batch, selected, install, false);
                commitVariants(batch, install);
                return fmt("成功 %d 项，已有 %d 项处于目标状态，跳过或失败 %d 项。",
                        "Changed: %d. Already in the requested state: %d. Skipped or failed: %d.",
                        batch.changed, batch.already, batch.problems);
            }
        });
    }

    private void prepareVariants(PreparedBatch batch, List<Integer> selected, boolean install, boolean officialOnly) throws Exception {
        progress(t("写入前检查", "Preflight"), 0, 0, t("检查游戏进程和存储空间…", "Checking game processes and storage…"));
        phone.preflight(0);
        if (selected.isEmpty()) return;
        BundleVersions versions = bundleVersions();
        int scanned = 0;
        for (int index : selected) {
            SkinVariant row = variants.get(index);
            progress(t("写入前检查", "Preflight"), scanned++, selected.size(), variantName(row));
            BundleCheck check = new BundleCheck(row, versions, install);
            if (versions.changed(row.path)) {
                variantStatus(index, VariantState.UPDATED);
                check.report(diagnostics, "底包已更新", null);
                batch.problems++;
                continue;
            }
            try {
                phone.read(row.path);
                String from = check.capture(phone.current);
                VariantState state = VariantState.known(row, from);
                variantStatus(index, state);
                if (!row.pristine && officialOnly) {
                    if (!check.isOfficial()) throw new IllegalStateException("缺少官方底包，已跳过");
                    batch.already++;
                    if (!state.available) variantStatus(index, VariantState.ORIGINAL);
                    continue;
                }
                String expected = install ? row.before : row.after;
                String target = install ? row.after : row.before;
                if (from.equals(target)) { batch.already++; continue; }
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
                phone.checkBundleBackup(from);
                batch.stage(index, phone.current, phone.next, from, target);
            } catch (Exception failure) {
                check.report(diagnostics, "资源处理失败", failure);
                if (globalFailure(failure)) throw failure;
                variantStatus(index, VariantState.FAILED);
                batch.problems++;
            } finally {
                phone.current.delete();
                phone.next.delete();
            }
        }
        phone.preflight(batch.growth);
        progress(t("写入前检查", "Preflight"), scanned, scanned, "");
    }

    private void commitVariants(PreparedBatch batch, boolean install) throws Exception {
        if (batch.items.isEmpty()) return;
        phone.preflight(batch.growth);
        String phase = install ? t("应用反和谐", "Installing patches") : t("恢复资源", "Restoring files");
        for (PreparedBatch.Item item : batch.items) {
            SkinVariant row = variants.get(item.index);
            progress(phase, batch.changed, batch.items.size(), variantName(row));
            try {
                phone.replaceBundle(row.path, item.from, item.to, item.input, item.output);
            } catch (Exception failure) {
                variantStatus(item.index, VariantState.FAILED);
                diagnostics.failure("资源处理失败 · " + row.label, failure,
                        Troubleshooting.classify("", failure), row.label);
                diagnostics.event("已完成写入 " + batch.changed + "/" + batch.items.size());
                throw failure;
            }
            batch.changed++;
            variantStatus(item.index, install ? VariantState.INSTALLED : VariantState.READY);
            item.input.delete();
            item.output.delete();
        }
        progress(phase, batch.changed, batch.items.size(), "");
    }

    private void applyDelta(String asset, File input, File output) throws Exception {
        try (InputStream data = resources.open("variants/" + asset)) {
            BundleDelta.apply(data, input, output, phone::requireSpace);
        }
    }

    private String restoreAll() throws Exception {
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < variants.size(); i++) all.add(i);
        try (PreparedBatch batch = new PreparedBatch(getFilesDir())) {
            prepareVariants(batch, all, false, true);
            String catalogResult = restoreCatalog(batch.growth);
            phone.current.delete();
            phone.next.delete();
            if (variants.isEmpty()) return catalogResult;
            commitVariants(batch, false);
            String summary = catalogResult + fmt("。皮肤差分恢复 %d 项，已是原版 %d 项。",
                    ". Patches restored: %d. Already original: %d.", batch.changed, batch.already);
            if (batch.problems > 0)
                summary += fmt(" 另有 %d 项未恢复。", " %d item(s) could not be restored.", batch.problems);
            return summary;
        }
    }

    private String restoreCatalog(long growth) throws Exception {
        progress(t("恢复服装索引", "Restoring catalog"), 0, 2, t("核验索引…", "Checking catalog…"));
        boolean writing = false;
        try {
            phone.read();
            byte[] catalog = Files.readAllBytes(phone.current.toPath());
            CatalogMigration.State state = migration.inspect(catalog);
            String from = CatalogPatch.hash(catalog);
            int restored = state.restore(catalog);
            boolean[] result = state.target.inspect(catalog);
            if (restored != 0) {
                progress(t("恢复服装索引", "Restoring catalog"), 1, 2, t("备份并写入…", "Backing up and writing…"));
                phone.requireSpace(catalog.length + growth);
                Files.write(phone.next.toPath(), catalog);
                phone.preflight(growth);
                writing = true;
                phone.apply(from, CatalogPatch.hash(catalog));
            }
            catalogRead = true;
            catalogMismatch = legacyLoaded = false;
            updateLabels(state.target, result, catalog, true);
            progress(t("恢复服装索引", "Restoring catalog"), 2, 2, "");
            return fmt("已恢复 %d 项索引替换", "Restored %d catalog change(s)", restored);
        } catch (Exception failure) {
            catalogRead = false;
            Troubleshooting reason = Troubleshooting.classify("", failure);
            if (writing || (reason != Troubleshooting.CATALOG && reason != Troubleshooting.MISSING)) throw failure;
            catalogMismatch = true;
            diagnostics.failure("恢复游戏资源索引失败", failure);
            return t("服装索引未恢复：", "Could not restore the costume catalog: ") + language.error(failure.getMessage());
        }
    }

    private void variantStatus(int index, VariantState state) {
        runOnUiThread(() -> variantStates.put(variants.get(index).path, state));
    }

    private String showState() throws Exception {
        catalogRead = false;
        catalogMismatch = false;
        legacyLoaded = false;
        phone.read();
        byte[] catalog = Files.readAllBytes(phone.current.toPath());
        CatalogMigration.State state;
        try { state = migration.inspect(catalog); }
        catch (IOException mismatch) {
            catalogMismatch = true;
            if (variants.isEmpty()) throw mismatch;
            throw new IOException(t("索引未通过校验，已暂停皮肤替换。仍可单独检查皮肤反和谐。",
                    "Catalog verification failed. Swaps are paused. You can still check Uncensor patches."), mismatch);
        }
        boolean[] installed = migration.convert(catalog, state);
        legacyLoaded = state.needsMigration();
        catalogRead = true;
        updateLabels(state.target, installed, catalog, true);
        int count = 0;
        for (boolean active : installed) if (active) count++;
        return legacyLoaded ? t("检测到旧版对调。应用时可以迁移，也可以一键恢复。", "Legacy swaps detected. You can migrate when applying changes or restore all game resources.")
                : fmt("资源索引版本匹配。已替换 %d / %d 项，可继续选择。",
                "Resource catalog verified. Swapped: %d of %d.", count, installed.length);
    }

    private String restore() throws Exception {
        String phase = t("撤销索引写入", "Undo catalog write");
        progress(phase, 0, 3, t("检查游戏进程…", "Checking game processes…"));
        phone.preflight(0);
        phone.read();
        progress(phase, 1, 3, t("检查并恢复备份…", "Checking and restoring backup…"));
        boolean restored = phone.restore();
        progress(phase, 2, 3, t("重新核验…", "Verifying…"));
        showState();
        progress(phase, 3, 3, "");
        if (legacyLoaded) return t("已恢复到上一次写入前的旧版对调状态。", "Restored the legacy swaps that were in place before the last write.");
        return restored ? t("已恢复到上一次写入前的状态，手机文件校验通过。", "Restored the previous state and verified the game files.") : t("索引已经处于备份状态。", "The catalog already matches the backup.");
    }

    private void updateLabels(CatalogPatch rules, boolean[] state, byte[] catalog, boolean syncChoice) {
        int[][] cg = new int[state.length][];
        for (int i = 0; i < state.length; i++) cg[i] = rules.cgChoices(catalog, i);
        boolean old = legacyLoaded;
        runOnUiThread(() -> {
            availableGroups = state.length;
            refreshSwapCards();
            for (int i = 0; i < state.length; i++) {
                badges.get(i).setText(state[i] ? swapBadge(old) : "");
                if (syncChoice) for (int j = 0; j < cg[i].length; j++) cgSelectors.get(i).get(j).setSelection(cg[i][j]);
            }
        });
    }

    private void work(String message, Operation operation) {
        work(message, operation, failure -> showTroubleshooting());
    }

    private void work(String message, Operation operation, Consumer<Exception> after) {
        work(message, operation, after, false);
    }

    private void work(String message, Operation operation, Consumer<Exception> after, boolean phoneScan) {
        if (running) return;
        diagnostics.start(message);
        try {
            String authorization = link.authorizationMessage();
            if (ShizukuLink.REQUEST_PENDING.equals(authorization)) {
                // The system permission prompt is already visible. Keep the previous error log.
                diagnostics.finish();
                setStatus(DiagnosticReport.message(authorization, language.english));
                updateControls();
                return;
            }
            if (authorization != null) {
                showWorkError(authorization, null, phoneScan);
                return;
            }
        } catch (RuntimeException stopped) {
            showWorkError("Shizuku 未连接，请启动服务后重试。", stopped, phoneScan);
            return;
        }
        running = true;
        setStatus(DiagnosticReport.message(message, language.english));
        updateControls();
        new Thread(() -> {
            String result;
            Exception failed = null;
            try {
                synchronized (FILE_LOCK) {
                    try { result = operation.run(); }
                    finally {
                        phone.current.delete();
                        phone.next.delete();
                    }
                }
            } catch (Exception failure) {
                failed = failure;
                diagnostics.failure("操作中断", failure);
                result = language.error(failure.getMessage());
            }
            finally {
                link.close();
                diagnostics.finish();
            }
            String text = result;
            Exception failure = failed;
            runOnUiThread(() -> {
                running = false;
                hideProgress();
                if (isFinishing() || isDestroyed()) return;
                readIssue = phoneScan ? failure != null || (!catalogRead && !variantsRead)
                        : failure != null && !catalogRead && !variantsRead;
                setStatus(text == null ? t("操作失败。请检查设备权限。", "Operation failed. Check device permissions.") : text);
                updateControls();
                after.accept(failure);
            });
        }, "bd2-catalog").start();
    }

    private void showWorkError(String message, Throwable failure, boolean phoneScan) {
        readIssue = phoneScan || (!catalogRead && !variantsRead);
        setStatus(DiagnosticReport.message(message, language.english));
        diagnostics.failure(message, failure);
        diagnostics.finish();
        updateControls();
        showTroubleshooting();
    }

    private Button logAction(Dialog dialog) {
        return actionButton(t("查看日志", "View Log"), () -> {
            dialog.dismiss();
            showErrorLog();
        });
    }

    private void showTroubleshooting() {
        if (isFinishing() || isDestroyed() || diagnostics.hints().isEmpty()) return;
        Dialog dialog = new Dialog(this);
        LinearLayout content = vertical();
        content.setPadding(dp(20), dp(20), dp(20), dp(18));
        String heading = t("排查建议", "Troubleshooting");
        addBlock(content, title(heading, 22), 0, 14);
        addTroubleshooting(content);
        LinearLayout actions = row();
        actions.addView(logAction(dialog));
        Button close = actionButton(t("知道了", "Got It"), dialog::dismiss);
        style(close, true);
        actions.addView(close);
        addBlock(content, actions, 4, 0);
        showPanel(dialog, content, false, heading);
    }

    private void addTroubleshooting(LinearLayout content) {
        for (Map.Entry<Troubleshooting, Set<String>> group : diagnostics.hints().entrySet()) {
            Troubleshooting hint = group.getKey();
            LinearLayout card = vertical();
            card.setBackground(shape(0xfff2eff9, 16));
            card.setPadding(dp(14), dp(12), dp(14), dp(12));
            addBlock(card, title(t(hint.zhTitle, hint.enTitle), 16), 0, 5);
            TextView body = label(t(hint.zhBody, hint.enBody), 14);
            body.setLineSpacing(dp(2), 1);
            addBlock(card, body, 0, 0);
            List<String> names = new ArrayList<>();
            for (String name : group.getValue()) names.add(language.english ? englishVariantName(name) : name);
            if (!names.isEmpty()) {
                TextView items = label(String.join("\n", names), 13);
                items.setTextColor(MUTED);
                if (names.size() > 2) {
                    items.setVisibility(View.GONE);
                    String expand = fmt("查看受影响的 %d 项", "Show %d affected items", names.size());
                    Button toggle = actionButton(expand, () -> {});
                    toggle.setOnClickListener(v -> {
                        boolean open = items.getVisibility() == View.VISIBLE;
                        items.setVisibility(open ? View.GONE : View.VISIBLE);
                        toggle.setText(open ? expand : t("收起列表", "Hide items"));
                    });
                    addBlock(card, toggle, 4, 0);
                }
                addBlock(card, items, 6, 0);
            }
            addBlock(content, card, 0, 10);
        }
    }

    private String diagnosticEnvironment() {
        String managerVersion = "未检测到";
        try {
            managerVersion = getPackageManager().getPackageInfo("moe.shizuku.privileged.api", 0).versionName;
        } catch (PackageManager.NameNotFoundException unavailable) {
            // A separate Shizuku manager may not be installed.
        }
        return "App " + updates.currentVersion()
                + "\n设备 " + Build.MANUFACTURER + " " + Build.MODEL
                + "\nAndroid " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
                + "\nShizuku 应用 " + managerVersion;
    }

    private void showErrorLog() {
        String report = diagnostics.latest();
        if (report == null) return;
        LinearLayout content = vertical();
        content.setPadding(dp(20), dp(4), dp(20), dp(6));
        TextView hint = label(t("日志保存在本机。请在复制和发送前查看内容。", "The log is stored on this phone. Review it before sharing."), 13);
        hint.setTextColor(MUTED);
        content.addView(hint);
        boolean[] reportInEnglish = {language.english};
        TextView text = label(DiagnosticReport.render(report, reportInEnglish[0], this::englishVariantName), 13);
        text.setTextIsSelectable(true);
        text.setPadding(0, dp(8), 0, 0);
        content.addView(text);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(t("最近一次报错", "Latest Error"))
                .setView(scroll)
                .setNeutralButton(reportInEnglish[0] ? "中文" : "EN", null)
                .setNegativeButton(t("关闭", "Close"), null)
                .setPositiveButton(t("复制日志", "Copy Log"), (window, which) -> {
                    ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText(t("BD2 报错日志", "BD2 Error Log"), text.getText()));
                        Toast.makeText(this, t("日志已复制", "Log copied"), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
        Button toggle = dialog.getButton(AlertDialog.BUTTON_NEUTRAL);
        toggle.setAllCaps(false);
        toggle.setOnClickListener(view -> {
            reportInEnglish[0] = !reportInEnglish[0];
            text.setText(DiagnosticReport.render(report, reportInEnglish[0], this::englishVariantName));
            toggle.setText(reportInEnglish[0] ? "中文" : "EN");
            scroll.scrollTo(0, 0);
        });
    }

    private String readAsset(String name) throws Exception {
        return ResourceStore.text(resources.open(name), 2_000_000);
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
        Button button = actionButton(text, action);
        controls.add(button);
        return button;
    }

    private Button actionButton(String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextSize(13);
        button.setAllCaps(false);
        button.setTypeface(null, Typeface.BOLD);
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
        return button;
    }

    private Button languageSwitcher(Runnable beforeRecreate) {
        Button button = headerButton("中/EN", () -> {
            String[] choices = {t("跟随系统", "Follow system"), "中文", "English"};
            new AlertDialog.Builder(this)
                    .setTitle("语言 / Language")
                    .setSingleChoiceItems(choices, language.mode.ordinal(), (dialog, index) -> {
                        dialog.dismiss();
                        UiLanguage.Mode choice = UiLanguage.Mode.values()[index];
                        if (choice == language.mode) return;
                        language.select(choice);
                        beforeRecreate.run();
                        recreate();
                    })
                    .setNegativeButton(t("取消", "Cancel"), null)
                    .show();
        });
        button.setContentDescription(t("选择界面语言", "Choose app language"));
        return button;
    }

    private Button headerButton(String text, Runnable action) {
        Button button = actionButton(text, action);
        button.setMinimumWidth(dp(48));
        button.setSingleLine(true);
        button.setMinHeight(dp(44));
        button.setMinimumHeight(dp(44));
        return button;
    }

    private LinearLayout authorNote() {
        LinearLayout note = vertical();
        note.setBackground(panel(SURFACE, 20));
        note.setPadding(dp(16), dp(14), dp(16), dp(14));
        TextView heading = title(t("作者的话", "A Note from the Author"), 15);
        if (Build.VERSION.SDK_INT >= 28) heading.setAccessibilityHeading(true);
        addBlock(note, heading, 0, 1);

        String[] paragraphs = {
                t("制作这款 App 的初衷，是希望手机端的玩家也能拥有和 PC 端一样的游戏体验。",
                        "I made this app so mobile players could enjoy the same experience as PC players."),
                t("皮肤替换功能最初只是为了方便我自己提前欣赏大厅 CG，看看实际效果，再决定是否值得入手。我自己也购买了不少转盘皮肤，深知每一份喜爱都值得尊重。",
                        "I originally built Costume Swap to preview lobby CG in the game before deciding whether to buy a skin. I’ve bought quite a few skins from the prize wheel myself, and I respect what those skins mean to other players."),
                t("希望大家在享受这款工具带来的便利时，也能尊重那些付费购买皮肤的玩家，请不要在他们面前炫耀替换效果。",
                        "Please be considerate of players who paid for their skins. Enjoy the tool, but please don’t show off your swaps to them.")
        };
        for (String paragraph : paragraphs) {
            TextView body = label(paragraph, 13);
            body.setTextColor(MUTED);
            body.setLineSpacing(dp(3), 1f);
            addBlock(note, body, 8, 0);
        }
        TextView closing = title(t("自己喜欢，自己欣赏，彼此尊重。感谢理解与支持。",
                "Enjoy the skins you love and respect each other. Thank you for your understanding and support."), 13);
        closing.setTextColor(ACCENT);
        closing.setLineSpacing(dp(2), 1f);
        addBlock(note, closing, 11, 0);
        return note;
    }

    private void addBlock(LinearLayout parent, View child, int top, int bottom) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(-1, -2);
        size.topMargin = dp(top);
        size.bottomMargin = dp(bottom);
        parent.addView(child, size);
    }

    private void addRowItem(LinearLayout parent, View child, int width, int height, int start, int end) {
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(width, height);
        size.setMarginStart(dp(start));
        size.setMarginEnd(dp(end));
        parent.addView(child, size);
    }

    private TextView title(String text, int size) {
        TextView title = label(text, size);
        title.setTypeface(null, Typeface.BOLD);
        return title;
    }

    private ImageView icon(int resource, int size) {
        ImageView icon = new ImageView(this);
        icon.setImageResource(resource);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setMaxWidth(dp(size));
        icon.setMaxHeight(dp(size));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return icon;
    }

    private Drawable buttonIcon(int resource, int size) {
        Drawable icon = getDrawable(resource).mutate();
        icon.setBounds(0, 0, dp(size), dp(size));
        icon.setTint(ACCENT);
        return icon;
    }

    private void setButtonIcon(Button button, int icon, int size) {
        button.setCompoundDrawablesRelative(buttonIcon(icon, size), null, null, null);
        button.setCompoundDrawablePadding(dp(7));
    }

    private Button iconButton(int symbol, String description, Runnable action) {
        Button button = actionButton("", action);
        button.setPadding(dp(11), 0, dp(11), 0);
        button.setMinHeight(dp(44));
        button.setMinimumHeight(dp(44));
        setButtonIcon(button, symbol, 22);
        button.setContentDescription(description);
        return button;
    }

    private FrameLayout deviceOrb() {
        FrameLayout orbit = new FrameLayout(this);
        FrameLayout ring = new FrameLayout(this);
        GradientDrawable border = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] {0xff70d3e2, 0xff929df0, 0xffccacef, 0xffefbad4, 0xff70d3e2});
        border.setShape(GradientDrawable.OVAL);
        border.setGradientType(GradientDrawable.SWEEP_GRADIENT);
        ring.setBackground(border);
        ring.setElevation(dp(3));
        orbit.addView(ring, new FrameLayout.LayoutParams(dp(88), dp(88), Gravity.CENTER));
        readRing = new ReadProgressRing(this);
        ring.addView(readRing, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout face = new FrameLayout(this);
        GradientDrawable fill = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[] {0xffffffff, 0xffeeecfd});
        fill.setShape(GradientDrawable.OVAL);
        face.setBackground(fill);
        ring.addView(face, new FrameLayout.LayoutParams(dp(76), dp(76), Gravity.CENTER));
        face.addView(icon(R.drawable.ic_phone, 31), new FrameLayout.LayoutParams(dp(31), dp(31), Gravity.CENTER));
        statusDot = new View(this);
        statusDot.setElevation(dp(4));
        FrameLayout.LayoutParams position = new FrameLayout.LayoutParams(dp(16), dp(16), Gravity.BOTTOM | Gravity.END);
        position.setMarginEnd(dp(7));
        position.bottomMargin = dp(8);
        orbit.addView(statusDot, position);
        return orbit;
    }

    private void setStatus(String text) {
        status.setText(text);
        if (listStatus != null) listStatus.setText(text);
    }

    private void refreshDeviceTitle() {
        boolean verified = catalogRead || variantsRead;
        String heading = t("等待读取", "Ready to Check");
        int color = 0xffa999d8;
        if (running) {
            heading = t("正在处理", "Working");
            color = 0xff75bacc;
        } else if (readIssue) {
            heading = t("读取失败", "Check Failed");
            color = 0xffcd877f;
        } else if (verified) {
            heading = t("手机状态已读取", "Phone Status Read");
            color = 0xff49a888;
        }
        deviceTitle.setText(heading);
        statusDot.setBackground(outlined(color, 18, 0xfffaf8fd));
    }

    private final class ModeTile extends LinearLayout {
        private final String name;
        private final TextView count;

        ModeTile(String name, int symbol, int color, Runnable action) {
            super(MainActivity.this);
            this.name = name;
            setOrientation(VERTICAL);
            setGravity(Gravity.CENTER_VERTICAL);
            setPadding(dp(12), dp(12), dp(12), dp(12));
            setMinimumHeight(dp(88));
            setBackground(ripple(panel(SURFACE, 20)));
            setFocusable(true);
            setOnClickListener(view -> action.run());

            LinearLayout header = row();
            ImageView badge = icon(symbol, 18);
            badge.setBackground(shape(color, 10));
            badge.setPadding(dp(6), dp(6), dp(6), dp(6));
            addRowItem(header, badge, dp(30), dp(30), 0, 7);
            TextView heading = title(name, 16);
            heading.setMaxLines(1);
            heading.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            heading.setAutoSizeTextTypeUniformWithConfiguration(10, 16, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            heading.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            header.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
            addBlock(this, header, 0, 0);

            count = label("", 13);
            count.setTextColor(MUTED);
            count.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            count.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            addBlock(this, count, 9, 0);
            setApplied(-1);
            setAvailable(false);
        }

        void setApplied(int value) {
            String text = value < 0 ? t("已应用 — 项", "— applied") : fmt("已应用 %d 项", "%d applied", value);
            count.setText(text);
            setContentDescription(name + " · " + text);
        }

        void setAvailable(boolean enabled) {
            setEnabled(enabled);
            count.setCompoundDrawablesRelative(null, null, buttonIcon(enabled ? R.drawable.ic_arrow : R.drawable.ic_lock, 15), null);
            setAlpha(enabled ? 1f : .80f);
        }

        @Override public CharSequence getAccessibilityClassName() { return Button.class.getName(); }
    }

    private SpannableString stacked(String title, String detail) {
        SpannableString text = new SpannableString(title + "\n" + detail);
        text.setSpan(new RelativeSizeSpan(.79f), title.length() + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new ForegroundColorSpan(MUTED), title.length() + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        text.setSpan(new StyleSpan(Typeface.NORMAL), title.length() + 1, text.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return text;
    }

    private Button utility(String name, int icon, Runnable action) {
        Button button = actionButton(name, action);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setMinHeight(dp(44));
        button.setMinimumHeight(dp(44));
        button.setBackground(ripple(shape(0x00ffffff, 13)));
        if (icon != 0) {
            button.setCompoundDrawablesRelative(buttonIcon(icon, 16), null, buttonIcon(R.drawable.ic_arrow, 14), null);
            button.setCompoundDrawablePadding(dp(8));
        }
        return button;
    }

    private Button folderOption(String name, String subtitle, int icon, int color, Runnable action) {
        Button button = actionButton(name, action);
        button.setText(stacked(name, subtitle));
        button.setTextSize(15);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setMinHeight(dp(57));
        button.setMinimumHeight(dp(57));
        button.setPadding(dp(10), dp(7), dp(10), dp(7));
        button.setCompoundDrawablesRelative(buttonIcon(icon, 22), null, buttonIcon(R.drawable.ic_arrow, 16), null);
        button.setCompoundDrawablePadding(dp(9));
        button.setBackground(ripple(outlined(color, 15, 0xffe6deef)));
        return button;
    }

    private void showPanel(Dialog dialog, LinearLayout content, boolean bottom, CharSequence accessibilityTitle) {
        ScrollView scroller = new ScrollView(this);
        scroller.setVerticalScrollBarEnabled(false);
        scroller.setBackground(panel(0xfffdfbff, 28));
        scroller.setClipToOutline(true);
        scroller.addView(content, new ScrollView.LayoutParams(-1, -2));
        dialog.setContentView(scroller);
        dialog.setCanceledOnTouchOutside(bottom);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(android.graphics.Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(.34f);
            window.setGravity(bottom ? Gravity.BOTTOM : Gravity.CENTER);
            window.setTitle(accessibilityTitle);
        }
        dialog.show();
        if (window != null) {
            int maxWidth = getResources().getDisplayMetrics().widthPixels - dp(32);
            window.setLayout(bottom ? -1 : Math.min(maxWidth, dp(430)), -2);
        }
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    private GradientDrawable outlined(int color, int radius, int line) {
        GradientDrawable shape = shape(color, radius);
        shape.setStroke(dp(1), line);
        return shape;
    }

    private GradientDrawable panel(int color, int radius) {
        return outlined(color, radius, 0xffffffff);
    }

    private RippleDrawable ripple(Drawable fill) {
        return new RippleDrawable(ColorStateList.valueOf(0x22634c9c), fill, shape(0xffffffff, 14));
    }

    private void markSelected(View item, boolean checked) {
        item.setBackground(checked ? outlined(0xfffffbff, 19, 0xffcdbcee) : panel(SURFACE, 19));
    }

    private void styleTab(Button button, boolean selected) {
        button.setMinHeight(dp(44));
        button.setMinimumHeight(dp(44));
        button.setPadding(dp(3), 0, dp(3), 0);
        button.setBackground(ripple(shape(selected ? LAVENDER : 0x00ffffff, 12)));
    }

    private void style(Button button, boolean primary) {
        int[][] states = {{-android.R.attr.state_enabled}, {}};
        button.setTextColor(new ColorStateList(states, new int[] {0xff66677d, primary ? 0xff30265b : INK}));
        GradientDrawable gradient = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[] {0xffbee9ef, 0xffdacbfa});
        gradient.setCornerRadius(dp(14));
        StateListDrawable fill = new StateListDrawable();
        fill.addState(states[0], shape(0xffefedf5, 14));
        fill.addState(states[1], primary ? gradient : shape(0xfff3effa, 14));
        button.setBackground(ripple(fill));
    }

    private void projectInfo() {
        if (running) return;
        Dialog dialog = new Dialog(this);
        LinearLayout content = vertical();
        content.setPadding(dp(18), dp(14), dp(18), dp(16));
        LinearLayout head = row();
        String heading = t("更新中心", "Update Center");
        head.addView(title(heading, 22), new LinearLayout.LayoutParams(0, -2, 1));
        head.addView(iconButton(R.drawable.ic_close, t("关闭", "Close"), dialog::dismiss),
                new LinearLayout.LayoutParams(dp(44), dp(44)));
        addBlock(content, head, 0, 10);
        addBlock(content, folderOption("BD2 Swap & Uncensor  " + updates.currentVersion(),
                t("检查应用更新", "Check for app updates"), R.drawable.ic_external, LAVENDER, () -> {
                    dialog.dismiss();
                    updates.check(true);
                }), 0, 10);
        if (resources != null && listPage != null) {
            addBlock(content, folderOption(t("资源版本 · ", "Resources · ") + revisionName(loadedRevision),
                    t("检查皮肤配置和差分更新", "Check rules and patches"), R.drawable.ic_folder, 0xffe2f5f4, () -> {
                        dialog.dismiss();
                        checkResources(true);
                    }), 0, 8);
            if (loadedRevision > 0) {
                addBlock(content, actionButton(t("回退资源至 ", "Roll back to ") + revisionName(resources.previousRevision()),
                        () -> { dialog.dismiss(); confirmResources(null); }), 0, 6);
            }
            TextView tip = label(t("资源更新或回退只改变本应用的配置和补丁。已写入游戏的内容保持不变。",
                    "Updates and rollbacks only change this app’s rules and patches. Existing game files stay as they are."), 13);
            tip.setTextColor(MUTED);
            addBlock(content, tip, 4, 10);
        }
        addBlock(content, actionButton(t("打开 GitHub", "Open GitHub"), this::openProject), 0, 8);
        TextView free = label(sharing() + t("，请勿花钱购买。", ". Please do not pay for it."), 12);
        free.setGravity(Gravity.CENTER);
        free.setTextColor(MUTED);
        addBlock(content, free, 0, 0);
        showPanel(dialog, content, false, heading);
    }

    private String revisionName(int revision) {
        return revision == 0 ? t("内置", "Bundled") : "R" + revision;
    }

    private void checkResources(boolean manual) {
        if (resources == null || isDestroyed() || isFinishing() || switchingResources) return;
        if (manual) Toast.makeText(this, t("正在检查资源更新…", "Checking resources…"), Toast.LENGTH_SHORT).show();
        if (checkingResources) {
            if (manual) showCheckResult = true;
            return;
        }
        checkingResources = true;
        showCheckResult = manual;
        new Thread(() -> {
            ResourceStore.Plan plan = null;
            String result;
            try {
                plan = resources.plan(ResourceHttp.manifest());
                result = t("当前没有可用的资源更新。", "No resource updates available.");
            } catch (ResourceStore.Incompatible needsApp) {
                result = t("请先更新到兼容的完整 APK，再检查资源。", "Update to a compatible full APK first.");
            } catch (SecurityException | java.security.GeneralSecurityException | org.json.JSONException invalid) {
                result = t("资源清单验证失败，已保留当前版本。", "Resource manifest verification failed. Current version kept.");
            } catch (Exception offline) {
                result = t("暂时无法检查 GitHub 资源清单，当前资源仍可离线使用。",
                        "Cannot check the GitHub manifest. Current resources still work offline.");
            }
            ResourceStore.Plan available = plan;
            String message = result;
            runOnUiThread(() -> {
                checkingResources = false;
                if (isFinishing() || isDestroyed()) return;
                if (available == null) {
                    if (showCheckResult) Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                } else if (running || !hasWindowFocus()) {
                    updateButton.setText(t("更新 ·", "Update ·"));
                } else confirmResources(available);
            });
        }, "bd2-resource-check").start();
    }

    private void confirmResources(ResourceStore.Plan plan) {
        if (checkingResources) {
            Toast.makeText(this, t("正在检查资源，请稍候再试。", "Checking resources. Try again shortly."), Toast.LENGTH_SHORT).show();
            return;
        }
        boolean rollback = plan == null;
        String heading = rollback ? t("回退资源", "Roll Back Resources") : t("发现资源更新", "Resource Update Available");
        String version = revisionName(loadedRevision) + "  →  " +
                revisionName(rollback ? resources.previousRevision() : plan.target.revision);
        Dialog dialog = new Dialog(this);
        LinearLayout content = vertical();
        content.setPadding(dp(20), dp(20), dp(20), dp(18));
        addBlock(content, title(heading, 22), 0, 10);
        addBlock(content, title(version, 16), 0, 6);
        if (!rollback) {
            String amount = String.format(Locale.ROOT, "%.2f MB", plan.bytes / 1048576.0);
            if (plan.bytes < 1048576) amount = ((plan.bytes + 1023) / 1024) + " KB";
            addBlock(content, label(fmt("需下载 %d 个文件，共 %s", "%d files to download · %s",
                    plan.needed.size(), amount), 14), 0, 10);
            addBlock(content, label(t(plan.target.notes, plan.target.english), 15), 0, 14);
        }
        TextView info = label(t("切换后需重新读取手机状态。未应用的勾选会清空，游戏文件不会被修改。",
                "Read phone status again after switching. Pending selections will clear. Game files will stay unchanged."), 13);
        info.setTextColor(MUTED);
        addBlock(content, info, 0, 16);
        LinearLayout buttons = row();
        buttons.addView(actionButton(t("稍后", "Later"), dialog::dismiss));
        Button apply = actionButton(rollback ? t("确认回退", "Roll Back") : t("立即更新", "Update Now"), () -> {
            dialog.dismiss();
            switchResources(plan);
        });
        style(apply, true);
        buttons.addView(apply);
        addBlock(content, buttons, 0, 0);
        showPanel(dialog, content, false, heading);
    }

    private boolean switchingResources;

    private void switchResources(ResourceStore.Plan plan) {
        if (running || checkingResources) return;
        switchingResources = running = true;
        updateControls();
        Dialog dialog = new Dialog(this);
        dialog.setCancelable(false);
        LinearLayout body = vertical();
        body.setPadding(dp(20), dp(18), dp(20), dp(18));
        TextView progress = title(t("正在校验资源…", "Verifying resources…"), 16);
        addBlock(body, progress, 0, 8);
        android.widget.ProgressBar bar = new android.widget.ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        addBlock(body, bar, 0, 0);
        showPanel(dialog, body, false, progress.getText());
        new Thread(() -> {
            String error = null;
            try {
                if (plan == null) resources.rollback();
                else resources.install(plan, ResourceHttp::download, new ResourceStore.Progress() {
                    int last = -1;
                    @Override public void bytes(long done, long total) {
                        int percent = (int) (done * 100 / total);
                        if (last == percent) return;
                        last = percent;
                        runOnUiThread(() -> {
                            bar.setProgress(percent);
                            progress.setText(percent >= 100 ? t("正在校验资源…", "Verifying resources…")
                                    : t("正在下载资源 ", "Downloading resources ") + percent + "%");
                        });
                    }
                });
            } catch (Exception failure) {
                diagnostics.start("更新应用资源");
                diagnostics.failure("资源切换失败", failure);
                diagnostics.finish();
                error = Troubleshooting.classify("", failure) == Troubleshooting.SPACE
                        ? t("存储空间不足，请腾出空间。", "Free up some storage space.")
                        : t("下载或校验失败，已保留原有资源。请检查网络后重试。",
                            "Download or verification failed. Previous resources kept. Check your connection and retry.");
            }
            String message = error;
            runOnUiThread(() -> {
                switchingResources = running = false;
                if (isFinishing() || isDestroyed()) return;
                dialog.dismiss();
                if (message == null) {
                    Toast.makeText(this, t("资源已切换，请重新读取手机状态。", "Resources switched. Read phone status again."), Toast.LENGTH_LONG).show();
                    recreate();
                } else {
                    updateControls();
                    new AlertDialog.Builder(this).setTitle(t("未切换资源", "Resources Unchanged")).setMessage(message)
                            .setNegativeButton(t("关闭", "Close"), null)
                            .setNeutralButton(t("查看日志", "View Log"), (d, w) -> showErrorLog())
                            .setPositiveButton(t("重试", "Retry"), (d, w) -> {
                                if (plan == null) confirmResources(null); else checkResources(true);
                            }).show();
                }
            });
        }, "bd2-resource-install").start();
    }

    private void openProject() {
        try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(UpdateCheck.PROJECT))); }
        catch (android.content.ActivityNotFoundException missing) {
            Toast.makeText(this, t("没有可打开项目链接的浏览器。", "No browser is available to open the project link."), Toast.LENGTH_LONG).show();
        }
    }

    private TextView label(String text, int size) {
        TextView value = new TextView(this);
        value.setText(text);
        value.setTextSize(size);
        value.setTextColor(INK);
        return value;
    }

    private String variantName(SkinVariant variant) {
        return language.english ? englishVariantName(variant.label) : variant.label;
    }

    static String[] scanLabel(String name, boolean english) {
        String separator = english ? " · " : " ";
        int split = english ? name.lastIndexOf(separator) : name.indexOf(separator);
        String costume = split > 0 ? name.substring(0, split) : name;
        String detail = split > 0 ? name.substring(split + separator.length()) : (english ? "Checking files" : "校验资源");
        String heading = english ? "Checking " + costume : "正在处理 " + costume.replace("·", " · ");
        return new String[]{heading, detail};
    }

    private String englishVariantName(String label) {
        if (englishVariants == null) return label;
        int separator = label.indexOf(' ');
        if (separator < 0) return label;
        String costume = label.substring(0, separator);
        String resource = label.substring(separator + 1);
        if (resource.equals("立绘")) resource = "Illustration";
        else if (resource.equals("技能动画")) resource = "Skill animation";
        else if (resource.startsWith("互动")) resource = "Interaction" + resource.substring("互动".length());
        else if (resource.startsWith("视频通话")) resource = "Video call" + resource.substring("视频通话".length());
        return englishVariants.optString(costume, costume) + " · " + resource;
    }

    private String variantLabel(SkinVariant variant) {
        return variantName(variant)
                + (!variant.pristine ? t("  · 需此前底包", " · Requires the earlier base resource") : "");
    }

    private String swapBadge(boolean old) { return old ? t("旧版待迁移", "Migration needed") : t("已替换", "Swapped"); }
    private String sharing() { return t("免费分享", "Free to share"); }
    private String t(String chinese, String english) { return language.text(chinese, english); }
    private String fmt(String chinese, String english, Object... values) {
        return String.format(Locale.ROOT, t(chinese, english), values);
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    private interface Operation { String run() throws Exception; }
}
