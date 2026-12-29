package local.kwikpaste.sogou;

import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import org.json.JSONArray;

public final class MainActivity extends Activity {
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Bridge bridge;
    private TextView connection;
    private TextView token;
    private TextView hint;
    private Button pair;
    private Button refresh;
    private Button confirm;
    private Button cancel;
    private Switch sharing, images;
    private Switch sogouMode;
    private boolean sogouSupported;
    private boolean rendering;
    private boolean busy;
    private boolean foreground;
    private String code;
    private String candidate;
    private String peers = "";
    private String message = "";

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        bridge = Bridge.get(this);
        if (saved != null) {
            code = saved.getString("code");
            candidate = saved.getString("candidate");
        }
        ScrollView scroll = new ScrollView(this);
        scroll.setFitsSystemWindows(true);
        scroll.setFillViewport(true);
        LinearLayout page = column();
        page.setPadding(dp(20), dp(32), dp(20), dp(28));
        scroll.addView(page);
        setContentView(scroll);

        TextView title = text("搜狗 · 快贴同步", 28);
        title.setTypeface(null, Typeface.BOLD);
        page.addView(title);
        addText(page, "配对电脑快贴，同步新复制的文字和图片。", 15, 8);

        LinearLayout pairing = card(page);
        connection = addText(pairing, "", 19, 0);
        token = addText(pairing, "", 32, 12);
        token.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        token.setLetterSpacing(.18f);
        hint = addText(pairing, "", 14, 10);
        pair = button(pairing, "生成配对码", v -> issue());
        confirm = button(pairing, "确认配对", v -> confirm());
        cancel = button(pairing, "取消配对", v -> cancel());
        refresh = button(pairing, "刷新连接", v -> status());

