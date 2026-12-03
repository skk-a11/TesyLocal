package bg.tesylocal;

import android.app.AlertDialog;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Map;
import org.json.JSONObject;

/** Configuration and operating mode use distinct commands and confirmations. */
final class SettingsEditor {
  private final MainActivity a;
  private final String key, title, address, identity, temp, time, mode;
  private final boolean timed, sleep, delay, correction;
  private final String reportedStatus;

  static void edit(
      MainActivity a, JSONObject p, String k, String label, boolean timed, boolean delayed) {
    new SettingsEditor(a, p, k, label, timed, delayed).render();
  }

  private SettingsEditor(
      MainActivity a, JSONObject p, String k, String label, boolean timed, boolean delayed) {
    this.a = a;
    key = k;
    title = label;
    this.timed = timed;
    sleep = SettingValues.SLEEP.equals(k);
    delay = delayed;
    correction = "setTCorrection".equals(k);
    address = a.ip;
    identity = a.editorIdentity();
    JSONObject x = a.val(p, k);
    reportedStatus = a.validStatus(x) ? x.optString("status") : "";
    temp = SettingValues.number(x.opt("temp"));
    time = SettingValues.number(x.opt("time"));
    mode = a.val(p, "setMode").optString("name", "");
  }

  private void button(String title, boolean available, Runnable onClick) {
    TextView b = a.action(title, 15, a.fg, a.card, onClick);
    b.setEnabled(available && a.writable());
    if (!b.isEnabled()) b.setAlpha(.55f);
    a.panel.addView(b, new LinearLayout.LayoutParams(-1, -2));
    a.gap(a.panel, 8);
  }

  private void render() {
    boolean fields = (sleep || !temp.isEmpty()) && (!timed || !time.isEmpty());
    String summary = sleep ? "" : temp + " °C";
    if (timed) summary += (sleep ? "" : " · ") + time + a.tr(" мин.", " min");
    String warning = a.uncertain.contains(key) ? a.tr(" · Непотвърдено", " · Unconfirmed") : "";
    button(title + " · " + (fields ? summary : "—") + warning, fields, this::configure);
    if (!delay) return;

    boolean known = SettingValues.knownMode(mode);
    boolean active = "delay start".equals(mode);
    if (!known && !reportedStatus.isEmpty()) {
      a.text(
          a.panel,
          a.tr("Уредът съобщава статус ", "Device reports status ")
              + reportedStatus
              + a.tr(
                  ". Необходим е режим за промяна.",
                  ". A known operating mode is required to change it."),
          14);
    }
    boolean ready = fields && !a.uncertain.contains(key);
    if (ready) {
      try {
        SettingValues.configuration(key, true, temp, time);
      } catch (IllegalArgumentException e) {
        ready = false;
      }
    }
    String action =
        !known
            ? a.tr("Режимът е неизвестен", "Operating mode unknown")
            : active
                ? a.tr(
                    "Прекрати отложения старт и премини в ръчен режим",
                    "End delayed start and switch to Manual")
                : a.tr("Активирай отложен старт", "Activate delayed start");
    if (a.uncertain.contains("setMode")) action += a.tr(" · Непотвърдено", " · Unconfirmed");
    button(
        action, known && (active || ready) && !a.uncertain.contains("setMode"), this::confirmMode);
  }

  // A background refresh can replace the snapshot while this dialog is open.
  // An unrelated setting changing should not discard the user's draft.
  private boolean current(boolean changingMode) {
    if (!a.writable()
        || a.snapshot == null
        || !address.equals(a.ip)
        || identity == null
        || !identity.equals(a.editorIdentity())) return false;
    JSONObject x = a.val(a.snapshot, key);
    if (!sleep && !temp.equals(SettingValues.number(x.opt("temp")))) return false;
    if (timed && !time.equals(SettingValues.number(x.opt("time")))) return false;
    if (delay && !mode.equals(a.val(a.snapshot, "setMode").optString("name", ""))) return false;
    return !changingMode
        || (!a.uncertain.contains("setMode")
            && ("delay start".equals(mode) || !a.uncertain.contains(key)));
  }

  private void changed() {
    Toast.makeText(
            a,
            a.tr(
                "Проверете връзката и настройките и опитайте отново.",
                "Check the connection and current settings, then try again."),
            Toast.LENGTH_LONG)
        .show();
  }

  private void confirmMode() {
    if (!current(true)) {
      changed();
      return;
    }
    String message =
        "delay start".equals(mode)
            ? a.tr(
                "Ръчният режим може да включи отоплението веднага. Продължаване?",
                "Manual mode may start heating immediately. Continue?")
            : a.tr(
                    "Текущият режим ще бъде заменен. Отложен старт след ",
                    "Replace the current mode with delayed start in ")
                + time
                + a.tr(" мин. при ", " min at ")
                + temp
                + " °C?";
    new AlertDialog.Builder(a)
        .setTitle(title)
        .setMessage(message)
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) -> {
              if (!current(true)) {
                changed();
                return;
              }
              a.send("setMode", a.obj("name", SettingValues.nextMode(mode)));
            })
        .show();
  }

  private EditText input(LinearLayout form, String label, String value, int flags) {
    TextView caption = new TextView(a);
    caption.setText(label);
    form.addView(caption);
    EditText field = new EditText(a);
    field.setInputType(InputType.TYPE_CLASS_NUMBER | flags);
    field.setText(value);
    field.setContentDescription(label);
    form.addView(field);
    return field;
  }

  private void configure() {
    if (!current(false)) {
      changed();
      return;
    }
    LinearLayout form = new LinearLayout(a);
    form.setOrientation(LinearLayout.VERTICAL);
    int pad = a.dp(20);
    form.setPadding(pad, pad, pad, pad);
    EditText t =
        sleep
            ? null
            : input(
                form,
                a.tr("Температура", "Temperature") + (correction ? " (−5…5 °C)" : " (10…30 °C)"),
                temp,
                correction
                    ? InputType.TYPE_NUMBER_FLAG_DECIMAL | InputType.TYPE_NUMBER_FLAG_SIGNED
                    : 0);
    EditText m =
        !timed
            ? null
            : input(
                form,
                a.tr("Минути", "Minutes")
                    + " ("
                    + SettingValues.minMinutes(key)
                    + "…"
                    + SettingValues.maxMinutes(key)
                    + ")",
                time,
                0);
    TextView error = new TextView(a);
    form.addView(error);
    ScrollView scroll = new ScrollView(a);
    scroll.addView(form);
    AlertDialog dialog =
        new AlertDialog.Builder(a)
            .setTitle(title)
            .setView(scroll)
            .setNegativeButton(android.R.string.cancel, null)
            .setPositiveButton(a.tr("Запази", "Save"), null)
            .create();
    dialog.show();
    dialog
        .getButton(AlertDialog.BUTTON_POSITIVE)
        .setOnClickListener(
            v -> {
              if (!current(false)) {
                changed();
                return;
              }
              JSONObject payload;
              try {
                Map<String, Number> fields =
                    SettingValues.configuration(
                        key,
                        timed,
                        t == null ? "" : t.getText().toString(),
                        m == null ? "" : m.getText().toString());
                payload = new JSONObject(fields);
              } catch (IllegalArgumentException ex) {
                error.setText(
                    a.tr(
                        "Проверете стойностите и посочените граници.",
                        "Check the values and ranges shown above."));
                return;
              }
              dialog.dismiss();
              a.send(key, payload);
            });
  }
}
