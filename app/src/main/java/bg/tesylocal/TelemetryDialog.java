package bg.tesylocal;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.widget.*;
import java.time.Instant;
import java.util.ArrayDeque;
import org.json.JSONObject;

/** Temporary foreground observations, independent of the controls' cached snapshot. */
final class TelemetryDialog {
  private final MainActivity a;
  private final String host;
  private final boolean weekly;
  private final Handler timer = new Handler(Looper.getMainLooper());
  private final ArrayDeque<String> history = new ArrayDeque<>();
  private AlertDialog dialog;
  private TextView report;
  private Button sample;
  private CheckBox repeat;
  private boolean reading;
  private final Runnable tick = this::read;

  TelemetryDialog(MainActivity activity, String address, boolean weekly) {
    this.weekly = weekly;
    a = activity;
    host = address;
  }

  void open() {
    if (a.busy || a.pending != null || !a.valid(host)) {
      Toast.makeText(
              a, a.tr("Изчакайте и опитайте отново", "Wait and try again"), Toast.LENGTH_SHORT)
          .show();
      return;
    }
    LinearLayout box = a.column();
    int pad = a.dp(16);
    box.setPadding(pad, pad, pad, pad);
    TextView hint = new TextView(a);
    hint.setText(
        host
            + "\n"
            + a.tr(
                "Само четене. ? означава неизвестна стойност. Часовете са в UTC. До 60 проби се"
                    + " пазят до затваряне.",
                "Read only. ? means unknown. Times are UTC. Up to 60 samples are kept until you"
                    + " close this view."));
    if (weekly)
      hint.append(
          a.tr(
              "\nПробите съдържат часове и температури. Проверете ги преди споделяне.",
              "\nSamples include schedule times and temperatures. Review before sharing."));
    box.addView(hint);
    repeat = new CheckBox(a);
    repeat.setText(a.tr("Обновяване през 60 секунди", "Repeat every 60 seconds"));
    repeat.setOnCheckedChangeListener((v, b) -> schedule());
    box.addView(repeat);
    sample = new Button(a);
    sample.setText(a.tr("Прочети сега", "Read now"));
    sample.setOnClickListener(v -> read());
    box.addView(sample);
    report = new TextView(a);
    report.setTextIsSelectable(true);
    box.addView(report);
    ScrollView outer = new ScrollView(a);
    outer.addView(box);
    dialog =
        new AlertDialog.Builder(a)
            .setTitle(
                weekly
                    ? a.tr("Седмична програма", "Weekly schedule")
                    : a.tr("Локална телеметрия", "Local telemetry"))
            .setView(outer)
            .setNegativeButton(android.R.string.cancel, null)
            .setNeutralButton(a.tr("Копирай пробите", "Copy samples"), null)
            .create();
    dialog.setOnDismissListener(
        d -> {
          timer.removeCallbacks(tick);
          history.clear();
          if (a.telemetry == dialog) a.telemetry = null;
        });
    a.telemetry = dialog;
    dialog.show();
    dialog
        .getButton(AlertDialog.BUTTON_NEUTRAL)
        .setOnClickListener(
            v -> {
              if (history.isEmpty()) return;
              ClipboardManager cb =
                  (ClipboardManager) a.getSystemService(Context.CLIPBOARD_SERVICE);
              cb.setPrimaryClip(ClipData.newPlainText("TesyLocal", report.getText().toString()));
              Toast.makeText(a, a.tr("Копирано", "Copied"), Toast.LENGTH_SHORT).show();
            });
    read();
  }

  private void schedule() {
    timer.removeCallbacks(tick);
    if (dialog != null && dialog.isShowing() && repeat.isChecked() && !reading)
      timer.postDelayed(tick, 60000);
  }

  private void read() {
    if (reading || !dialog.isShowing() || a.isDestroyed() || a.isFinishing()) return;
    reading = true;
    sample.setEnabled(false);
    timer.removeCallbacks(tick);
    a.io.execute(
        () -> {
          Reading result;
          try {
            result = a.fetch(host);
          } catch (Exception ex) {
            result = null;
          }
          final Reading sampleReading = result;
          final String received = Instant.now().toString();
          a.runOnUiThread(
              () -> {
                if (!dialog.isShowing() || a.isDestroyed() || a.isFinishing() || !host.equals(a.ip))
                  return;
                String resultText;
                if (sampleReading == null) {
                  a.failed(false);
                  resultText = "getStatus failed or invalid response";
                } else if (!a.accept(sampleReading)) {
                  resultText = "Device identity mismatch. Sample rejected.";
                  repeat.setChecked(false);
                } else {
                  JSONObject payload = sampleReading.payload;
                  resultText =
                      weekly
                          ? WeeklyJson.inspect(payload)
                          : Telemetry.describe(
                              payload,
                              (obj, key) ->
                                  obj instanceof JSONObject ? ((JSONObject) obj).opt(key) : null);
                }
                a.schedule();
                a.render();
                String line = received + "\n" + resultText;
                history.addFirst(line);
                if (history.size() > 60) history.removeLast();
                int chars = 0;
                for (String item : history) chars += item.length();
                while (chars > 120000 && history.size() > 1) chars -= history.removeLast().length();
                report.setText(String.join("\n\n", history));
                reading = false;
                sample.setEnabled(true);
                schedule();
              });
        });
  }
}