        LinearLayout controls = card(page);
        sharing = new Switch(this);
        sharing.setText("启用双向同步");
        sharing.setTextSize(17);
        sharing.setMinHeight(dp(52));
        controls.addView(sharing);
        sharing.setOnCheckedChangeListener((view, checked) -> {
            if (!rendering) {
                bridge.setEnabled(checked);
                render();
            }
        });
        images = new Switch(this);
        images.setText("双向同步图片");
        images.setTextSize(17);
        images.setMinHeight(dp(52));
        controls.addView(images);
        images.setOnCheckedChangeListener((view, checked) -> {
            if (!rendering) {
                bridge.setImages(checked);
                render();
            }
        });
        addText(controls, "默认只同步文字。开启后，新复制的单张 PNG、JPEG 也会通过微信输入法服务传输。", 14, 4);
        sogouMode = new Switch(this);
        sogouMode.setTextSize(17);
        sogouMode.setMinHeight(dp(52));
        controls.addView(sogouMode);
        try {
            sogouSupported = getPackageManager().getApplicationInfo("com.sohu.inputmethod.sogou", 0).enabled;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            sogouSupported = false;
        }
        sogouMode.setOnCheckedChangeListener((view, checked) -> {
            if (!rendering) {
                bridge.setSogouClipboard(checked);
                render();
            }
        });
        addText(controls, "搜狗模式下，点键盘上的「复制的图片」打开搜狗原生预览。可用操作取决于当前应用。系统模式下直接同步到系统剪贴板。", 14, 6);
        render();
    }

    @Override protected void onResume() {
        super.onResume();
        foreground = true;
        if (code != null) schedulePoll();
        else if (bridge.paired()) status();
        ui.post(statusTick);
    }

    @Override protected void onPause() {
        foreground = false;
        ui.removeCallbacks(poll);
        ui.removeCallbacks(statusTick);
        super.onPause();
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putString("code", code);
        state.putString("candidate", candidate);
        super.onSaveInstanceState(state);
    }

    private void render() {
        if (isDestroyed()) return;
        boolean paired = bridge.paired();
        rendering = true;
        connection.setText(paired ? (peers.isEmpty() ? "已配对" : "已配对 · " + peers) : "尚未配对");
        token.setVisibility(code == null ? View.GONE : View.VISIBLE);
        token.setText(code);
        pair.setVisibility(!paired && code == null ? View.VISIBLE : View.GONE);
        confirm.setVisibility(candidate != null ? View.VISIBLE : View.GONE);
        cancel.setVisibility(code != null ? View.VISIBLE : View.GONE);
        refresh.setVisibility(code == null ? View.VISIBLE : View.GONE);
        for (Button b : new Button[]{pair, confirm, cancel, refresh}) b.setEnabled(!busy);
        sharing.setEnabled(paired && !busy && bridge.configurable());
        sharing.setChecked(bridge.enabled());
        images.setChecked(bridge.images());
        images.setEnabled(sharing.isEnabled() && sharing.isChecked());
        boolean nativeClipboard = bridge.usesSogouClipboard();
        sogouMode.setChecked(nativeClipboard);
        sogouMode.setEnabled(bridge.configurable() && (sogouSupported || nativeClipboard));
        sogouMode.setText(nativeClipboard ? "搜狗剪贴板" : "系统剪贴板");
        String detail = message;
        if ("正在等待 LSPosed 连接".equals(detail) && bridge.configurable()) detail = "";
        if (detail.isEmpty() && candidate != null) detail = "请核对电脑名称：" + candidate;
        if (detail.isEmpty() && code != null) detail = "在电脑快贴的「微信输入法同步」中输入上方配对码。";
        if (detail.isEmpty() && bridge.syncError() != null) detail = bridge.syncError();
        hint.setText(detail);
        hint.setVisibility(detail.isEmpty() ? View.GONE : View.VISIBLE);
        rendering = false;
    }

    private void status() {
        invoke("status", null, null, (result, error) -> {
            if (result != null) {
                JSONArray devices = result.optJSONArray("peers");
                peers = devices == null || devices.length() == 0 ? "" : devices.optString(0);
            }
        });
    }

    private void issue() {
        invoke("issue", null, null, (result, error) -> {
            if (result != null) {
                code = result.optString("code", null);
                candidate = null;
                schedulePoll();
            }
        });
    }

    private void confirm() {
        String approved = candidate;
        if (approved == null) return;
        invoke("confirm", "peer", approved, (result, error) -> {
            if (result != null) {
                peers = approved;
                code = candidate = null;
            } else schedulePoll();
        });
    }

    private void cancel() {
        invoke("cancel", null, null, (result, error) -> {
            code = candidate = null;
        });
    }

    private final Runnable statusTick = new Runnable() {
        @Override public void run() {
            if (!foreground) return;
            render();
            ui.postDelayed(this, 2500);
        }
    };

    private final Runnable poll = () -> {
        if (busy || !foreground || code == null) {
            schedulePoll();
            return;
        }
        bridge.request("pair_state", null, null, (result, error) -> {
            if (isDestroyed() || code == null || busy) return;
            if (error != null) message = error;
            else {
                message = "";
                switch (result.optString("pair_state")) {
                    case "confirm" -> candidate = result.optString("peer", null);
                    case "waiting" -> candidate = null;
                    default -> {
                        code = candidate = null;
                        message = "配对码已失效，请重新生成。";
                    }
                }
            }
            render();
            schedulePoll();
        });
    };

    private void schedulePoll() {
        ui.removeCallbacks(poll);
        if (foreground && code != null) ui.postDelayed(poll, 1300);
    }

    private void invoke(String op, String key, String value, Bridge.Reply done) {
        if (busy) return;
        busy = true;
        message = "正在连接…";
        render();
        bridge.request(op, key, value, (result, error) -> {
            if (isDestroyed()) return;
            busy = false;
            message = error == null ? "" : error;
            done.receive(result, error);
            render();
            schedulePoll();
        });
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private LinearLayout card(LinearLayout page) {
        LinearLayout card = column();
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Color.rgb(240, 246, 245));
        shape.setCornerRadius(dp(16));
        card.setBackground(shape);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(18);
        page.addView(card, layout);
        return card;
    }

    private TextView text(String value, int sp) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(sp);
        view.setTextColor(0xff142522);
        return view;
    }

    private TextView addText(LinearLayout parent, String value, int size, int top) {
        TextView view = text(value, size);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(top);
        parent.addView(view, layout);
        return view;
    }

    private Button button(LinearLayout parent, String label, View.OnClickListener callback) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setMinHeight(dp(48));
        b.setTextColor(0xff15493f);
        b.setBackgroundTintList(ColorStateList.valueOf(0xffdaece8));
        b.setOnClickListener(callback);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(8);
        parent.addView(b, layout);
        return b;
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
}
