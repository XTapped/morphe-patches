package app.morphe.extension.tiktok.stickers;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

/** Native-styled Stickers subpage opened from the Settings row. */
public class StickersSubpageActivity extends Activity {
    private static final String TAG = "MorpheStickers";
    private static final String BUTTON_LABEL = "Transfer all stickers to WhatsApp";

    private LinearLayout root;
    private TextView transferButton;
    private LinearLayout packListContainer;
    private AlertDialog progressDialog;
    private AlertDialog errorDialog;
    private boolean preparing;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        StickersTheme.apply(this);
        buildUi();
    }

    private void buildUi() {
        int background = StickersTheme.pageBackground(this);

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(background);
        root.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            int left;
            int top;
            int right;
            int bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars());
                left = bars.left;
                top = bars.top;
                right = bars.right;
                bottom = bars.bottom;
            } else {
                left = insets.getSystemWindowInsetLeft();
                top = insets.getSystemWindowInsetTop();
                right = insets.getSystemWindowInsetRight();
                bottom = insets.getSystemWindowInsetBottom();
            }
            view.setPadding(left, top, right, bottom);
            return insets;
        });

        try {
            View nav = NativeTux.createNavigationBar(this, "Stickers");
            root.addView(nav, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        } catch (Throwable throwable) {
            Log.w(TAG, "Unable to create native nav bar; using fallback header", throwable);
            root.addView(createFallbackHeader());
        }

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout.LayoutParams scrollParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        root.addView(scroll, scrollParams);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPaddingRelative(
                NativeTux.dp(this, 16), NativeTux.dp(this, 16),
                NativeTux.dp(this, 16), NativeTux.dp(this, 24));
        scroll.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        transferButton = NativeTux.createPrimaryButton(this, BUTTON_LABEL);
        transferButton.setOnClickListener(view -> startPreparation());
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        buttonParams.topMargin = NativeTux.dp(this, 4);
        content.addView(transferButton, buttonParams);

        packListContainer = new LinearLayout(this);
        packListContainer.setOrientation(LinearLayout.VERTICAL);
        packListContainer.setVisibility(View.GONE);
        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        listParams.topMargin = NativeTux.dp(this, 16);
        content.addView(packListContainer, listParams);

        setContentView(root);
    }

    private View createFallbackHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPaddingRelative(
                NativeTux.dp(this, 8), NativeTux.dp(this, 12),
                NativeTux.dp(this, 16), NativeTux.dp(this, 12));
        TextView back = new TextView(this);
        back.setText("\u2039");
        back.setTextSize(30);
        back.setGravity(Gravity.CENTER);
        back.setPaddingRelative(NativeTux.dp(this, 12), 0, NativeTux.dp(this, 12), 0);
        back.setOnClickListener(view -> onBackPressed());
        header.addView(back);
        TextView title = new TextView(this);
        title.setText("Stickers");
        title.setTextSize(18);
        header.addView(title);
        return header;
    }

    private void startPreparation() {
        if (preparing) return;
        preparing = true;
        transferButton.setEnabled(false);
        transferButton.setAlpha(0.6f);
        showProgress("Preparing sticker packs\u2026");
        StickerTransferCoordinator.prepare(this);
    }

    void onPreparationProgress(String message) {
        if (isFinishing() || isDestroyed()) return;
        if (progressDialog != null && progressDialog.isShowing()) {
            View content = progressDialog.findViewById(android.R.id.message);
            if (content instanceof TextView) ((TextView) content).setText(message);
        }
    }

    void onPreparationFinished() {
        preparing = false;
        dismissProgress();
        if (transferButton != null) {
            transferButton.setEnabled(true);
            transferButton.setAlpha(1f);
        }
    }

    void onPreparationError(String message) {
        onPreparationFinished();
        if (isFinishing() || isDestroyed()) return;
        dismissError();
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
                .setTitle("Transfer failed")
                .setMessage(message == null || message.isEmpty() ? "Could not prepare sticker packs." : message)
                .setPositiveButton(android.R.string.ok, null);
        errorDialog = builder.create();
        errorDialog.show();
    }

    private void showProgress(String message) {
        dismissProgress();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.HORIZONTAL);
        box.setGravity(Gravity.CENTER_VERTICAL);
        int padding = NativeTux.dp(this, 24);
        box.setPadding(padding, padding, padding, padding);
        ProgressBar bar = new ProgressBar(this);
        box.addView(bar);
        TextView text = new TextView(this);
        text.setId(android.R.id.message);
        text.setText(message);
        text.setTextSize(15);
        LinearLayout.LayoutParams textParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        textParams.setMarginStart(NativeTux.dp(this, 16));
        box.addView(text, textParams);
        progressDialog = new AlertDialog.Builder(this)
                .setView(box)
                .setCancelable(false)
                .create();
        progressDialog.show();
    }

    private void dismissProgress() {
        if (progressDialog != null) {
            try {
                progressDialog.dismiss();
            } catch (Throwable ignored) {
                // Dialog may already be detached.
            }
            progressDialog = null;
        }
    }

    private void dismissError() {
        if (errorDialog != null) {
            try {
                errorDialog.dismiss();
            } catch (Throwable ignored) {
                // Dialog may already be detached.
            }
            errorDialog = null;
        }
    }

    @Override
    public void onBackPressed() {
        if (preparing) {
            StickerTransferCoordinator.cancel(this);
        }
        super.onBackPressed();
    }

    @Override
    protected void onDestroy() {
        StickerTransferCoordinator.cancel(this);
        dismissProgress();
        dismissError();
        super.onDestroy();
    }
}
