package com.javadd.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.OpenableColumns;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public final class MainActivity extends Activity {

    private static final int REQ_INPUT = 101;
    private static final int REQ_LIBRARY = 102;
    private static final int REQ_RUNTIME = 103;

    private static final int BG = 0xFF0F1116;
    private static final int SURFACE = 0xFF191D26;
    private static final int SURFACE_HIGH = 0xFF252B39;
    private static final int ACCENT = 0xFF8AA9FF;
    private static final int TEXT = 0xFFE7E9F0;
    private static final int MUTED = 0xFF9AA1B2;
    private static final int OK = 0xFF7BD88F;
    private static final int ERROR = 0xFFFF8A8A;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private final StringBuilder logBuffer = new StringBuilder();
    private final Set<String> selectedTransformers = new LinkedHashSet<>();
    private final List<File> libraries = new ArrayList<>();

    private List<TransformerCatalog.Item> catalog = new ArrayList<>();
    private File inputJar;
    private File outputJar;
    private boolean logUpdatePending;

    private TextView inputValue;
    private TextView libraryValue;
    private TextView transformerValue;
    private TextView outputValue;
    private TextView statusView;
    private TextView logView;
    private ScrollView logScroll;
    private ProgressBar progress;
    private Button detectButton;
    private Button runButton;
    private Button shareButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        LogTap.install();
        LogTap.setSink(this::appendLog);
        RuntimeSupport.installJavaHome(this);
        catalog = TransformerCatalog.load(this);

        setContentView(buildUi());

        appendLog("Java DD 1.0 ready.");
        appendLog(catalog.size() + " transformers available.");
        appendLog("Pick a JAR, then detect the obfuscator or choose transformers by hand.");
    }

    // ---------------------------------------------------------------- actions

    private void pickInput() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_INPUT);
    }

    private void pickLibrary() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_LIBRARY);
    }

    private void pickRuntime() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, REQ_RUNTIME);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        Uri uri = data.getData();
        String name = safeName(displayName(uri));
        try {
            if (requestCode == REQ_INPUT) {
                File file = copy(uri, new File(getCacheDir(), "input"), name);
                inputJar = file;
                outputJar = null;
                inputValue.setText(file.getName() + "  (" + humanSize(file.length()) + ")");
                outputValue.setText("Not generated yet");
                shareButton.setEnabled(false);
                appendLog("Input: " + file.getName() + " (" + humanSize(file.length()) + ")");
            } else if (requestCode == REQ_LIBRARY) {
                File file = copy(uri, new File(getCacheDir(), "libs"), name);
                libraries.add(file);
                libraryValue.setText(libraries.size() + " library file(s)");
                appendLog("Library added: " + file.getName());
            } else if (requestCode == REQ_RUNTIME) {
                File file = copy(uri, new File(RuntimeSupport.javaHome(this), "lib"), name);
                RuntimeSupport.installJavaHome(this);
                appendLog("Runtime file added: " + file.getParentFile().getName() + "/" + file.getName());
                appendLog("java.home -> " + RuntimeSupport.javaHome(this).getAbsolutePath());
            }
        } catch (IOException e) {
            appendLog("Could not read the selected file: " + e);
            toast("Could not read the selected file");
        }
    }

    private void chooseTransformers() {
        final List<TransformerCatalog.Item> items = catalog;
        String[] labels = new String[items.size()];
        boolean[] checked = new boolean[items.size()];
        for (int i = 0; i < items.size(); i++) {
            TransformerCatalog.Item item = items.get(i);
            labels[i] = item.group + " / " + item.label;
            checked[i] = selectedTransformers.contains(item.className);
        }
        new AlertDialog.Builder(this)
                .setTitle("Transformers")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> {
                    if (isChecked) {
                        selectedTransformers.add(items.get(which).className);
                    } else {
                        selectedTransformers.remove(items.get(which).className);
                    }
                })
                .setPositiveButton("Done", (dialog, which) -> updateTransformerValue())
                .setNeutralButton("Clear", (dialog, which) -> {
                    selectedTransformers.clear();
                    updateTransformerValue();
                })
                .show();
    }

    private void startRun(boolean detect) {
        if (inputJar == null) {
            toast("Pick an input JAR first");
            return;
        }
        if (!detect && selectedTransformers.isEmpty()) {
            toast("Choose at least one transformer");
            return;
        }
        final File target = detect ? null
                : new File(getExternalFilesDir(null), baseName(inputJar.getName()) + "-deobf.jar");

        appendLog(detect ? "--- detecting obfuscators ---" : "--- running transformers ---");
        setBusy(true);
        Engine.start(inputJar, target, new ArrayList<>(libraries), detect,
                new ArrayList<>(selectedTransformers), new Engine.Listener() {
                    @Override
                    public void log(String message) {
                        appendLog(message);
                    }

                    @Override
                    public void done(boolean success, String summary) {
                        ui.post(() -> {
                            setBusy(false);
                            if (success && target != null) {
                                outputJar = target;
                                outputValue.setText(target.getName() + "  (" + humanSize(target.length()) + ")");
                                shareButton.setEnabled(true);
                            }
                            setStatus(success ? summary : "Failed - see log", success ? OK : ERROR);
                            appendLog(summary);
                        });
                    }
                });
    }

    private void shareOutput() {
        if (outputJar == null || !outputJar.isFile()) {
            toast("Nothing to share yet");
            return;
        }
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/java-archive");
        intent.putExtra(Intent.EXTRA_STREAM, SimpleFileProvider.uriFor(outputJar));
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        startActivity(Intent.createChooser(intent, "Share deobfuscated JAR"));
    }

    // ------------------------------------------------------------------- ui

    private View buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(18), dp(14), dp(18), dp(8));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(makeText("Java DD", 25, TEXT, Typeface.BOLD));
        titles.addView(makeText("Java deobfuscator - JAR in, deobfuscated JAR out", 12, MUTED, Typeface.NORMAL));
        header.addView(titles, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        progress = new ProgressBar(this);
        progress.setIndeterminate(true);
        progress.setVisibility(View.INVISIBLE);
        header.addView(progress, new LinearLayout.LayoutParams(dp(28), dp(28)));
        root.addView(header);

        statusView = makeText("Idle", 12, MUTED, Typeface.NORMAL);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        statusParams.topMargin = dp(4);
        statusParams.bottomMargin = dp(8);
        root.addView(statusView, statusParams);

        ScrollView controls = new ScrollView(this);
        controls.setFillViewport(true);
        LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);

        LinearLayout inputCard = card();
        inputCard.addView(makeText("INPUT", 11, MUTED, Typeface.BOLD));
        inputValue = makeText("No JAR selected", 14, TEXT, Typeface.NORMAL);
        inputCard.addView(inputValue);
        inputCard.addView(action("Pick input JAR", false, v -> pickInput()));
        column.addView(inputCard);

        LinearLayout libraryCard = card();
        libraryCard.addView(makeText("LIBRARIES ON THE CLASS PATH", 11, MUTED, Typeface.BOLD));
        libraryValue = makeText("None added", 14, TEXT, Typeface.NORMAL);
        libraryCard.addView(libraryValue);
        LinearLayout libraryRow = new LinearLayout(this);
        libraryRow.setOrientation(LinearLayout.HORIZONTAL);
        Button addLibrary = action("Add library JAR", false, v -> pickLibrary());
        Button addRuntime = action("Add Java 8 runtime", false, v -> pickRuntime());
        libraryRow.addView(addLibrary, rowParams(true));
        libraryRow.addView(addRuntime, rowParams(false));
        libraryCard.addView(libraryRow);
        column.addView(libraryCard);

        LinearLayout transformerCard = card();
        transformerCard.addView(makeText("TRANSFORMERS", 11, MUTED, Typeface.BOLD));
        transformerValue = makeText("None selected", 14, TEXT, Typeface.NORMAL);
        transformerCard.addView(transformerValue);
        LinearLayout transformerRow = new LinearLayout(this);
        transformerRow.setOrientation(LinearLayout.HORIZONTAL);
        Button choose = action("Choose...", false, v -> chooseTransformers());
        detectButton = action("Detect", false, v -> startRun(true));
        transformerRow.addView(choose, rowParams(true));
        transformerRow.addView(detectButton, rowParams(false));
        transformerCard.addView(transformerRow);
        column.addView(transformerCard);

        LinearLayout outputCard = card();
        outputCard.addView(makeText("OUTPUT", 11, MUTED, Typeface.BOLD));
        outputValue = makeText("Not generated yet", 14, TEXT, Typeface.NORMAL);
        outputCard.addView(outputValue);
        runButton = action("Run deobfuscation", true, v -> startRun(false));
        outputCard.addView(runButton);
        shareButton = action("Share output JAR", false, v -> shareOutput());
        shareButton.setEnabled(false);
        outputCard.addView(shareButton);
        column.addView(outputCard);

        TextView hint = makeText(
                "String decryption needs the Java 8 runtime classes: add rt.jar (and jce.jar, jsse.jar) with "
                        + "\"Add Java 8 runtime\". Obfuscated classes that reference other libraries also need those "
                        + "JARs added here.", 11, MUTED, Typeface.NORMAL);
        hint.setLineSpacing(dp(2), 1f);
        column.addView(hint, cardParams());

        controls.addView(column);
        root.addView(controls, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.2f));

        LinearLayout logCard = card();
        LinearLayout logHeader = new LinearLayout(this);
        logHeader.setOrientation(LinearLayout.HORIZONTAL);
        logHeader.setGravity(Gravity.CENTER_VERTICAL);
        logHeader.addView(makeText("LOG", 11, MUTED, Typeface.BOLD),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        Button clear = action("Clear", false, v -> {
            synchronized (logBuffer) {
                logBuffer.setLength(0);
            }
            logView.setText("");
        });
        LinearLayout.LayoutParams clearParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        clearParams.leftMargin = dp(8);
        logHeader.addView(clear, clearParams);
        logCard.addView(logHeader);

        logScroll = new ScrollView(this);
        logView = makeText("", 11, TEXT, Typeface.NORMAL);
        logView.setTypeface(Typeface.MONOSPACE);
        logScroll.addView(logView);
        logCard.addView(logScroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        root.addView(logCard, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        return root;
    }

    private LinearLayout card() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(rounded(SURFACE, 16));
        card.setPadding(dp(14), dp(12), dp(14), dp(12));
        card.setLayoutParams(cardParams());
        return card;
    }

    private LinearLayout.LayoutParams cardParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(10);
        return params;
    }

    private ViewGroup.LayoutParams rowParams(boolean left) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (left) {
            params.rightMargin = dp(6);
        } else {
            params.leftMargin = dp(6);
        }
        return params;
    }

    private Button action(String label, boolean primary, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        button.setTextColor(primary ? BG : TEXT);
        button.setBackground(rounded(primary ? ACCENT : SURFACE_HIGH, 14));
        button.setPadding(dp(14), dp(8), dp(14), dp(8));
        button.setMinHeight(0);
        button.setMinimumHeight(0);
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(10);
        button.setLayoutParams(params);
        return button;
    }

    private TextView makeText(String text, float sizeSp, int color, int style) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp);
        view.setTextColor(color);
        view.setTypeface(Typeface.DEFAULT, style);
        return view;
    }

    private GradientDrawable rounded(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radiusDp));
        return drawable;
    }

    private void setBusy(boolean busy) {
        progress.setVisibility(busy ? View.VISIBLE : View.INVISIBLE);
        detectButton.setEnabled(!busy);
        runButton.setEnabled(!busy);
        shareButton.setEnabled(!busy && outputJar != null);
        setStatus(busy ? "Running - this can take a while" : "Idle", busy ? ACCENT : MUTED);
    }

    private void setStatus(String text, int color) {
        statusView.setText(text);
        statusView.setTextColor(color);
    }

    private void updateTransformerValue() {
        transformerValue.setText(selectedTransformers.isEmpty()
                ? "None selected"
                : selectedTransformers.size() + " selected");
    }

    // ------------------------------------------------------------------- log

    private void appendLog(String line) {
        synchronized (logBuffer) {
            if (logBuffer.length() > 400000) {
                logBuffer.delete(0, logBuffer.length() - 200000);
            }
            logBuffer.append(line).append('\n');
        }
        if (!logUpdatePending) {
            logUpdatePending = true;
            ui.post(this::flushLog);
        }
    }

    private void flushLog() {
        String text;
        synchronized (logBuffer) {
            text = logBuffer.toString();
        }
        logUpdatePending = false;
        if (logView != null) {
            logView.setText(text);
        }
        if (logScroll != null) {
            logScroll.post(() -> logScroll.fullScroll(View.FOCUS_DOWN));
        }
    }

    // -------------------------------------------------------------- plumbing

    private File copy(Uri uri, File directory, String name) throws IOException {
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Could not create " + directory);
        }
        File target = new File(directory, name);
        try (InputStream in = getContentResolver().openInputStream(uri);
             FileOutputStream out = new FileOutputStream(target)) {
            if (in == null) {
                throw new IOException("No stream for " + uri);
            }
            byte[] buffer = new byte[64 * 1024];
            int read;
            while ((read = in.read(buffer)) > 0) {
                out.write(buffer, 0, read);
            }
        }
        return target;
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    String value = cursor.getString(index);
                    if (value != null && !value.isEmpty()) {
                        return value;
                    }
                }
            }
        } catch (RuntimeException ignored) {
            // fall through to the URI segment
        }
        String segment = uri.getLastPathSegment();
        return segment == null ? "input.bin" : segment;
    }

    private static String safeName(String name) {
        String cleaned = name.replaceAll("[^A-Za-z0-9._-]", "_");
        return cleaned.isEmpty() ? "input.bin" : cleaned;
    }

    private static String baseName(String name) {
        int dot = name.lastIndexOf('.');
        return dot > 0 ? name.substring(0, dot) : name;
    }

    private static String humanSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return (bytes / 1024) + " KiB";
        }
        return String.format(java.util.Locale.US, "%.1f MiB", bytes / (1024.0 * 1024.0));
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
