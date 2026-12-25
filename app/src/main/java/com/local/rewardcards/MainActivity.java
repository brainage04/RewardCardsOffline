package com.local.rewardcards;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.Button;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.NotFoundException;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int REQUEST_SCREENSHOT = 41;
    /** The colour swatches are 36 dp circles inside 44 dp touch targets; the circle is flush with the left edge so it lines up with the labels. */
    private static final int SWATCH_TARGET_DP = 44;
    private static final int SWATCH_INSET_DP = 4;
    private static final int[] SWATCH_IDS = {
            R.id.card_swatch_0, R.id.card_swatch_1, R.id.card_swatch_2, R.id.card_swatch_3, R.id.card_swatch_4, R.id.card_swatch_5,
            R.id.card_swatch_6, R.id.card_swatch_7, R.id.card_swatch_8, R.id.card_swatch_9, R.id.card_swatch_10,
    };
    private static final String STATE_IMPORT_ID = "import_id";
    private static final String STATE_IMPORT_NAME = "import_name";
    private static final String STATE_IMPORT_COLOR = "import_color";
    private static final String STATE_IMPORT_CODE = "import_code";

    /** Formats offered for manual entry, most common first. */
    private static final BarcodeFormat[] MANUAL_FORMATS = {
            BarcodeFormat.CODE_128,
            BarcodeFormat.QR_CODE,
            BarcodeFormat.EAN_13,
            BarcodeFormat.EAN_8,
            BarcodeFormat.UPC_A,
            BarcodeFormat.UPC_E,
            BarcodeFormat.CODE_39,
            BarcodeFormat.CODE_93,
            BarcodeFormat.ITF,
            BarcodeFormat.CODABAR,
            BarcodeFormat.PDF_417,
            BarcodeFormat.DATA_MATRIX,
            BarcodeFormat.AZTEC,
    };

    private final ExecutorService backgroundExecutor = Executors.newSingleThreadExecutor();
    private CardRepository repository;
    private LinearLayout content;
    /** The card a screenshot import will save: an existing card's ID or a freshly generated one. */
    private String importId;
    private String importName;
    private int importColor;
    private String importCode;
    private int renderGeneration;
    private int pendingBarcodeRenders;
    private int pendingCardPanels;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        UiUtils.maximizeBrightness(this);
        repository = new CardRepository(this);
        if (savedInstanceState != null) {
            importId = savedInstanceState.getString(STATE_IMPORT_ID);
            importName = savedInstanceState.getString(STATE_IMPORT_NAME);
            importColor = savedInstanceState.getInt(STATE_IMPORT_COLOR);
            importCode = savedInstanceState.getString(STATE_IMPORT_CODE, "");
        }

        ScrollView scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int horizontalPadding = UiUtils.dp(this, 20);
        content.setPadding(horizontalPadding, UiUtils.dp(this, 24), horizontalPadding, UiUtils.dp(this, 32));
        scrollView.addView(content, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scrollView);
        renderScreen();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        if (importId != null) {
            outState.putString(STATE_IMPORT_ID, importId);
            outState.putString(STATE_IMPORT_NAME, importName);
            outState.putInt(STATE_IMPORT_COLOR, importColor);
            outState.putString(STATE_IMPORT_CODE, importCode);
        }
    }

    @Override
    protected void onDestroy() {
        backgroundExecutor.shutdownNow();
        super.onDestroy();
    }

    private void renderScreen() {
        content.removeAllViews();
        int generation = ++renderGeneration;
        pendingBarcodeRenders = 0;

        TextView title = UiUtils.text(this, "Reward cards", 34f, getColor(R.color.ink), true);
        title.setLetterSpacing(-0.025f);
        title.setId(R.id.screen_title);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            title.setAccessibilityHeading(true); // API 28; minSdk is 26
        }
        content.addView(title);

        TextView subtitle = UiUtils.text(
                this,
                "Instant barcodes, even when the network is not.",
                17f,
                getColor(R.color.ink_soft),
                false);
        subtitle.setId(R.id.screen_subtitle);
        LinearLayout.LayoutParams subtitleParams = matchWrap();
        subtitleParams.topMargin = UiUtils.dp(this, 4);
        content.addView(subtitle, subtitleParams);

        LinearLayout privacyPanel = new LinearLayout(this);
        privacyPanel.setId(R.id.privacy_panel);
        privacyPanel.setOrientation(LinearLayout.VERTICAL);
        privacyPanel.setPadding(
                UiUtils.dp(this, 16), UiUtils.dp(this, 14), UiUtils.dp(this, 16), UiUtils.dp(this, 14));
        privacyPanel.setBackground(UiUtils.panelBackground(
                getColor(R.color.privacy_fill), getColor(R.color.privacy_stroke), getResources().getDisplayMetrics().density));
        TextView privacyTitle = UiUtils.text(this, "Local by design", 15f, getColor(R.color.privacy_title), true);
        TextView privacyBody = UiUtils.text(
                this,
                "Card numbers stay in this app’s private storage. Backups are disabled, and the app has no network permission.",
                14f,
                getColor(R.color.privacy_body),
                false);
        privacyBody.setPadding(0, UiUtils.dp(this, 4), 0, 0);
        privacyPanel.addView(privacyTitle);
        privacyPanel.addView(privacyBody);
        LinearLayout.LayoutParams privacyParams = matchWrap();
        privacyParams.topMargin = UiUtils.dp(this, 18);
        content.addView(privacyPanel, privacyParams);

        TextView instructions = UiUtils.text(
                this,
                "Add a card by importing a screenshot of its barcode from the official app, or by typing the number printed under the barcode.",
                14f,
                getColor(R.color.ink_soft),
                false);
        LinearLayout.LayoutParams instructionParams = matchWrap();
        instructionParams.topMargin = UiUtils.dp(this, 18);
        instructionParams.bottomMargin = UiUtils.dp(this, 18);
        content.addView(instructions, instructionParams);

        Button addCard = UiUtils.button(this, "Add card", getColor(R.color.button_primary), getColor(R.color.on_button_primary));
        addCard.setId(R.id.add_card);
        addCard.setOnClickListener(view -> showCardEditor(null));
        LinearLayout.LayoutParams addParams = matchWrap();
        addParams.bottomMargin = UiUtils.dp(this, 16);
        content.addView(addCard, addParams);

        List<LoyaltyCard> cards = repository.savedCards();
        if (cards.isEmpty()) {
            TextView empty = UiUtils.text(
                    this,
                    "No cards saved on this device yet.",
                    14f,
                    getColor(R.color.ink_soft),
                    false);
            empty.setId(R.id.empty_cards);
            empty.setGravity(Gravity.CENTER);
            content.addView(empty, matchWrap());
            pendingCardPanels = 0;
            maybeReportFullyDrawn();
            return;
        }

        // The first panel is drawn with the first frame; the rest follow one per frame so a long
        // list does not delay startup.
        pendingCardPanels = cards.size() - 1;
        content.addView(createCardPanel(cards.get(0), generation));
        if (pendingCardPanels == 0) {
            maybeReportFullyDrawn();
            return;
        }

        content.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override
            public boolean onPreDraw() {
                ViewTreeObserver currentObserver = content.getViewTreeObserver();
                if (currentObserver.isAlive()) {
                    currentObserver.removeOnPreDrawListener(this);
                }
                if (!isDestroyed() && generation == renderGeneration) {
                    content.postOnAnimation(() -> appendNextCardPanel(cards, 1, generation));
                }
                return true;
            }
        });
    }

    private void appendNextCardPanel(List<LoyaltyCard> cards, int index, int generation) {
        if (isDestroyed() || generation != renderGeneration) {
            return;
        }

        content.addView(createCardPanel(cards.get(index), generation));
        pendingCardPanels--;
        if (index + 1 < cards.size()) {
            content.postOnAnimation(() -> appendNextCardPanel(cards, index + 1, generation));
        } else {
            maybeReportFullyDrawn();
        }
    }

    private void maybeReportFullyDrawn() {
        if (pendingCardPanels == 0 && pendingBarcodeRenders == 0) {
            reportFullyDrawn();
        }
    }

    private View createCardPanel(LoyaltyCard card, int generation) {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(
                UiUtils.dp(this, 18), UiUtils.dp(this, 18), UiUtils.dp(this, 18), UiUtils.dp(this, 18));
        panel.setBackground(UiUtils.panelBackground(
                getColor(R.color.panel),
                UiUtils.withAlpha(card.accentColor(), 115),
                getResources().getDisplayMetrics().density));
        LinearLayout.LayoutParams panelParams = matchWrap();
        panelParams.bottomMargin = UiUtils.dp(this, 16);
        panel.setLayoutParams(panelParams);

        TextView heading = UiUtils.text(
                this, card.name(), 22f, UiUtils.legibleOn(card.accentColor(), getColor(R.color.panel)), true);
        heading.setId(R.id.card_heading);
        panel.addView(heading);

        ImageView barcode = new ImageView(this);
        barcode.setId(R.id.card_barcode);
        barcode.setBackgroundColor(Color.WHITE);
        barcode.setContentDescription(card.name() + " barcode");
        barcode.setScaleType(ImageView.ScaleType.FIT_CENTER);
        barcode.setPadding(0, UiUtils.dp(this, 8), 0, UiUtils.dp(this, 4));
        barcode.setImageDrawable(getDrawable(R.drawable.ic_reward_cards));
        pendingBarcodeRenders++;
        renderBarcodeAsync(card, barcode, generation);
        LinearLayout.LayoutParams barcodeParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                UiUtils.dp(this, 160));
        barcodeParams.topMargin = UiUtils.dp(this, 10);
        panel.addView(barcode, barcodeParams);

        TextView number = UiUtils.text(this, card.displayValue(), 15f, getColor(R.color.ink_body), true);
        number.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        number.setId(R.id.card_number);
        number.setGravity(Gravity.CENTER);
        number.setTextIsSelectable(true);
        panel.addView(number, matchWrap());

        TextView format = UiUtils.text(
                this, "Format: " + UiUtils.formatLabel(card.format()), 12f, getColor(R.color.ink_muted), false);
        format.setId(R.id.card_format);
        format.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams formatParams = matchWrap();
        formatParams.topMargin = UiUtils.dp(this, 3);
        formatParams.bottomMargin = UiUtils.dp(this, 12);
        panel.addView(format, formatParams);
        if (card.hasMemberCode()) {
            TextView memberCode = UiUtils.text(
                    this, "Member code " + card.memberCode(), 13f, getColor(R.color.ink_soft), true);
            memberCode.setGravity(Gravity.CENTER);
            LinearLayout.LayoutParams memberCodeParams = matchWrap();
            memberCodeParams.bottomMargin = UiUtils.dp(this, 10);
            panel.addView(memberCode, memberCodeParams);
        }

        LinearLayout primaryActions = horizontalRow();
        Button fullscreen = UiUtils.button(this, "Open full screen", card.accentColor(), Color.WHITE);
        fullscreen.setId(R.id.card_open_fullscreen);
        fullscreen.setOnClickListener(view -> openFullscreen(card));
        addWeighted(primaryActions, fullscreen, 0);
        Button widget = UiUtils.button(this, "Add widget", getColor(R.color.button_primary), getColor(R.color.on_button_primary));
        widget.setId(R.id.card_add_widget);
        widget.setOnClickListener(view -> pinWidget(card));
        addWeighted(primaryActions, widget, 8);
        panel.addView(primaryActions, matchWrap());

        LinearLayout secondaryActions = horizontalRow();
        Button edit = UiUtils.button(this, "Edit", getColor(R.color.button_secondary), getColor(R.color.ink_body));
        edit.setId(R.id.card_edit);
        edit.setOnClickListener(view -> showCardEditor(card));
        addWeighted(secondaryActions, edit, 0);
        Button delete = UiUtils.button(this, "Remove", getColor(R.color.button_secondary), getColor(R.color.danger));
        delete.setId(R.id.card_remove);
        delete.setOnClickListener(view -> confirmDelete(card));
        addWeighted(secondaryActions, delete, 8);
        LinearLayout.LayoutParams secondaryParams = matchWrap();
        secondaryParams.topMargin = UiUtils.dp(this, 8);
        panel.addView(secondaryActions, secondaryParams);
        return panel;
    }

    private void renderBarcodeAsync(LoyaltyCard card, ImageView barcode, int generation) {
        backgroundExecutor.execute(() -> {
            Bitmap rendered;
            try {
                rendered = BarcodeRenderer.render(card, 920, 250);
            } catch (IllegalArgumentException exception) {
                rendered = null;
            }
            Bitmap result = rendered;
            runOnUiThread(() -> finishBarcodeRender(result, barcode, generation));
        });
    }

    private void finishBarcodeRender(Bitmap rendered, ImageView barcode, int generation) {
        if (isDestroyed() || generation != renderGeneration) {
            if (rendered != null) {
                rendered.recycle();
            }
            return;
        }
        if (rendered != null) {
            barcode.setImageBitmap(rendered);
        }
        pendingBarcodeRenders--;
        maybeReportFullyDrawn();
    }

    /** Add ({@code existing == null}) or edit a card: name, colour, format and number. */
    private void showCardEditor(LoyaltyCard existing) {
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        int padding = UiUtils.dp(this, 20);
        form.setPadding(padding, UiUtils.dp(this, 8), padding, 0);

        AutoCompleteTextView nameInput = new AutoCompleteTextView(this);
        nameInput.setId(R.id.card_name_input);
        nameInput.setHint("Card name, e.g. Flybuys");
        nameInput.setSingleLine(true);
        nameInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        nameInput.setFilters(new InputFilter[] {new InputFilter.LengthFilter(LoyaltyCard.MAX_NAME_LENGTH)});
        nameInput.setThreshold(1);
        List<String> presetNames = new ArrayList<>();
        for (CardPreset preset : CardPreset.values()) {
            presetNames.add(preset.displayName());
        }
        nameInput.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_dropdown_item_1line, presetNames));
        nameInput.setText(existing == null ? "" : existing.name());
        form.addView(nameInput, matchWrap());

        int[] selectedColor = {existing == null ? UiUtils.ACCENT_CHOICES[0] : existing.accentColor()};
        LinearLayout swatches = horizontalRow();
        List<View> swatchViews = new ArrayList<>();
        Runnable refreshSwatches = () -> {
            for (View swatch : swatchViews) {
                int color = (Integer) swatch.getTag();
                swatch.setBackground(swatchBackground(color, color == selectedColor[0]));
            }
        };
        List<Integer> palette = new ArrayList<>();
        for (int color : UiUtils.ACCENT_CHOICES) {
            palette.add(color);
        }
        if (!palette.contains(selectedColor[0])) {
            palette.add(0, selectedColor[0]);
        }
        for (int index = 0; index < palette.size(); index++) {
            int color = palette.get(index);
            View swatch = new View(this);
            swatch.setId(SWATCH_IDS[index]);
            swatch.setTag(color);
            swatch.setContentDescription("Colour");
            swatch.setOnClickListener(view -> {
                selectedColor[0] = color;
                refreshSwatches.run();
            });
            int size = UiUtils.dp(this, SWATCH_TARGET_DP);
            LinearLayout.LayoutParams swatchParams = new LinearLayout.LayoutParams(size, size);
            swatches.addView(swatch, swatchParams);
            swatchViews.add(swatch);
        }
        refreshSwatches.run();
        HorizontalScrollView swatchScroller = new HorizontalScrollView(this);
        swatchScroller.setHorizontalScrollBarEnabled(false);
        swatchScroller.addView(swatches);
        LinearLayout.LayoutParams swatchScrollerParams = matchWrap();
        swatchScrollerParams.topMargin = UiUtils.dp(this, 10);
        form.addView(swatchScroller, swatchScrollerParams);

        // Choosing a known brand picks its colour, unless this is an edit of an existing card.
        nameInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                CardPreset preset = CardPreset.fromDisplayName(text.toString());
                if (existing == null && preset != null) {
                    selectedColor[0] = preset.accentColor();
                    refreshSwatches.run();
                }
            }
        });

        TextView formatLabel = UiUtils.text(this, "Barcode format", 13f, getColor(R.color.ink_muted), false);
        LinearLayout.LayoutParams formatLabelParams = matchWrap();
        formatLabelParams.topMargin = UiUtils.dp(this, 12);
        formatLabel.setId(R.id.card_format_label);
        form.addView(formatLabel, formatLabelParams);

        Spinner formatInput = new Spinner(this);
        formatInput.setId(R.id.card_format_input);
        List<String> formatLabels = new ArrayList<>();
        int selectedFormat = 0;
        for (int index = 0; index < MANUAL_FORMATS.length; index++) {
            formatLabels.add(UiUtils.formatLabel(MANUAL_FORMATS[index]));
            if (existing != null && MANUAL_FORMATS[index] == BarcodeRenderer.writableFormat(existing.format())) {
                selectedFormat = index;
            }
        }
        ArrayAdapter<String> formatAdapter =
                new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, formatLabels);
        formatAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        formatInput.setAdapter(formatAdapter);
        formatInput.setSelection(selectedFormat);
        form.addView(formatInput, matchWrap());

        EditText numberInput = new EditText(this);
        numberInput.setId(R.id.card_number_input);
        numberInput.setHint("Card number or code");
        numberInput.setSingleLine(true);
        numberInput.setTypeface(Typeface.MONOSPACE);
        numberInput.setFilters(new InputFilter[] {new InputFilter.LengthFilter(LoyaltyCard.MAX_VALUE_LENGTH)});
        numberInput.setText(existing == null ? "" : existing.value());
        LinearLayout.LayoutParams numberParams = matchWrap();
        numberParams.topMargin = UiUtils.dp(this, 6);
        form.addView(numberInput, numberParams);

        EditText codeInput = new EditText(this);
        codeInput.setId(R.id.card_code_input);
        codeInput.setHint(memberCodeHint(existing == null ? "" : existing.name()));
        codeInput.setSingleLine(true);
        codeInput.setInputType(InputType.TYPE_CLASS_NUMBER);
        codeInput.setText(existing == null ? "" : existing.memberCode());
        LinearLayout.LayoutParams codeParams = matchWrap();
        codeParams.topMargin = UiUtils.dp(this, 6);
        form.addView(codeInput, codeParams);
        nameInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable text) {
                codeInput.setHint(memberCodeHint(text.toString()));
            }
        });
        formatInput.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                numberInput.setInputType(isNumericFormat(MANUAL_FORMATS[position])
                        ? InputType.TYPE_CLASS_NUMBER
                        : InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
                numberInput.setSelection(numberInput.getText().length());
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });

        TextView help = UiUtils.text(
                this,
                "Type the number printed under the barcode, or use a screenshot to detect the number and format automatically.",
                13f,
                getColor(R.color.ink_muted),
                false);
        LinearLayout.LayoutParams helpParams = matchWrap();
        helpParams.topMargin = UiUtils.dp(this, 8);
        help.setId(R.id.card_help);
        form.addView(help, helpParams);

        ScrollView formScroller = new ScrollView(this);
        formScroller.addView(form);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(existing == null ? "Add card" : "Edit " + existing.name())
                .setView(formScroller)
                .setNegativeButton("Cancel", null)
                .setNeutralButton("From screenshot", null)
                .setPositiveButton("Save", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
                String name = validName(nameInput);
                if (name == null) {
                    return;
                }
                BarcodeFormat chosenFormat = MANUAL_FORMATS[formatInput.getSelectedItemPosition()];
                String value = LoyaltyCard.normalizeManualValue(numberInput.getText().toString(), chosenFormat);
                if (value.isEmpty()) {
                    numberInput.setError("Enter the card number");
                    return;
                }
                if (!BarcodeRenderer.canEncode(value, chosenFormat)) {
                    numberInput.setError("This is not a valid " + UiUtils.formatLabel(chosenFormat) + " value");
                    return;
                }
                String memberCode = validMemberCode(codeInput, name);
                if (memberCode == null) {
                    return;
                }
                LoyaltyCard card = new LoyaltyCard(
                        existing == null ? LoyaltyCard.newId() : existing.id(),
                        name,
                        selectedColor[0],
                        value,
                        chosenFormat,
                        memberCode);
                try {
                    validateRenderable(card);
                } catch (IllegalArgumentException exception) {
                    numberInput.setError("This number cannot be turned into a barcode");
                    return;
                }
                repository.save(card);
                dialog.dismiss();
                renderScreen();
                Toast.makeText(this, name + " saved locally", Toast.LENGTH_SHORT).show();
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(view -> {
                String name = validName(nameInput);
                if (name == null) {
                    return;
                }
                String memberCode = validMemberCode(codeInput, name);
                if (memberCode == null) {
                    return;
                }
                dialog.dismiss();
                importScreenshot(
                        existing == null ? LoyaltyCard.newId() : existing.id(), name, selectedColor[0], memberCode);
            });
        });
        dialog.show();
    }

    private String validName(EditText nameInput) {
        String name = nameInput.getText().toString().trim();
        if (name.isEmpty()) {
            nameInput.setError("Give the card a name");
            return null;
        }
        return name;
    }

    private static String memberCodeHint(String cardName) {
        int digits = CardTheme.memberCodeLengthFor(cardName);
        return digits > 0 ? digits + "-digit member code for the till" : "Member code for the till (optional)";
    }

    /** The typed member code ("" when left empty), or null after flagging the field when it is not valid. */
    private String validMemberCode(EditText codeInput, String cardName) {
        String code = codeInput.getText().toString().trim();
        if (code.isEmpty()) {
            return "";
        }
        int wantedDigits = CardTheme.memberCodeLengthFor(cardName);
        if (!LoyaltyCard.isValidMemberCode(code) || (wantedDigits > 0 && code.length() != wantedDigits)) {
            codeInput.setError(wantedDigits > 0
                    ? "Enter the " + wantedDigits + "-digit code"
                    : "Use 1 to " + LoyaltyCard.MAX_MEMBER_CODE_LENGTH + " digits");
            return null;
        }
        return code;
    }

    private static boolean isNumericFormat(BarcodeFormat format) {
        return switch (format) {
            case EAN_8, EAN_13, UPC_A, UPC_E, ITF -> true;
            default -> false;
        };
    }

    private Drawable swatchBackground(int color, boolean selected) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color);
        drawable.setStroke(UiUtils.dp(this, selected ? 4 : 1), selected ? getColor(R.color.ink) : getColor(R.color.swatch_ring));
        int inset = UiUtils.dp(this, SWATCH_INSET_DP);
        boolean rtl = getResources().getConfiguration().getLayoutDirection() == View.LAYOUT_DIRECTION_RTL;
        return new InsetDrawable(drawable, rtl ? 2 * inset : 0, inset, rtl ? 0 : 2 * inset, inset);
    }

    private void importScreenshot(String cardId, String name, int color, String memberCode) {
        importId = cardId;
        importName = name;
        importColor = color;
        importCode = memberCode;
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("image/*");
        startActivityForResult(intent, REQUEST_SCREENSHOT);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_SCREENSHOT || importId == null) {
            return;
        }
        String targetId = importId;
        String targetName = importName;
        int targetColor = importColor;
        String targetCode = importCode == null ? "" : importCode;
        importId = null;
        importName = null;
        importCode = null;
        if (resultCode != RESULT_OK || data == null) {
            return;
        }

        Uri image = data.getData();
        if (image == null) {
            showError("That image could not be opened.");
            return;
        }

        ProgressDialog progress = ProgressDialog.show(this, "Reading screenshot", "Looking for a barcode…", true, false);
        backgroundExecutor.execute(() -> {
            try {
                ScreenshotBarcodeDecoder.DecodedBarcode decoded =
                        ScreenshotBarcodeDecoder.decode(getContentResolver(), image);
                LoyaltyCard card = new LoyaltyCard(
                        targetId, targetName, targetColor, decoded.value(), decoded.format(), targetCode);
                validateRenderable(card);
                runOnUiThread(() -> {
                    if (isDestroyed()) {
                        return;
                    }
                    progress.dismiss();
                    repository.save(card);
                    renderScreen();
                    Toast.makeText(this, targetName + " saved locally", Toast.LENGTH_SHORT).show();
                });
            } catch (NotFoundException exception) {
                finishImportWithError(progress, "No supported barcode was found. Try a screenshot cropped around the barcode, or enter the number manually.");
            } catch (IOException exception) {
                finishImportWithError(progress, exception.getMessage());
            } catch (RuntimeException exception) {
                finishImportWithError(progress, "The barcode was found but could not be rendered. Enter the number manually instead.");
            }
        });
    }

    private void finishImportWithError(ProgressDialog progress, String message) {
        runOnUiThread(() -> {
            if (isDestroyed()) {
                return;
            }
            progress.dismiss();
            showError(message == null ? "The screenshot could not be read." : message);
        });
    }

    private void validateRenderable(LoyaltyCard card) {
        Bitmap check = BarcodeRenderer.render(card, 500, 150);
        check.recycle();
    }

    private void openFullscreen(LoyaltyCard card) {
        Intent intent = new Intent(this, FullscreenCardActivity.class);
        intent.putExtra(FullscreenCardActivity.EXTRA_CARD_ID, card.id());
        startActivity(intent);
    }

    private void pinWidget(LoyaltyCard card) {
        AppWidgetManager manager = AppWidgetManager.getInstance(this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager.isRequestPinAppWidgetSupported()) {
            repository.setPendingWidgetCard(card.id());
            Intent callbackIntent = new Intent(this, WidgetPinnedReceiver.class);
            callbackIntent.putExtra(WidgetPinnedReceiver.EXTRA_CARD_ID, card.id());
            // FLAG_CANCEL_CURRENT with one request code: only the latest pin request's callback is live.
            PendingIntent successCallback = PendingIntent.getBroadcast(
                    this,
                    0,
                    callbackIntent,
                    PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_MUTABLE);
            boolean requested = manager.requestPinAppWidget(
                    new ComponentName(this, RewardCardWidgetProvider.class),
                    null,
                    successCallback);
            if (requested) {
                Toast.makeText(
                        this,
                        "Confirm placement for " + card.name(),
                        Toast.LENGTH_LONG).show();
                return;
            }
            repository.clearPendingWidgetCard();
        }
        new AlertDialog.Builder(this)
                .setTitle("Add the widget from your launcher")
                .setMessage("Touch and hold an empty part of the home screen, choose Widgets, then choose Reward Cards Offline. You will be asked which saved card to display.")
                .setPositiveButton("OK", null)
                .show();
    }

    private void confirmDelete(LoyaltyCard card) {
        new AlertDialog.Builder(this)
                .setTitle("Remove " + card.name() + "?")
                .setMessage("The locally stored card number will be deleted. Any widget for this card will stop showing its barcode.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Remove", (dialog, which) -> {
                    repository.delete(card.id());
                    renderScreen();
                })
                .show();
    }

    private void showError(String message) {
        new AlertDialog.Builder(this)
                .setTitle("Could not import barcode")
                .setMessage(message)
                .setPositiveButton("OK", null)
                .show();
    }

    private LinearLayout horizontalRow() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        return row;
    }

    private void addWeighted(LinearLayout row, View view, int startMarginDp) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        params.setMarginStart(UiUtils.dp(this, startMarginDp));
        row.addView(view, params);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
    }
}
