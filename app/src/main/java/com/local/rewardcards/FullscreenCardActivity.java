package com.local.rewardcards;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The card as the store's staff expect to see it: the brand's header and wordmark above a white plate.
 * A card with a member code shows that code in large digits first and keeps the barcode one tap away;
 * every other card shows its barcode on the plate.
 */
public final class FullscreenCardActivity extends Activity {
    public static final String EXTRA_CARD_ID = "card_id";

    private static final int HEADER_CORNER_DP = 32;
    private static final int PLATE_CORNER_DP = 24;
    private static final int PLATE_OVERLAP_DP = 40;
    private static final int PLATE_ELEVATION_DP = 8;
    private static final float WORDMARK_SP = 32f;
    private static final float SUBTITLE_SP = 16f;
    private static final float CODE_MIN_SP = 16f;
    private static final float WORDMARK_MIN_SP = 16f;
    private static final int WORDMARK_MAX_LINES = 4;
    private static final float CODE_MAX_SP = 132f;
    private static final float CODE_STEP_SP = 2f;
    private static final float CODE_LETTER_SPACING = 0.1f;
    private static final int SUBTITLE_ALPHA = 0xD9;
    private static final int INK = Color.rgb(23, 23, 23);
    private static final int MUTED = Color.rgb(96, 96, 96);
    private static final int MIN_BARCODE_WIDTH_PX = 640;
    private static final int MIN_BARCODE_HEIGHT_PX = 280;
    private static final int MAX_BARCODE_HEIGHT_PX = 640;

    private LoyaltyCard card;
    private CardTheme theme;
    private View codeGroup;
    private View barcodeGroup;
    private ImageView barcodeView;
    private Button toggle;
    private boolean barcodeRendered;
    private boolean showingBarcode;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        card = new CardRepository(this).get(getIntent().getStringExtra(EXTRA_CARD_ID));
        if (card == null) {
            finish();
            return;
        }
        theme = CardTheme.forCard(card);
        showingBarcode = !card.hasMemberCode();

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        UiUtils.maximizeBrightness(this);
        getWindow().setStatusBarColor(theme.header());
        getWindow().setNavigationBarColor(theme.page());

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(theme.page());
        root.setOnClickListener(view -> finish());

        LinearLayout header = buildHeader();
        root.addView(header, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout plate = buildPlate();
        LinearLayout.LayoutParams plateParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        plateParams.setMargins(
                UiUtils.dp(this, 16), -UiUtils.dp(this, PLATE_OVERLAP_DP), UiUtils.dp(this, 16), 0);
        root.addView(plate, plateParams);

        TextView hint = UiUtils.text(this, hintText(), 13f, MUTED, false);
        hint.setGravity(Gravity.CENTER);
        hint.setId(R.id.fullscreen_hint);
        int hintPadding = UiUtils.dp(this, 14);
        hint.setPadding(hintPadding, hintPadding, hintPadding, hintPadding);
        root.addView(hint, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int headerBasePadding = header.getPaddingTop();
        int hintBasePadding = hintPadding;
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            header.setPadding(
                    header.getPaddingLeft(),
                    headerBasePadding + insets.getSystemWindowInsetTop(),
                    header.getPaddingRight(),
                    header.getPaddingBottom());
            hint.setPadding(hintPadding, hintPadding, hintPadding, hintBasePadding + insets.getSystemWindowInsetBottom());
            return insets;
        });

