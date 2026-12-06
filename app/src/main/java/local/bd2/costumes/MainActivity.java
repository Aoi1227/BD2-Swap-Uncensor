package local.bd2.costumes;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.text.InputType;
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
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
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
import java.util.function.Consumer;
import org.json.JSONArray;
import org.json.JSONObject;

public final class MainActivity extends Activity {
    private static final int INK = 0xfff0f5ef;
    private static final int MUTED = 0xffb3c3bc;
    private static final int ACCENT = 0xff9af1d0;
    private static final int SURFACE = 0xff172721;
    private static final int BACKGROUND = 0xff101b17;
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
    private TextView status, selectionCount;
    private LinearLayout checklist, variantList, subTabs, selectionBar, actions;
    private ScrollView scroll;
    private Button restore, restoreAll, readStatus, applyButton, cancelButton, swapMode, variantMode;
    private Button errorLog, chooseDirectory;
    private Button languageButton;
    private int category = -1;
    private boolean variantTab;
    private boolean running;
    private boolean catalogRead, variantsRead;
    private boolean deviceRead, noticeAccepted, readAttempted;
    private boolean legacyLoaded;
    private UpdateCheck updates;
    private DiagnosticLog diagnostics;
    private UiLanguage language;
    private JSONObject englishGroups, englishVariants;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(16), dp(10), dp(16), dp(8));
        page.setBackgroundColor(BACKGROUND);
        getWindow().setStatusBarColor(BACKGROUND);
        getWindow().setNavigationBarColor(BACKGROUND);
        setContentView(page);

        language = new UiLanguage(this);
        updates = new UpdateCheck(this, language);
        diagnostics = new DiagnosticLog(getFilesDir(), diagnosticEnvironment());
        readAttempted = state != null && state.getBoolean("readAttempted");
        LinearLayout masthead = row();
        TextView heading = label(getApplicationInfo().loadLabel(getPackageManager()).toString(), 21);
        heading.setTypeface(null, Typeface.BOLD);
        masthead.addView(heading, new LinearLayout.LayoutParams(0, -2, 1));
        Button project = headerButton(t("更新", "Update"), this::projectInfo);
        controls.add(project);
        project.setEnabled(false);
        masthead.addView(project, new LinearLayout.LayoutParams(-2, -2));
        languageButton = headerButton(t("EN", "中文"), () -> {
            language.toggle();
            recreate();
        });
        languageButton.setContentDescription(t("切换为英文", "Switch to Chinese"));
        LinearLayout.LayoutParams languageSpace = new LinearLayout.LayoutParams(-2, -2);
        languageSpace.setMarginStart(dp(6));
        masthead.addView(languageButton, languageSpace);
        page.addView(masthead);
        TextView sharingLabel = label(sharing(), 13);
        sharingLabel.setTextColor(ACCENT);
        sharingLabel.setPadding(0, 0, 0, dp(10));
        page.addView(sharingLabel);
        LinearLayout device = vertical();
        device.setPadding(dp(12), dp(6), dp(12), dp(8));
        device.setBackground(shape(SURFACE, 14));
        readStatus = button(t("读取手机状态", "Read Phone Status"), this::readDevice);
        style(readStatus, true);
        device.addView(readStatus, new LinearLayout.LayoutParams(-1, -2));
        status = label(t("请先启动 Shizuku，再读取手机状态。", "Start Shizuku, then read your phone status."), 13);
        status.setTextColor(MUTED);
        status.setPadding(0, dp(6), 0, 0);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        device.addView(status);
        chooseDirectory = actionButton(t("选择游戏目录", "Choose Game Folder"), this::browseGameDirectories);
        chooseDirectory.setVisibility(View.GONE);
        device.addView(chooseDirectory, new LinearLayout.LayoutParams(-1, -2));
        errorLog = actionButton(t("报错日志", "Error Log"), this::showErrorLog);
        device.addView(errorLog, new LinearLayout.LayoutParams(-1, -2));
        updateLogButton();
        page.addView(device);
        readStatus.setEnabled(false);
        try {
            if (language.english) {
                JSONObject english = new JSONObject(readAsset("labels-en.json"));
                englishGroups = english.getJSONObject("groups");
                englishVariants = english.getJSONObject("variants");
            }
            patch = new CatalogPatch(readAsset("groups.json"));
            migration = new CatalogMigration(patch, new CatalogPatch(readAsset("groups-2.0.2.json")),
                    new CatalogPatch(readAsset("legacy-groups.json")));
            try {
                JSONArray list = new JSONArray(readAsset("variants.json"));
                for (int i = 0; i < list.length(); i++) variants.add(new SkinVariant(list.getJSONObject(i)));
                if (language.english) variants.sort(Comparator.comparing(this::variantName, String.CASE_INSENSITIVE_ORDER));
                else SkinVariant.sortByCharacter(variants);
            } catch (java.io.FileNotFoundException absent) {
                // The source edition can be built with the catalog tools alone.
            }
            link = new ShizukuLink(this, diagnostics, language);
            String path = getPreferences(MODE_PRIVATE).getString("gameDirectory", GameDirectory.DEFAULT);
            phone = new PhoneCatalog(getFilesDir(), link, diagnostics, path);
        } catch (Exception failure) {
            status.setText(t("读取补丁失败：", "Could not load patches: ") + language.error(failure.getMessage()));
            diagnostics.start("初始化 App");
            diagnostics.failure("无法初始化资源规则", failure);
            diagnostics.finish();
            readAttempted = true;
            updateLogButton();
            return;
        }

        LinearLayout modes = row();
        modes.setPadding(0, dp(8), 0, dp(4));
        swapMode = button(t("皮肤替换", "Costume Swap"), () -> showTab(category < 0 ? 0 : category, false));
        variantMode = button(t("皮肤反和谐", "Uncensor"), this::openVariants);
        modes.addView(swapMode);
        modes.addView(variantMode);
        page.addView(modes);

        subTabs = row();
        subTabs.setPadding(0, 0, 0, dp(4));
        String[] tabNames = {t("皮肤替换", "Costume Swap"), t("技能动画替换", "Skill Animations"), t("大厅 CG 替换", "Lobby CG")};
        for (int i = 0; i < SECTIONS.length; i++) {
            int tab = i;
            Button item = button(tabNames[i], () -> showTab(tab, false));
            tabs.add(item);
            subTabs.addView(item);
        }
        page.addView(subTabs);

        selectionBar = row();
        selectionCount = label("", 13);
        selectionCount.setTextColor(MUTED);
        selectionBar.addView(selectionCount, new LinearLayout.LayoutParams(0, -2, 1));
        selectionBar.addView(button(t("全选", "Select All"), () -> select(true)), new LinearLayout.LayoutParams(-2, -2));
        selectionBar.addView(button(t("清空选择", "Clear"), () -> select(false)), new LinearLayout.LayoutParams(-2, -2));
        page.addView(selectionBar);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout lists = vertical();
        checklist = vertical();
        for (CatalogPatch.Group group : patch.groups) {
            boolean lobby = "lobby".equals(group.category);
            JSONArray names = englishGroups == null ? null : englishGroups.optJSONArray(group.id);
            String character = names == null ? group.character : names.optString(0, group.character);
            String original = names == null ? group.base : names.optString(1, group.base);
            String costume = names == null ? group.costume : names.optString(2, group.costume);
            String pairingText = lobby ? costume : original + "  ↔  " + costume;
            LinearLayout card = vertical();
            card.setPadding(dp(8), 0, dp(8), dp(8));
            card.setBackground(shape(0xe5192b24, 12));
            LinearLayout main = row();
            CheckBox item = checkbox(character);
            item.setContentDescription(character + ", " + pairingText);
            item.setTypeface(null, Typeface.BOLD);
            checks.add(item);
            main.addView(item, new LinearLayout.LayoutParams(0, -2, 1));
            TextView badge = label("", 12);
            badge.setTextColor(ACCENT);
            main.addView(badge, new LinearLayout.LayoutParams(-2, -2));
            badges.add(badge);
            card.addView(main);
            TextView pairing = label(pairingText, 14);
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
            CheckBox box = checkbox(variantLabel(variant));
            variantChecks.add(box);
            variantList.addView(box);
        }
        lists.addView(checklist);
        lists.addView(variantList);
        scroll.addView(lists);
        FrameLayout listArea = new FrameLayout(this);
        listArea.setBackground(new ShareWatermark(getResources().getDisplayMetrics().density, sharing()));
        listArea.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        page.addView(listArea, new LinearLayout.LayoutParams(-1, 0, 1));

        actions = row();
        applyButton = button(t("应用所选", "Apply Selected"), () -> change(true));
        cancelButton = button(t("取消所选对调", "Undo Selected Swaps"), () -> change(false));
        actions.addView(applyButton);
        actions.addView(cancelButton);
        page.addView(actions);
        LinearLayout recovery = row();
        restore = button(t("撤销上次索引写入", "Undo Last Catalog Write"), () -> work(t("正在检查备份并恢复…", "Checking the backup and restoring\u2026"), this::restore));
        recovery.addView(restore);
        restoreAll = button(t("一键恢复游戏资源", "Restore Game Resources"), () -> work(t("正在恢复本工具管理的游戏资源…", "Restoring game resources managed by this app\u2026"), this::restoreAll));
        recovery.addView(restoreAll);
        page.addView(recovery);
        noticeAccepted = state != null && state.getBoolean("noticeAccepted");
        restoreInterface(state);
        if (!noticeAccepted) showStartupNotice();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putBoolean("noticeAccepted", noticeAccepted);
        state.putBoolean("readAttempted", readAttempted);
        state.putBoolean("deviceRead", deviceRead);
        state.putBoolean("catalogRead", catalogRead);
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
        LinearLayout body = vertical();
        body.setPadding(dp(20), dp(6), dp(20), dp(10));
        TextView warning = label(t("修改游戏客户端资源可能违反游戏服务条款，游戏方可能限制登录或封停账号。请自行决定是否使用。\n\n", "Modifying game resources may violate the game's terms of service. The publisher may restrict or ban your account. Use at your discretion.\n\n")
                + t("目前仅验证了从 Google Play 下载的《棕色尘埃 2》安卓客户端。其他第三方应用商店或加速器下载的版本尚未验证。\n\n", "The Google Play release of Brown Dust 2 for Android is the only distribution tested so far. Builds from other app stores or game boosters have not been tested.\n\n")
                + t("本工具免费分享，请勿花钱购买。", "This tool is free. Please do not pay for it."), 15);
        body.addView(warning);
        TextView url = label(UpdateCheck.PROJECT, 13);
        url.setTextColor(ACCENT);
        url.setPadding(0, dp(8), 0, dp(10));
        body.addView(url);

        ScrollView content = new ScrollView(this);
        content.addView(body);
        AlertDialog notice = new AlertDialog.Builder(this)
                .setTitle(t("封号风险与免费分享", "Account Risk and Free Distribution"))
                .setView(content)
                .setCancelable(false)
                .create();
        LinearLayout decisions = row();
        decisions.addView(actionButton(t("跳转 GitHub", "Open GitHub"), this::openProject));
        Button agree = actionButton(t("我已了解", "I Understand"), () -> {
            noticeAccepted = true;
            notice.dismiss();
            updates.check(false);
        });
        style(agree, true);
        decisions.addView(agree);
        body.addView(decisions);
        Button decline = actionButton(t("我不了解", "Exit"), () -> {
            notice.dismiss();
            finishAndRemoveTask();
        });
        LinearLayout.LayoutParams bottom = new LinearLayout.LayoutParams(-1, -2);
        bottom.topMargin = dp(8);
        body.addView(decline, bottom);
        notice.show();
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
        selector.setMinimumHeight(dp(48));
        controls.add(selector);
        field.addView(selector, new LinearLayout.LayoutParams(-2, -2));
        card.addView(field);
        return selector;
    }

    private void showTab(int tab, boolean settings) {
        category = tab;
        variantTab = settings;
        boolean swapping = !settings && tab >= 0;
        swapMode.setSelected(swapping);
        variantMode.setSelected(settings);
        style(swapMode, swapping);
        style(variantMode, settings);
        subTabs.setVisibility(swapping ? View.VISIBLE : View.GONE);
        for (int i = 0; i < tabs.size(); i++) {
            tabs.get(i).setSelected(i == tab);
            style(tabs.get(i), i == tab);
        }
        checklist.setVisibility(swapping ? View.VISIBLE : View.GONE);
        variantList.setVisibility(settings ? View.VISIBLE : View.GONE);
        selectionBar.setVisibility(swapping || settings ? View.VISIBLE : View.GONE);
        actions.setVisibility(swapping || settings ? View.VISIBLE : View.GONE);
        restore.setVisibility(swapping ? View.VISIBLE : View.GONE);
        applyButton.setText(settings ? t("安装所选差分", "Install Selected Patches") : t("应用所选", "Apply Selected"));
        style(applyButton, true);
        cancelButton.setText(settings ? t("恢复所选资源", "Restore Selected Resources") : t("恢复所选", "Restore Selected"));
        if (deviceRead) {
            boolean read = settings ? variantsRead : catalogRead;
            status.setText(read ? (legacyLoaded && !settings ? t("已读取旧版对调，写入时可迁移。", "Legacy swaps detected. You can migrate them when you apply changes.") : t("已读取设备。写入前请关闭游戏。", "Phone status read. Close the game before applying changes."))
                    : t("本类资源未校验通过，请读取手机状态。", "These resources are not verified. Read your phone status."));
        }
        for (int i = 0; i < cards.size(); i++) {
            cards.get(i).setVisibility(swapping && inCategory(i) ? View.VISIBLE : View.GONE);
        }
        scroll.scrollTo(0, 0);
        updateControls();
    }

    private void openVariants() {
        showTab(category, true);
        if (!variantsRead) readDevice();
    }

    private void readDevice() { readDevice(true); }

    private void readDevice(boolean offerDirectory) {
        readAttempted = true;
        Operation read = variantTab ? this::showVariants : this::showState;
        List<String> directories = new ArrayList<>();
        work(t("正在检查游戏文件…", "Checking game files\u2026"), () -> {
            try {
                return read.run();
            } catch (PhoneCatalog.ResourceReadException failure) {
                if (offerDirectory) {
                    try { directories.addAll(Arrays.asList(phone.findGameDirectories())); }
                    catch (Exception unavailable) { diagnostics.failure("无法查找游戏目录", unavailable); }
                }
                throw failure;
            } finally { deviceRead = true; }
        }, failure -> {
            if (offerDirectory && failure instanceof PhoneCatalog.ResourceReadException) showDirectoryPicker(directories);
        });
    }

    private void browseGameDirectories() {
        List<String> directories = new ArrayList<>();
        work(t("正在查找游戏目录…", "Looking for game folders\u2026"), () -> {
            directories.addAll(Arrays.asList(phone.findGameDirectories()));
            return t("请选择实际使用的游戏数据目录。", "Choose the folder used by your game installation.");
        }, failure -> showDirectoryPicker(directories));
    }

    private void showDirectoryPicker(List<String> directories) {
        String defaultPath = GameDirectory.DEFAULT.substring("/sdcard/".length());
        LinearLayout content = vertical();
        content.setPadding(dp(20), dp(8), dp(20), dp(8));
        TextView instructions = label(t(
                "请选择包含 com.unity.addressables 文件夹的游戏 files 目录。普通安装通常在：\n" + defaultPath
                        + "\n如果游戏装在加速器里，选择其中游戏包名下的 files 文件夹。",
                "Choose the game's files folder that contains com.unity.addressables. For a standard install, look under:\n"
                        + defaultPath + "\nIf a game booster hosts the game, choose files under the game's package inside the booster."), 13);
        instructions.setPadding(0, 0, 0, dp(10));
        content.addView(instructions);

        ScrollView body = new ScrollView(this);
        body.addView(content);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(t("选择游戏目录", "Choose Game Folder"))
                .setView(body)
                .setNegativeButton(t("取消", "Cancel"), null)
                .setPositiveButton(t("输入或粘贴路径", "Enter or Paste Path"), (sheet, which) -> showDirectoryInput())
                .create();
        if (directories.isEmpty()) {
            content.addView(label(t("未找到可直接选择的目录。可以粘贴路径后重试。",
                    "No folders were found. You can paste a path and retry."), 13));
        }
        for (String path : directories) {
            Button choice = actionButton(path, () -> {
                dialog.dismiss();
                selectGameDirectory(path);
            });
            choice.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            choice.setPadding(dp(10), dp(6), dp(10), dp(6));
            LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(-1, -2);
            row.topMargin = dp(6);
            content.addView(choice, row);
        }
        if (!GameDirectory.DEFAULT.equals(phone.gameDirectory()) && !directories.contains(GameDirectory.DEFAULT)) {
            content.addView(actionButton(t("使用默认目录", "Use Default Folder"), () -> {
                dialog.dismiss();
                selectGameDirectory(GameDirectory.DEFAULT);
            }), new LinearLayout.LayoutParams(-1, -2));
        }
        dialog.show();
    }

    private void showDirectoryInput() {
        LinearLayout content = vertical();
        content.setPadding(dp(20), dp(8), dp(20), dp(4));
        content.addView(label(t("可粘贴游戏包名目录或其 files 子目录的完整路径。",
                "Paste the path to the game's package folder or its files subfolder."), 13));
        EditText path = new EditText(this);
        path.setSingleLine(true);
        path.setTextDirection(View.TEXT_DIRECTION_LTR);
        path.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        path.setHint(GameDirectory.DEFAULT);
        content.addView(path, new LinearLayout.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(t("输入游戏目录", "Enter Game Folder"))
                .setView(content)
                .setNegativeButton(t("取消", "Cancel"), null)
                .setPositiveButton(t("重新读取", "Read Again"), null)
                .create();
        dialog.setOnShowListener(sheet -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            try {
                String resolved = GameDirectory.parse(path.getText().toString()).path;
                dialog.dismiss();
                selectGameDirectory(resolved);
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
            getPreferences(MODE_PRIVATE).edit().putString("gameDirectory", path).apply();
            deviceRead = catalogRead = variantsRead = legacyLoaded = false;
            for (TextView badge : badges) badge.setText("");
            for (int i = 0; i < variants.size(); i++) variantChecks.get(i).setText(variantLabel(variants.get(i)));
        }
        readDevice(false);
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
        return category >= 0 && patch.groups.get(index).category.equals(SECTIONS[category]);
    }

    private void updateControls() {
        boolean enabled = deviceRead && !running;
        for (View view : controls) view.setEnabled(enabled);
        readStatus.setEnabled(!running);
        languageButton.setEnabled(!running);
        variantMode.setEnabled(enabled && !variants.isEmpty());
        countSelection();
        restore.setEnabled(enabled && catalogRead);
        restoreAll.setEnabled(enabled && (catalogRead || variantsRead));
        chooseDirectory.setVisibility(deviceRead ? View.VISIBLE : View.GONE);
        chooseDirectory.setEnabled(enabled);
        updateLogButton();
    }

    private void updateLogButton() {
        boolean available = readAttempted && diagnostics.latest() != null;
        errorLog.setVisibility(available ? View.VISIBLE : View.GONE);
        errorLog.setEnabled(available && !running);
    }

    private void select(boolean selected) {
        if (variantTab) {
            for (CheckBox box : variantChecks) box.setChecked(selected);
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
        if (count == 0) { status.setText(t("请先勾选至少一组服装。", "Select at least one costume pair.")); return; }
        int[][] wanted = new int[checks.size()][];
        for (int i = 0; i < wanted.length; i++) {
            List<Spinner> selectors = cgSelectors.get(i);
            wanted[i] = new int[selectors.size()];
            for (int j = 0; j < selectors.size(); j++) wanted[i][j] = selectors.get(j).getSelectedItemPosition();
        }
        work(t("正在读取索引…", "Reading the resource catalog\u2026"), () -> {
            phone.read();
            byte[] catalog = Files.readAllBytes(phone.current.toPath());
            String from = CatalogPatch.hash(catalog);
            CatalogMigration.State state = migration.inspect(catalog);
            boolean migrated = state.rules != patch;
            if (migrated && !allowMigration) {
                throw new java.io.IOException(t("检测到旧版对调，请重新读取手机状态后确认迁移。", "Legacy swaps detected. Read your phone status again to confirm migration."));
            }
            boolean[] installed = migration.convert(catalog, state);
            int changed = 0;
            for (int i = 0; i < selected.length; i++) {
                if (!selected[i]) continue;
                boolean changeSegment = swap && !Arrays.equals(wanted[i], patch.cgChoices(catalog, i));
                if (installed[i] == swap && !changeSegment) continue;
                patch.setGroup(catalog, i, swap, wanted[i]);
                changed++;
            }
            if (changed == 0 && !migrated) { updateLabels(installed, catalog, false); return t("所选资源已经是目标状态。", "The selected resources are already in the requested state."); }
            boolean[] result = patch.inspect(catalog);
            Files.write(phone.next.toPath(), catalog);
            phone.apply(from, CatalogPatch.hash(catalog));
            legacyLoaded = false;
            updateLabels(result, catalog, migrated);
            return (migrated ? t("旧版对调已迁移。", "Legacy swaps migrated. ") : "")
                    + (swap ? fmt("已替换 %d 项，校验通过。", "Swapped and verified %d item(s).", changed)
                    : fmt("已恢复 %d 项，校验通过。", "Restored and verified %d item(s).", changed));
        });
    }

    private String showVariants() throws Exception {
        variantsRead = false;
        link.connect();
        int installed = 0, unknown = 0, readable = 0;
        PhoneCatalog.ResourceReadException firstReadFailure = null;
        for (int i = 0; i < variants.size(); i++) {
            SkinVariant row = variants.get(i);
            try {
                phone.read(row.path);
                readable++;
                String current = PhoneCatalog.hash(phone.current);
                if (current.equals(row.after)) { installed++; variantStatus(i, t("已安装", "Installed")); }
                else if (row.previous.containsKey(current)) variantStatus(i, t("已装旧差分，可升级", "Legacy patch installed. Update available."));
                else if (current.equals(row.before)) variantStatus(i, t("可安装", "Ready to install"));
                else if (isOfficial(row)) variantStatus(i, t("官方原版，差分待适配", "Original resource. A compatible patch is needed."));
                else {
                    unknown++;
                    variantStatus(i, t("版本不符", "Version mismatch"));
                    diagnostics.failure("资源底包不匹配 · " + row.label, null);
                }
            } catch (Exception error) {
                if (firstReadFailure == null && error instanceof PhoneCatalog.ResourceReadException) {
                    firstReadFailure = (PhoneCatalog.ResourceReadException) error;
                }
                unknown++;
                diagnostics.failure("资源读取失败 · " + row.label, error);
                variantStatus(i, t("读取失败", "Read failed"));
            }
        }
        variantsRead = readable != 0;
        if (!variantsRead && firstReadFailure != null) throw firstReadFailure;
        return fmt("已安装 %d / %d 项。", "Installed: %d of %d.", installed, variants.size())
                + (unknown == 0 ? "" : fmt(" 有 %d 项资源不可用或版本不符。",
                " %d item(s) are unavailable or have a version mismatch.", unknown));
    }

    private void changeVariants(boolean install) {
        List<Integer> selected = new ArrayList<>();
        for (int i = 0; i < variantChecks.size(); i++) if (variantChecks.get(i).isChecked()) selected.add(i);
        if (selected.isEmpty()) { status.setText(t("请先勾选至少一个资源项。", "Select at least one resource.")); return; }
        work(install ? t("正在核验并安装所选差分…", "Verifying and installing selected patches\u2026") : t("正在核验并恢复所选资源…", "Verifying and restoring selected resources\u2026"), () -> {
            VariantResult result = processVariants(selected, install, false);
            return fmt("成功 %d 项，已有 %d 项处于目标状态，跳过或失败 %d 项。",
                    "Changed: %d. Already in the requested state: %d. Skipped or failed: %d.",
                    result.changed, result.already, result.problems.size());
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
                    variantStatus(index, t("已是官方原版", "Already original"));
                    continue;
                }
                String from = PhoneCatalog.hash(phone.current);
                String expected = install ? row.before : row.after;
                String target = install ? row.after : row.before;
                String mark = install ? t("已安装", "Installed") : t("已恢复", "Restored");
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
                diagnostics.failure("资源处理失败 · " + row.label, failure);
                String detail = language.error(failure.getMessage());
                variantStatus(index, detail == null ? t("操作失败", "Operation failed") : detail);
                result.problems.add(variantName(row));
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
            CatalogMigration.State state = migration.inspect(catalog);
            String from = CatalogPatch.hash(catalog);
            int restored = state.restore(catalog);
            boolean[] result = patch.inspect(catalog);
            if (restored != 0) {
                Files.write(phone.next.toPath(), catalog);
                phone.apply(from, CatalogPatch.hash(catalog));
            }
            catalogRead = true;
            legacyLoaded = false;
            updateLabels(result, catalog, true);
            catalogResult = fmt("已恢复 %d 项索引替换", "Restored %d catalog change(s)", restored);
        } catch (Exception failure) {
            diagnostics.failure("恢复游戏资源索引失败", failure);
            catalogResult = t("服装索引未恢复：", "Could not restore the costume catalog: ") + language.error(failure.getMessage());
        }
        if (variants.isEmpty()) return catalogResult + t("。", ".");
        List<Integer> all = new ArrayList<>();
        for (int i = 0; i < variants.size(); i++) all.add(i);
        VariantResult result = processVariants(all, false, true);
        String summary = catalogResult + fmt("。皮肤差分恢复 %d 项，已是原版 %d 项。",
                ". Patches restored: %d. Already original: %d.", result.changed, result.already);
        if (!result.problems.isEmpty()) {
            runOnUiThread(() -> new android.app.AlertDialog.Builder(this).setTitle(t("未恢复的皮肤资源", "Resources That Could Not Be Restored"))
                    .setMessage(String.join("\n", result.problems)).setPositiveButton(t("知道了", "OK"), null).show());
            summary += fmt(" 另有 %d 项未恢复。", " %d item(s) could not be restored.", result.problems.size());
        }
        return summary;
    }

    private void variantStatus(int index, String detail) {
        runOnUiThread(() -> variantChecks.get(index).setText(variantLabel(variants.get(index)) + "  ·  " + detail));
    }

    private String showState() throws Exception {
        catalogRead = false;
        legacyLoaded = false;
        phone.read();
        byte[] catalog = Files.readAllBytes(phone.current.toPath());
        CatalogMigration.State state;
        try { state = migration.inspect(catalog); }
        catch (IOException mismatch) { throw new PhoneCatalog.ResourceReadException(mismatch); }
        boolean[] installed = migration.convert(catalog, state);
        legacyLoaded = state.rules != patch;
        catalogRead = true;
        updateLabels(installed, catalog, true);
        int count = 0;
        for (boolean active : installed) if (active) count++;
        return legacyLoaded ? t("检测到旧版对调。应用时可以迁移，也可以一键恢复。", "Legacy swaps detected. You can migrate when applying changes or restore all game resources.")
                : fmt("资源索引版本匹配。已替换 %d / %d 项，可继续选择。",
                "Resource catalog verified. Swapped: %d of %d.", count, installed.length);
    }

    private String restore() throws Exception {
        phone.read();
        boolean restored = phone.restore();
        showState();
        if (legacyLoaded) return t("已恢复到上一次写入前的旧版对调状态。", "Restored the legacy swaps that were in place before the last write.");
        return restored ? t("已恢复到上一次写入前的状态，手机文件校验通过。", "Restored the previous state and verified the game files.") : t("索引已经处于备份状态。", "The catalog already matches the backup.");
    }

    private void updateLabels(boolean[] state, byte[] catalog, boolean syncChoice) {
        int[][] cg = new int[state.length][];
        for (int i = 0; i < state.length; i++) cg[i] = patch.cgChoices(catalog, i);
        boolean old = legacyLoaded;
        runOnUiThread(() -> {
            for (int i = 0; i < state.length; i++) {
                badges.get(i).setText(state[i] ? swapBadge(old) : "");
                if (syncChoice) for (int j = 0; j < cg[i].length; j++) cgSelectors.get(i).get(j).setSelection(cg[i][j]);
            }
        });
    }

    private void work(String message, Operation operation) {
        work(message, operation, failure -> {});
    }

    private void work(String message, Operation operation, Consumer<Exception> after) {
        if (running) return;
        diagnostics.start(message);
        try {
            String authorization = link.authorizationMessage();
            if (authorization != null) {
                showWorkError(authorization, null);
                return;
            }
        } catch (RuntimeException stopped) {
            showWorkError(t("Shizuku 未连接，请启动服务后重试。", "Shizuku is disconnected. Start it and try again."), stopped);
            return;
        }
        running = true;
        status.setText(message);
        updateControls();
        new Thread(() -> {
            String result;
            Exception failed = null;
            try { result = operation.run(); }
            catch (Exception failure) {
                failed = failure;
                diagnostics.failure("操作中断", failure);
                result = language.error(failure.getMessage());
            }
            finally {
                // Each successful write has its own verified backup.
                phone.current.delete();
                phone.next.delete();
                link.close();
                diagnostics.finish();
            }
            String text = result;
            Exception failure = failed;
            runOnUiThread(() -> {
                running = false;
                if (isFinishing() || isDestroyed()) return;
                status.setText(text == null ? t("操作失败。请检查设备权限。", "Operation failed. Check device permissions.") : text);
                updateControls();
                after.accept(failure);
            });
        }, "bd2-catalog").start();
    }

    private void showWorkError(String message, Throwable failure) {
        status.setText(message);
        diagnostics.failure(message, failure);
        diagnostics.finish();
        updateLogButton();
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
        TextView text = label(report, 13);
        text.setTextIsSelectable(true);
        text.setPadding(0, dp(8), 0, 0);
        content.addView(text);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(content);
        new AlertDialog.Builder(this)
                .setTitle(t("最近一次报错", "Latest Error"))
                .setView(scroll)
                .setNegativeButton(t("关闭", "Close"), null)
                .setPositiveButton(t("复制日志", "Copy Log"), (dialog, which) -> {
                    ClipboardManager clipboard = getSystemService(ClipboardManager.class);
                    if (clipboard != null) {
                        clipboard.setPrimaryClip(ClipData.newPlainText(t("BD2 报错日志", "BD2 Error Log"), report));
                        Toast.makeText(this, t("日志已复制", "Log copied"), Toast.LENGTH_SHORT).show();
                    }
                })
                .show();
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
        Button button = actionButton(text, action);
        controls.add(button);
        return button;
    }

    private Button actionButton(String text, Runnable action) {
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
        return button;
    }

    private Button headerButton(String text, Runnable action) {
        Button button = actionButton(text, action);
        button.setMinimumWidth(dp(48));
        button.setSingleLine(true);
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
                .setMessage(sharing() + t("，请勿花钱购买。", ". Please do not pay for it."))
                .setPositiveButton(t("检查更新", "Check for Updates"), (dialog, which) -> updates.check(true))
                .setNeutralButton(t("打开 GitHub", "Open GitHub"), (dialog, which) -> openProject())
                .setNegativeButton(t("关闭", "Close"), null).show();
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
        if (englishVariants == null) return variant.label;
        int separator = variant.label.indexOf(' ');
        if (separator < 0) return variant.label;
        String costume = variant.label.substring(0, separator);
        String resource = variant.label.substring(separator + 1);
        if (resource.equals("立绘")) resource = "Illustration";
        else if (resource.equals("技能动画")) resource = "Skill animation";
        else if (resource.startsWith("互动")) resource = "Interaction" + resource.substring("互动".length());
        return englishVariants.optString(costume, costume) + " · " + resource;
    }

    private String variantLabel(SkinVariant variant) {
        return variantName(variant)
                + (variant.label.startsWith("斐杰·圣诞") ? t("  · 游戏内暂未出", " · Not yet released in-game") : "")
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
