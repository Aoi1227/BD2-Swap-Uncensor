package local.bd2.costumes;

enum VariantState {
    READY("可安装", "Ready", true, false),
    INSTALLED("已安装", "Installed", true, true),
    LEGACY("已装旧差分，可升级", "Older patch installed", true, true),
    UPDATED("底包已更新，差分待适配", "Updated bundle, patch pending", false, false),
    ORIGINAL("官方原版，差分待适配", "Original, patch pending", false, false),
    MISMATCH("文件不匹配", "File mismatch", false, false),
    FAILED("读取或校验失败，请重新读取", "Read or verification failed. Refresh status.", false, false);

    final String zh, en;
    final boolean available, installed;

    VariantState(String zh, String en, boolean available, boolean installed) {
        this.zh = zh;
        this.en = en;
        this.available = available;
        this.installed = installed;
    }

    static VariantState known(SkinVariant row, String hash) {
        if (hash.equals(row.after)) return INSTALLED;
        if (hash.equals(row.before)) return READY;
        if (row.previous.containsKey(hash)) return LEGACY;
        return MISMATCH;
    }
}