        setContentView(root);
        applyBarIcons();
        showMode(showingBarcode);
    }

    /** Dark icons on the light page below and on a light header, light icons over a dark header. */
    private void applyBarIcons() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            WindowInsetsController controller = getWindow().getInsetsController();
            int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                    | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            int lightIcons = WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                    | (theme.headerIsLight() ? WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS : 0);
            controller.setSystemBarsAppearance(lightIcons, mask);
        } else {
            // The theme sets the light status bar flag on the decor view, so leaving it out on a child view would not clear it.
            View decor = getWindow().getDecorView();
            int systemUi = decor.getSystemUiVisibility() | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
            decor.setSystemUiVisibility(theme.headerIsLight()
                    ? systemUi | View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
                    : systemUi & ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        }
    }

    private LinearLayout buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setGravity(Gravity.CENTER_HORIZONTAL);
        header.setPadding(
                UiUtils.dp(this, 24),
                UiUtils.dp(this, 20),
                UiUtils.dp(this, 24),
                UiUtils.dp(this, 24 + PLATE_OVERLAP_DP));
        GradientDrawable background = new GradientDrawable();
        background.setColor(theme.header());
        float corner = UiUtils.dp(this, HEADER_CORNER_DP);
        background.setCornerRadii(new float[] {0, 0, 0, 0, corner, corner, corner, corner});
        header.setBackground(background);

        TextView wordmark = UiUtils.text(this, theme.wordmark(), WORDMARK_SP, theme.onHeader(), true);
        wordmark.setGravity(Gravity.CENTER);
        wordmark.setId(R.id.fullscreen_title);
        wordmark.setMaxLines(WORDMARK_MAX_LINES);
        wordmark.setEllipsize(TextUtils.TruncateAt.END);
        wordmark.setLetterSpacing(-0.02f);
        wordmark.setAutoSizeTextTypeUniformWithConfiguration(
                (int) WORDMARK_MIN_SP, (int) WORDMARK_SP, 1, TypedValue.COMPLEX_UNIT_SP);
        header.addView(wordmark, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        if (!theme.subtitle().isEmpty()) {
            TextView subtitle = UiUtils.text(
                    this, theme.subtitle(), SUBTITLE_SP, UiUtils.withAlpha(theme.onHeader(), SUBTITLE_ALPHA), false);
            subtitle.setGravity(Gravity.CENTER);
            subtitle.setMaxLines(WORDMARK_MAX_LINES);
            subtitle.setEllipsize(TextUtils.TruncateAt.END);
            header.addView(subtitle, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        return header;
    }

    private LinearLayout buildPlate() {
        LinearLayout plate = new LinearLayout(this);
        plate.setOrientation(LinearLayout.VERTICAL);
        int padding = UiUtils.dp(this, 20);
        plate.setPadding(padding, padding, padding, padding);
        GradientDrawable background = new GradientDrawable();
        background.setColor(Color.WHITE);
        background.setCornerRadius(UiUtils.dp(this, PLATE_CORNER_DP));
        plate.setBackground(background);
        plate.setElevation(UiUtils.dp(this, PLATE_ELEVATION_DP));

        barcodeGroup = buildBarcodeGroup();
        plate.addView(barcodeGroup, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        if (card.hasMemberCode()) {
            codeGroup = buildCodeGroup();
            plate.addView(codeGroup, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

            toggle = UiUtils.button(this, "", Color.WHITE, theme.plateInk());
            toggle.setStateListAnimator(null);
            toggle.setBackgroundTintList(null);
            GradientDrawable outline = new GradientDrawable();
            outline.setColor(Color.WHITE);
            outline.setCornerRadius(UiUtils.dp(this, 24));
            outline.setStroke(UiUtils.dp(this, 2), theme.plateInk());
            toggle.setBackground(outline);
            toggle.setOnClickListener(view -> showMode(!showingBarcode));
            LinearLayout.LayoutParams toggleParams = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, UiUtils.dp(this, 52));
            toggleParams.topMargin = UiUtils.dp(this, 12);
            plate.addView(toggle, toggleParams);
        }
        return plate;
    }

    private LinearLayout buildCodeGroup() {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);
        group.setGravity(Gravity.CENTER);

        TextView label = UiUtils.text(this, "MEMBER CODE", 14f, MUTED, true);
        label.setLetterSpacing(0.12f);
        label.setGravity(Gravity.CENTER);
        group.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView code = new TextView(this);
        code.setText(card.memberCode());
        code.setTextColor(theme.plateInk());
        code.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        code.setFontFeatureSettings("tnum");
        code.setLetterSpacing(CODE_LETTER_SPACING);
        code.setGravity(Gravity.CENTER);
        code.setMaxLines(1);
        code.setIncludeFontPadding(false);
        code.setContentDescription("Member code " + card.memberCode());
        code.setAutoSizeTextTypeUniformWithConfiguration(
                (int) CODE_MIN_SP, (int) CODE_MAX_SP, (int) CODE_STEP_SP, TypedValue.COMPLEX_UNIT_SP);
        LinearLayout.LayoutParams codeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        codeParams.topMargin = UiUtils.dp(this, 8);
        group.addView(code, codeParams);

        TextView help = UiUtils.text(this, "Tell the team this code at the register", 16f, INK, false);
        help.setGravity(Gravity.CENTER);
        group.addView(help, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return group;
    }

    private LinearLayout buildBarcodeGroup() {
        LinearLayout group = new LinearLayout(this);
        group.setOrientation(LinearLayout.VERTICAL);

        TextView label = UiUtils.text(this, "SCAN AT THE REGISTER", 13f, MUTED, true);
        label.setLetterSpacing(0.12f);
        label.setGravity(Gravity.CENTER);
        group.addView(label, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        barcodeView = new ImageView(this);
        barcodeView.setBackgroundColor(Color.WHITE);
        barcodeView.setContentDescription(card.name() + " barcode");
        barcodeView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        LinearLayout.LayoutParams barcodeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        barcodeParams.topMargin = UiUtils.dp(this, 12);
        barcodeParams.bottomMargin = UiUtils.dp(this, 12);
        group.addView(barcodeView, barcodeParams);

        TextView number = UiUtils.text(this, card.displayValue(), 20f, INK, true);
        number.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        number.setGravity(Gravity.CENTER);
        number.setTextIsSelectable(true);
        number.setId(R.id.fullscreen_number);
        group.addView(number, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return group;
    }

    private void showMode(boolean barcode) {
        showingBarcode = barcode;
        if (barcode && !barcodeRendered) {
            int screenWidth = getResources().getDisplayMetrics().widthPixels;
            int screenHeight = getResources().getDisplayMetrics().heightPixels;
            Bitmap rendered = BarcodeRenderer.render(
                    card,
                    Math.max(MIN_BARCODE_WIDTH_PX, screenWidth - UiUtils.dp(this, 72)),
                    Math.max(MIN_BARCODE_HEIGHT_PX, Math.min(screenHeight / 2, MAX_BARCODE_HEIGHT_PX)));
            barcodeView.setImageBitmap(rendered);
            barcodeRendered = true;
        }
        barcodeGroup.setVisibility(barcode ? View.VISIBLE : View.GONE);
        if (codeGroup != null) {
            codeGroup.setVisibility(barcode ? View.GONE : View.VISIBLE);
            toggle.setText(barcode ? "Show member code" : "Show barcode");
        }
    }

    private String hintText() {
        int wantedDigits = CardTheme.memberCodeLengthFor(card.name());
        if (wantedDigits > 0 && !card.hasMemberCode()) {
            return "Add your " + wantedDigits + "-digit code with Edit in Reward cards • tap to close";
        }
        return "Maximum brightness • tap to close";
    }
}
