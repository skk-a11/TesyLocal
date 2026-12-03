package bg.tesylocal;

import android.app.*;
import android.content.*;
import android.net.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.util.concurrent.*;
import org.json.*;

public class MainActivity extends Activity {
  AlertDialog telemetry;

  boolean bulgarian;

  String tr(String bgText, String enText) {
    return bulgarian ? bgText : enText;
  }

  void switchLanguage(boolean bgLanguage) {
    if (bulgarian == bgLanguage) return;
    bulgarian = bgLanguage;
    getPreferences(0).edit().putString("language", bulgarian ? "bg" : "en").apply();
    String typed = address == null ? null : address.getText().toString();
    layout();
    render();
    if (page.equals("devices") && typed != null) address.setText(typed);
  }

  LinearLayout root, panel;
  TextView status;
  EditText address;
  String ip = "";
  boolean busy = false;
  JSONObject snapshot;
  final ExecutorService io = Executors.newSingleThreadExecutor();
  final Handler handler = new Handler();

  JSONObject obj(Object... a) {
    JSONObject j = new JSONObject();
    try {
      for (int i = 0; i < a.length; i += 2) j.put((String) a[i], a[i + 1]);
    } catch (Exception e) {
      throw new RuntimeException(e);
    }
    return j;
  }

  JSONObject call(String host, String cmd, JSONObject body, int timeout) throws Exception {
    HttpURLConnection c =
        (HttpURLConnection)
            new URL("http://" + host + "/" + cmd).openConnection(java.net.Proxy.NO_PROXY);
    try {
      c.setConnectTimeout(timeout);
      c.setReadTimeout(timeout);
      c.setInstanceFollowRedirects(false);
      c.setRequestMethod("POST");
      c.setDoOutput(true);
      c.setRequestProperty("Content-Type", "application/json");
      c.setRequestProperty("Connection", "close");
      try (OutputStream o = c.getOutputStream()) {
        o.write(body.toString().getBytes("UTF-8"));
      }
      if (c.getResponseCode() != 200) throw new IOException("HTTP " + c.getResponseCode());
      try (InputStream in = c.getInputStream()) {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        byte[] buf = new byte[2048];
        int n;
        while ((n = in.read(buf)) != -1) {
          b.write(buf, 0, n);
          if (b.size() > 65536) throw new IOException(tr("Голям отговор", "Response too large"));
        }
        JSONObject j = new JSONObject(b.toString("UTF-8"));
        if (j.optInt("code") != 200 || !cmd.equals(j.optString("command")))
          throw new IOException(tr("Невалиден отговор", "Invalid response"));
        return j;
      }
    } finally {
      c.disconnect();
    }
  }

  JSONObject read(String h, int t) throws Exception {
    return call(h, "getStatus", obj(), t).getJSONObject("payload");
  }

  JSONObject discover(String h, int t) throws Exception {
    JSONObject p = read(h, t);
    for (String k :
        new String[] {"onOff", "setTemp", "setMode", "setComfortTemp", "setAntiFrost"}) {
      JSONObject x = p.getJSONObject(k).getJSONObject("payload");
      String field = k.equals("setMode") ? "name" : k.endsWith("Temp") ? "temp" : "status";
      if (!x.has(field) || x.isNull(field)) throw new IOException(tr("Липсва ", "Missing ") + k);
      if (field.equals("status") && !validStatus(x))
        throw new IOException(tr("Невалиден статус", "Invalid status"));
      if (field.equals("temp") && !(x.get(field) instanceof Number))
        throw new IOException(tr("Невалидна температура", "Invalid temperature"));
    }
    return p;
  }

  boolean validStatus(JSONObject x) {
    return "on".equals(x.optString("status")) || "off".equals(x.optString("status"));
  }

  @Override
  protected void onDestroy() {
    handler.removeCallbacksAndMessages(null);
    io.shutdownNow();
    super.onDestroy();
  }

  JSONObject val(JSONObject p, String k) {
    return Reading.value(p, k);
  }

  int bg = 0xff111820, card = 0xff202b36, fg = 0xfff5f7fa, muted = 0xffaab7c4, accent = 0xffef9b4c;
  boolean dark = true;
  String page = "home";
  LinearLayout nav;
  ScrollView scroll;

  android.graphics.drawable.GradientDrawable shape(int color, int radius) {
    android.graphics.drawable.GradientDrawable d = new android.graphics.drawable.GradientDrawable();
    d.setColor(color);
    d.setCornerRadius(dp(radius));
    return d;
  }

  TextView label(String s, int size, int color) {
    TextView t = new TextView(this);
    t.setText(s);
    t.setTextSize(size);
    t.setTextColor(color);
    t.setGravity(Gravity.CENTER_VERTICAL);
    return t;
  }

  LinearLayout column() {
    LinearLayout l = new LinearLayout(this);
    l.setOrientation(1);
    return l;
  }

  LinearLayout row() {
    LinearLayout l = new LinearLayout(this);
    l.setGravity(Gravity.CENTER_VERTICAL);
    return l;
  }

  void gap(LinearLayout l, int n) {
    View v = new View(this);
    l.addView(v, new LinearLayout.LayoutParams(1, dp(n)));
  }

  void text(LinearLayout l, String s, int size) {
    TextView t = label(s, size, fg);
    t.setPadding(0, dp(8), 0, dp(8));
    l.addView(t);
  }

  TextView action(String s, int size, int color, int fill, Runnable r) {
    TextView t = label(s, size, color);
    t.setGravity(Gravity.CENTER);
    t.setBackground(shape(fill, 18));
    t.setMinHeight(dp(48));
    t.setPadding(dp(10), dp(6), dp(10), dp(6));
    t.setOnClickListener(v -> r.run());
    return t;
  }

  void button(LinearLayout l, String s, Runnable r) {
    TextView t = action(s, 15, fg, card, r);
    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
    lp.topMargin = dp(6);
    l.addView(t, lp);
  }

  void localButton(String title, Runnable action) {
    button(panel, title, action);
    panel.getChildAt(panel.getChildCount() - 1).setTag(Boolean.TRUE);
  }

  void theme() {
    dark = getPreferences(0).getBoolean("dark", true);
    bg = dark ? 0xff111820 : 0xffedf1f5;
    card = dark ? 0xff202b36 : 0xffffffff;
    fg = dark ? 0xfff5f7fa : 0xff19232d;
    muted = dark ? 0xffaab7c4 : 0xff526575;
    getWindow().setStatusBarColor(bg);
    getWindow().setNavigationBarColor(bg);
    getWindow()
        .getDecorView()
        .setSystemUiVisibility(
            dark
                ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
  }

  void layout() {
    theme();
    root = column();
    root.setBackgroundColor(bg);
    root.setPadding(dp(16), dp(8), dp(16), dp(8));
    LinearLayout top = row();
    TextView brand = label("TESY Local", 24, fg);
    brand.setTypeface(null, 1);
    top.addView(brand, new LinearLayout.LayoutParams(0, dp(48), 1));
    top.addView(
        action(
            dark ? "☀" : "☾",
            23,
            accent,
            card,
            () -> {
              getPreferences(0).edit().putBoolean("dark", !dark).apply();
              layout();
              render();
            }),
        new LinearLayout.LayoutParams(dp(48), dp(48)));
    TextView refresh = action("↻", 26, accent, card, () -> refresh());
    LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(48), dp(48));
    rp.leftMargin = dp(8);
    top.addView(refresh, rp);
    root.addView(top);
    status = label("", 12, muted);
    root.addView(status);
    scroll = new ScrollView(this);
    scroll.setFillViewport(false);
    panel = column();
    scroll.addView(panel);
    root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
    nav = row();
    root.addView(nav);
    setContentView(root);
  }

  void render() {
    updateStatus();
    panel.removeAllViews();
    nav.removeAllViews();
    String[] pages = {"devices", "home", "settings"},
        names =
            {
              tr("▦\nУреди", "▦\nDevices"),
              tr("⌂\nНачало", "⌂\nHome"),
              tr("⚙\nНастройки", "⚙\nSettings")
            };
    for (int i = 0; i < 3; i++) {
      final String dest = pages[i];
      TextView t =
          action(
              names[i],
              12,
              page.equals(dest) ? accent : muted,
              bg,
              () -> {
                page = dest;
                render();
                scroll.scrollTo(0, 0);
              });
      t.setPadding(0, 0, 0, 0);
      nav.addView(t, new LinearLayout.LayoutParams(0, dp(60), 1));
    }
    if (page.equals("devices")) {
      renderDevices();
      return;
    }
    if (ip.isEmpty()) {
      text(panel, tr("Няма избран конвектор", "No convector selected"), 18);
      button(
          panel,
          tr("Избери конвектор", "Select convector"),
          () -> {
            page = "devices";
            render();
          });
      return;
    }
    JSONObject p = snapshot == null ? obj() : snapshot;
    if (page.equals("settings")) renderSettings(p);
    else home(p);
    if (!writable()) {
      for (int i = 0; i < panel.getChildCount(); i++) {
        if (Boolean.TRUE.equals(panel.getChildAt(i).getTag())) continue;
        lockTree(panel.getChildAt(i));
        panel.getChildAt(i).setAlpha(.55f);
      }
    }
  }

  void renderDevices() {
    LinearLayout heading = row();
    TextView headingText = label(tr("Моите конвектори", "My convectors"), 21, fg);
    heading.addView(headingText, new LinearLayout.LayoutParams(0, -2, 1));
    for (String language : new String[] {"BG", "EN"}) {
      final boolean isBg = language.equals("BG");
      TextView choice =
          action(
              language,
              11,
              bulgarian == isBg ? 0xff17212b : fg,
              bulgarian == isBg ? accent : card,
              () -> switchLanguage(isBg));
      choice.setPadding(0, 0, 0, 0);
      choice.setSingleLine(true);
      choice.setIncludeFontPadding(false);
      choice.setAutoSizeTextTypeUniformWithConfiguration(
          8, 11, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(44), dp(44));
      lp.leftMargin = dp(4);
      heading.addView(choice, lp);
    }
    panel.addView(heading);
    for (DeviceBook.Entry e : book.entries()) {
      button(
          panel,
          e.name
              + " · "
              + (e.model.isEmpty() ? "" : e.model + " · ")
              + e.host
              + (!e.stable() ? tr(" · само IP", " · IP only") : ""),
          () -> select(e.host));
      button(panel, tr("Премахни ", "Forget ") + e.host, () -> forget(e.host));
    }
    for (String h : discovered) if (book.get(h) == null) button(panel, h, () -> select(h));
    address = new EditText(this);
    address.setTextColor(fg);
    address.setHintTextColor(muted);
    address.setSingleLine();
    address.setText(ip);
    panel.addView(address);
    button(
        panel, tr("Добави по IP", "Add by IP"), () -> select(address.getText().toString().trim()));
    button(panel, tr("Автоматично откриване", "Scan for devices"), () -> scan());
    if (!ip.isEmpty()) button(panel, tr("Преименувай", "Rename"), () -> rename());
  }

  final DeviceBook book = new DeviceBook();
  final ControlState state = new ControlState();
  final Set<String> uncertain = state.expected.keySet();
  final Set<String> discovered = new TreeSet<>();
  boolean foreground, identityConflict;
  String loadedId = "", lastSeen = "", notice = "";

  long now() {
    return SystemClock.elapsedRealtime();
  }

  boolean writable() {
    return foreground
        && !isFinishing()
        && !isDestroyed()
        && !busy
        && snapshot != null
        && state.fresh(now())
        && !identityConflict;
  }

  String editorIdentity() {
    DeviceBook.Entry e = book.get(ip);
    return e == null ? "" : e.id;
  }

  String modelLabel() {
    DeviceBook.Entry e = book.get(ip);
    String model =
        e == null || e.model.isEmpty() ? tr("Конвектор TESY", "TESY convector") : e.model;
    return model + " · " + ip + (e != null && !e.stable() ? tr(" · само IP", " · IP only") : "");
  }

  void cancelDraft() {
    if (pending != null) handler.removeCallbacks(pending);
    pending = null;
  }

  final Runnable poll =
      new Runnable() {
        public void run() {
          if (!foreground || ip.isEmpty()) return;
          if (ControlState.canPoll(foreground, busy, pending != null, !ip.isEmpty())) refresh();
          else handler.postDelayed(this, 1000);
        }
      };
  final Runnable expire =
      () -> {
        if (!state.fresh(now())) {
          cancelDraft();
          render();
        }
      };

  void schedule() {
    handler.removeCallbacks(poll);
    if (foreground && !ip.isEmpty()) handler.postDelayed(poll, ControlState.POLL_MS);
  }

  @Override
  protected void onResume() {
    super.onResume();
    foreground = true;
    if (!busy) refresh();
    else render();
    schedule();
  }

  @Override
  protected void onPause() {
    foreground = false;
    handler.removeCallbacks(poll);
    cancelDraft();
    super.onPause();
  }

  @Override
  protected void onStop() {
    if (telemetry != null) telemetry.dismiss();
    state.failed();
    super.onStop();
  }

  public void onCreate(Bundle b) {
    super.onCreate(b);
    bulgarian =
        "bg"
            .equals(
                getPreferences(0)
                    .getString(
                        "language",
                        getResources().getConfiguration().getLocales().get(0).getLanguage()));
    try {
      JSONObject devices = new JSONObject(getPreferences(0).getString("devices", "{}"));
      Iterator<String> keys = devices.keys();
      while (keys.hasNext()) {
        String h = keys.next();
        if (!valid(h)) continue;
        JSONObject e = devices.optJSONObject(h);
        if (e == null) book.restore(h, "", devices.optString(h, "TESY"), "");
        else book.restore(h, e.optString("id"), e.optString("name", "TESY"), e.optString("model"));
      }
    } catch (Exception ignored) {
    }
    layout();
    String last = getPreferences(0).getString("lastIp", "");
    if (valid(last)) ip = last;
    else page = "devices";
    loadExpected(editorIdentity());
    render();
  }

  void updateDevices() {
    JSONObject devices = obj();
    try {
      for (DeviceBook.Entry e : book.entries())
        devices.put(e.host, obj("id", e.id, "name", e.name, "model", e.model));
    } catch (JSONException ex) {
      throw new IllegalStateException(ex);
    }
    getPreferences(0)
        .edit()
        .putString("devices", devices.toString())
        .putString("lastIp", ip)
        .apply();
  }

  Map<String, Object> fields(JSONObject x) {
    Map<String, Object> m = new LinkedHashMap<>();
    Iterator<String> it = x.keys();
    while (it.hasNext()) {
      String k = it.next();
      m.put(k, x.opt(k));
    }
    return m;
  }

  void loadExpected(String id) {
    if (id.equals(loadedId)) return;
    loadedId = id;
    state.expected.clear();
    if (id.isEmpty()) return;
    try {
      JSONObject data = new JSONObject(getPreferences(0).getString("expected." + id, "{}"));
      Iterator<String> it = data.keys();
      while (it.hasNext()) {
        String k = it.next();
        state.expect(k, fields(data.getJSONObject(k)));
      }
    } catch (JSONException ignored) {
    }
  }

  void persistExpected() {
    if (!loadedId.isEmpty())
      getPreferences(0)
          .edit()
          .putString("expected." + loadedId, new JSONObject(state.expected).toString())
          .apply();
  }

  void forget(String h) {
    if (busy) return;
    new AlertDialog.Builder(this)
        .setMessage(
            tr(
                "Премахване на запаметения уред от телефона?",
                "Forget this saved device on this phone?"))
        .setNegativeButton(android.R.string.cancel, null)
        .setPositiveButton(
            android.R.string.ok,
            (d, w) -> {
              if (busy) return;
              DeviceBook.Entry e = book.get(h);
              if (e != null) getPreferences(0).edit().remove("expected." + e.id).apply();
              book.forget(h);
              discovered.remove(h);
              if (h.equals(ip)) {
                cancelDraft();
                ip = "";
                snapshot = null;
                lastSeen = "";
                state.failed();
                loadExpected("");
                identityConflict = false;
              }
              updateDevices();
              render();
            })
        .show();
  }

  void rename() {
    if (ip.isEmpty() || busy || book.get(ip) == null) return;
    final String id = editorIdentity();
    EditText e = new EditText(this);
    e.setText(book.get(ip).name);
    new AlertDialog.Builder(this)
        .setTitle(tr("Име на конвектора", "Convector name"))
        .setView(e)
        .setPositiveButton(
            tr("Запази", "Save"),
            (d, w) -> {
              if (!id.equals(editorIdentity())) return;
              book.rename(ip, e.getText().toString().trim());
              updateDevices();
              render();
            })
        .setNegativeButton(android.R.string.cancel, null)
        .show();
  }

  Reading fetch(String host) throws Exception {
    Reading r = new Reading(call(host, "getStatus", obj(), 5000));
    r.validate();
    return r;
  }

  boolean accept(Reading r) {
    String prior = editorIdentity();
    DeviceBook.Entry e = book.accept(ip, r.id, r.model);
    if (e == null) {
      failed(true);
      return false;
    }
    if (!prior.isEmpty() && prior.startsWith("ip:") && !prior.equals(e.id)) {
      Map<String, Map<String, Object>> old = new LinkedHashMap<>(state.expected);
      loadExpected(e.id);
      old.forEach(state::expect);
      getPreferences(0).edit().remove("expected." + prior).apply();
    } else loadExpected(e.id);
    discovered.remove(ip);
    updateDevices();
    identityConflict = false;
    snapshot = r.payload;
    notice = "";
    lastSeen = new java.text.SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
    state.observe(now(), (k, f) -> val(snapshot, k).opt(f));
    persistExpected();
    handler.removeCallbacks(expire);
    handler.postDelayed(expire, ControlState.EXPIRE_MS);
    return true;
  }

  void failed(boolean conflict) {
    identityConflict = conflict;
    state.failed();
    cancelDraft();
    notice = "";
  }

  void finishRequest() {
    busy = false;
    schedule();
    if ("devices".equals(page) && address != null && address.hasFocus() && !identityConflict) {
      updateStatus();
      return;
    }
    render();
  }

  void select(String h) {
    if (busy || !valid(h)) {
      if (!busy) status.setText(tr("Невалиден IP адрес", "Invalid IP address"));
      return;
    }
    cancelDraft();
    if (!h.equals(ip)) {
      ip = h;
      snapshot = null;
      lastSeen = "";
      identityConflict = false;
      state.failed();
      loadExpected(editorIdentity());
    }
    page = "home";
    refresh();
  }

  void refresh() {
    if (ip.isEmpty() || busy || pending != null || !foreground) return;
    final String host = ip;
    busy = true;
    if (!"devices".equals(page)) render();
    else updateStatus();
    io.execute(
        () -> {
          Reading result;
          try {
            result = fetch(host);
          } catch (Exception error) {
            result = null;
          }
          final Reading r = result;
          runOnUiThread(
              () -> {
                if (isDestroyed() || !host.equals(ip)) return;
                if (r == null) failed(false);
                else accept(r);
                finishRequest();
              });
        });
  }

  String settingName(String key) {
    switch (key) {
      case "onOff":
        return tr("Захранване", "Power");
      case "setMode":
        return tr("Режим", "Mode");
      case "setTemp":
        return tr("Температура", "Target temperature");
      case "setSleepTemp":
        return tr("Нощен режим", "Sleep duration");
      case "setDelayedStart":
        return tr("Отложен старт", "Delayed start settings");
      case "setComfortTemp":
        return tr("Комфорт", "Comfort");
      case "setEcoTemp":
        return "ECO";
      case "setAdaptiveStart":
        return tr("Адаптивен старт", "Adaptive start");
      case "setOpenedWindow":
        return tr("Отворен прозорец", "Open window detection");
      case "setAntiFrost":
        return tr("Защита от замръзване", "Anti-frost");
      case "setLockDevice":
        return tr("Заключване за деца", "Child lock");
      case "setTCorrection":
        return tr("Температурна корекция", "Temperature correction");
      case "setUV":
        return "UV";
      default:
        return key;
    }
  }

  void updateStatus() {
    boolean stale = !ip.isEmpty() && !state.fresh(now());
    String msg =
        ip.isEmpty()
            ? ""
            : identityConflict
                ? tr(
                    "Различен или непотвърден уред. Проверете адреса.",
                    "Device identity changed or missing. Check the address.")
                : stale
                    ? (busy && snapshot == null
                        ? tr("Свързване…", "Connecting…")
                        : tr(
                            "Няма актуални данни. Управлението е блокирано.",
                            "Stale or unavailable. Controls locked."))
                    : busy ? tr("Обновяване…", "Updating…") : tr("Свързан", "Connected");
    if (!lastSeen.isEmpty()) msg += " · " + tr("Последни данни ", "Last read ") + lastSeen;
    if (!uncertain.isEmpty()) {
      java.util.List<String> names = new ArrayList<>();
      for (String key : uncertain) names.add(settingName(key));
      msg += "\n" + tr("Непотвърдено · ", "Unconfirmed · ") + String.join(", ", names);
    }
    if (!notice.isEmpty()) msg += "\n" + notice;
    status.setTextColor(stale || !uncertain.isEmpty() ? accent : muted);
    status.setText(msg);
  }

  void lockTree(View v) {
    v.setEnabled(false);
    if (v instanceof ViewGroup)
      for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++)
        lockTree(((ViewGroup) v).getChildAt(i));
  }

  boolean valid(String h) {
    if (!h.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) return false;
    for (String s : h.split("\\.")) if (Integer.parseInt(s) > 255) return false;
    return true;
  }

  void send(String key, JSONObject body) {
    command(key, body, null);
  }

  void manualTemp(int n) {
    if (!writable()) return;
    String mode = val(snapshot, "setMode").optString("name");
    if (!SettingValues.knownMode(mode) || mode.equals("delay start")) return;
    if (mode.equals("comfort") || mode.equals("eco") || mode.equals("sleep"))
      command("setMode", obj("name", "heating"), n);
    else send("setTemp", obj("temp", n));
  }

  void command(String key, JSONObject body, Integer nextTemp) {
    if (!writable()) return;
    cancelDraft();
    final String host = ip, identity = editorIdentity();
    final JSONObject before = snapshot;
    busy = true;
    render();
    // Confirm the destination and relevant fields immediately before dispatch.
    io.execute(
        () -> {
          Reading pre;
          try {
            pre = fetch(host);
          } catch (Exception error) {
            pre = null;
          }
          final Reading r = pre;
          runOnUiThread(
              () -> {
                if (isDestroyed() || !host.equals(ip)) return;
                if (r == null) {
                  failed(false);
                  finishRequest();
                  return;
                }
                if (!accept(r)) {
                  finishRequest();
                  return;
                }
                if (!foreground
                    || isFinishing()
                    || !identity.equals(editorIdentity())
                    || !Reading.unchanged(before, snapshot, key, body)) {
                  notice =
                      tr(
                          "Промяната не е изпратена. Проверете настройките.",
                          "Change not sent. Review current settings.");
                  finishRequest();
                  return;
                }
                state.expect(key, fields(body));
                persistExpected();
                io.execute(() -> writeOnce(host, key, body, nextTemp));
              });
        });
  }

  void writeOnce(String host, String key, JSONObject body, Integer nextTemp) {
    // A timed-out write may have reached the device. Only retry the read.
    try {
      call(host, key, body, 5000);
    } catch (Exception ignored) {
    }
    Reading result = null;
    for (int delay : new int[] {350, 1000}) {
      try {
        Thread.sleep(delay);
        result = fetch(host);
      } catch (InterruptedException stopped) {
        Thread.currentThread().interrupt();
        return;
      } catch (Exception error) {
        result = null;
      }
      if (result != null && result.confirms(key, body)) break;
    }
    final Reading r = result;
    runOnUiThread(
        () -> {
          if (isDestroyed() || !host.equals(ip)) return;
          boolean ok = false;
          if (r == null) failed(false);
          else ok = accept(r) && !uncertain.contains(key);
          finishRequest();
          if (nextTemp != null) {
            if (ok && writable()) send("setTemp", obj("temp", nextTemp));
            else {
              notice = tr("Температурата не е изпратена.", "Temperature was not sent.");
              updateStatus();
            }
          }
        });
  }

  void toggle(JSONObject p, String k, String title) {
    JSONObject x = val(p, k);
    boolean known = validStatus(x);
    boolean enabled = "on".equals(x.optString("status"));
    LinearLayout r = row();
    r.setBackground(shape(card, 16));
    r.setPadding(dp(12), dp(8), dp(12), dp(8));
    LinearLayout labels = column();
    labels.addView(label(title, 15, fg));
    labels.addView(
        label(
            uncertain.contains(k)
                ? tr("Непотвърдено", "Unconfirmed")
                : known
                    ? (enabled ? tr("Активирана", "Enabled") : tr("Деактивирана", "Disabled"))
                    : "--",
            12,
            muted));
    r.addView(labels, new LinearLayout.LayoutParams(0, dp(48), 1));
    Switch sw = new Switch(this);
    sw.setChecked(enabled);
    sw.setEnabled(known);
    sw.setThumbTintList(
        new android.content.res.ColorStateList(
            new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
            new int[] {0xff71dfa8, 0xffaab7c4}));
    sw.setTrackTintList(
        new android.content.res.ColorStateList(
            new int[][] {new int[] {android.R.attr.state_checked}, new int[] {}},
            new int[] {0xff29976b, 0xff737e88}));
    r.addView(sw);
    panel.addView(r);
    gap(panel, 8);
    sw.setOnCheckedChangeListener(
        (v, checked) -> {
          if (busy) {
            render();
            return;
          }
          send(k, obj("status", checked ? "on" : "off"));
        });
  }

  void edit(JSONObject p, String k, String title, boolean timed, boolean delayed) {
    SettingsEditor.edit(this, p, k, title, timed, delayed);
  }

  int draft;
  Runnable pending;

  void home(JSONObject p) {
    gap(panel, 12);
    LinearLayout header = row();
    LinearLayout names = column();
    TextView name = label(book.get(ip) == null ? "TESY" : book.get(ip).name, 23, fg);
    name.setTypeface(null, 1);
    names.addView(name);
    names.addView(label(modelLabel(), 12, muted));
    header.addView(names, new LinearLayout.LayoutParams(0, -2, 1));
    boolean modeKnown = SettingValues.knownMode(val(p, "setMode").optString("name"));
    boolean powerKnown = validStatus(val(p, "onOff"));
    boolean on = "on".equals(val(p, "onOff").optString("status"));
    TextView power =
        action(
            "⏼",
            28,
            on ? 0xff71dfa8 : muted,
            on ? 0xff214b3b : card,
            () -> send("onOff", obj("status", on ? "off" : "on")));
    power.setText("I/O");
    power.setTextSize(16);
    power.setContentDescription(tr("Включване или изключване", "Power on or off"));
    power.setBackground(shape(on ? 0xff214b3b : card, 28));
    power.setEnabled(powerKnown);
    if (uncertain.contains("onOff")) power.setBackground(shape(card, 28));
    header.addView(power, new LinearLayout.LayoutParams(dp(54), dp(54)));
    panel.addView(header);
    gap(panel, 8);
    if ("delay start".equals(val(p, "setMode").optString("name")))
      text(panel, tr("Активен отложен старт", "Delayed start active"), 16);
    draft = val(p, tempKey(p)).optInt("temp", -1);
    Dial dial = new Dial();
    int w =
        (int)
            (getResources().getDisplayMetrics().widthPixels
                / getResources().getDisplayMetrics().density);
    panel.addView(
        dial, new LinearLayout.LayoutParams(-1, dp(Math.min(265, Math.max(210, w - 50)))));
    LinearLayout controls = row();
    controls.setGravity(Gravity.CENTER);
    for (int delta : new int[] {-1, 1}) {
      TextView b = action(delta < 0 ? "−" : "+", 30, fg, card, () -> adjust(delta, dial));
      b.setBackground(shape(card, 29));
      LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(58), dp(58));
      lp.setMargins(dp(22), 0, dp(22), 0);
      b.setEnabled(
          modeKnown && draft >= 0 && !"delay start".equals(val(p, "setMode").optString("name")));
      controls.addView(b, lp);
    }
    panel.addView(controls);
    gap(panel, 18);
    String[] keys = {"setTemp", "setComfortTemp", "setEcoTemp", "setSleepTemp"},
        titles = {tr("Ръчен", "Manual"), tr("Комфорт", "Comfort"), "ECO", tr("Нощен", "Night")},
        modes = {"heating", "comfort", "eco", "sleep"};
    for (int j = 0; j < 2; j++) {
      LinearLayout line = row();
      for (int i = j * 2; i < j * 2 + 2; i++) {
        final String mode = modes[i];
        boolean active =
            mode.equals(val(p, "setMode").optString("name")) && !uncertain.contains("setMode");
        LinearLayout tile = column();
        tile.setGravity(Gravity.CENTER);
        tile.setBackground(shape(active ? accent : card, 16));
        int color = active ? 0xff17212b : fg;
        TextView a = label(titles[i], 16, color);
        a.setGravity(Gravity.CENTER);
        tile.addView(a);
        String duration =
            i >= 2 && val(p, keys[i]).has("time")
                ? " · " + val(p, keys[i]).optInt("time") + tr(" мин", " min")
                : "";
        TextView t =
            label(
                (i == 3
                    ? val(p, keys[i]).optString("time", "—") + tr(" мин", " min")
                    : val(p, keys[i]).optString("temp", "--") + "°" + duration),
                16,
                color);
        t.setGravity(Gravity.CENTER);
        tile.addView(t);
        tile.setEnabled(modeKnown && on && powerKnown);
        tile.setOnClickListener(
            v -> {
              if (on && powerKnown) send("setMode", obj("name", mode));
            });
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(72), 1);
        lp.setMargins(dp(4), dp(4), dp(4), dp(4));
        line.addView(tile, lp);
      }
      panel.addView(line);
    }
    gap(panel, 14);
    toggle(p, "setAntiFrost", tr("Защита от замръзване", "Anti-frost protection"));
  }

  int dp(int n) {
    return Math.round(n * getResources().getDisplayMetrics().density);
  }

  class Dial extends View {
    android.graphics.Paint paint = new android.graphics.Paint(3);

    Dial() {
      super(MainActivity.this);
    }

    protected void onDraw(android.graphics.Canvas c) {
      super.onDraw(c);
      float x = getWidth() / 2f, y = getHeight() / 2f, r = Math.min(x, y) - dp(14);
      paint.setStyle(android.graphics.Paint.Style.STROKE);
      paint.setStrokeWidth(dp(9));
      paint.setStrokeCap(android.graphics.Paint.Cap.ROUND);
      paint.setColor(0xff45515e);
      c.drawArc(x - r, y - r, x + r, y + r, 135, 270, false, paint);
      paint.setColor(
          snapshot != null && "on".equals(val(snapshot, "onOff").optString("status"))
              ? accent
              : muted);
      c.drawArc(
          x - r,
          y - r,
          x + r,
          y + r,
          135,
          270 * Math.max(0, Math.min(1, (draft - 10) / 20f)),
          false,
          paint);
      paint.setStyle(android.graphics.Paint.Style.FILL);
      paint.setTextAlign(android.graphics.Paint.Align.CENTER);
      paint.setColor(fg);
      paint.setTextSize(dp(12));
      paint.setColor(
          snapshot != null && "on".equals(val(snapshot, "onOff").optString("status"))
              ? 0xff42b98b
              : muted);
      c.drawText(
          snapshot != null && "on".equals(val(snapshot, "onOff").optString("status"))
              ? tr("ВКЛЮЧЕН", "ON")
              : snapshot != null && validStatus(val(snapshot, "onOff"))
                  ? tr("ИЗКЛЮЧЕН", "OFF")
                  : "--",
          x,
          y - dp(53),
          paint);
      paint.setColor(
          (uncertain.contains(tempKey(snapshot)) || uncertain.contains("setMode")) ? muted : fg);
      paint.setTextSize(dp(62));
      c.drawText(
          draft < 0
              ? "--°"
              : draft
                  + "°"
                  + ((uncertain.contains(tempKey(snapshot)) || uncertain.contains("setMode"))
                      ? "*"
                      : ""),
          x,
          y + dp(12),
          paint);
      paint.setTextSize(dp(12));
      c.drawText(tr("ЗАДАДЕНА ТЕМПЕРАТУРА", "TARGET TEMPERATURE"), x, y + dp(43), paint);
    }
  }

  String tempKey(JSONObject p) {
    if (p == null) return "setTemp";
    switch (val(p, "setMode").optString("name")) {
      case "comfort":
        return "setComfortTemp";
      case "eco":
        return "setEcoTemp";
      case "sleep":
        return "setSleepTemp";
      case "delay start":
        return "setDelayedStart";
      default:
        return "setTemp";
    }
  }

  void adjust(int delta, Dial dial) {
    if (!writable() || draft < 0) return;
    draft = Math.max(10, Math.min(30, draft + delta));
    dial.invalidate();
    if (pending != null) handler.removeCallbacks(pending);
    final int n = draft;
    final String h = ip;
    pending =
        () -> {
          pending = null;
          if (h.equals(ip)) manualTemp(n);
        };
    handler.postDelayed(pending, 700);
  }

  void renderSettings(JSONObject p) {
    localButton(
        tr("Локална телеметрия", "Local telemetry"),
        () -> new TelemetryDialog(this, ip, false).open());
    localButton(
        tr("Седмична програма", "Weekly schedule"),
        () -> new TelemetryDialog(this, ip, true).open());
    text(panel, tr("Настройки", "Settings"), 23);
    toggle(p, "setAdaptiveStart", tr("Адаптивен старт", "Adaptive start"));
    toggle(p, "setOpenedWindow", tr("Отворен прозорец", "Open window detection"));
    toggle(p, "setUV", "UV Air Care");
    toggle(p, "setLockDevice", tr("Заключване за деца", "Child lock"));
    edit(p, "setComfortTemp", tr("Комфорт", "Comfort"), false, false);
    edit(p, "setEcoTemp", "ECO", true, false);
    edit(p, "setSleepTemp", tr("Нощен режим", "Night mode"), true, false);
    edit(p, "setDelayedStart", tr("Отложен старт", "Delayed start"), true, true);
    edit(p, "setTCorrection", tr("Температурна корекция", "Temperature correction"), false, false);
    localButton(tr("Преименувай", "Rename"), () -> rename());
  }

  void scan() {
    if (busy) return;
    cancelDraft();
    String h = address == null ? ip : address.getText().toString().trim();
    String prefix = null;
    try {
      ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
      LinkProperties lp = cm.getLinkProperties(cm.getActiveNetwork());
      if (lp != null)
        for (LinkAddress a : lp.getLinkAddresses())
          if (a.getAddress() instanceof Inet4Address && a.getPrefixLength() == 24) {
            String s = a.getAddress().getHostAddress();
            prefix = s.substring(0, s.lastIndexOf('.') + 1);
            break;
          }
    } catch (Exception ignored) {
    }
    if (prefix == null && valid(h)) prefix = h.substring(0, h.lastIndexOf('.') + 1);
    if (prefix == null) {
      status.setText(
          tr(
              "Въведи IP от мрежата за сканиране /24",
              "Enter an IP address in the /24 network to scan"));
      return;
    }
    final String pre = prefix;
    busy = true;
    status.setText(tr("Сканиране: ", "Scanning: ") + pre + "0/24");
    io.execute(
        () -> {
          ExecutorService pool = Executors.newFixedThreadPool(16);
          List<Future<String>> fs = new ArrayList<>();
          for (int i = 1; i < 255; i++) {
            final String host = pre + i;
            fs.add(
                pool.submit(
                    () -> {
                      try {
                        discover(host, 900);
                        return host;
                      } catch (Exception e) {
                        return null;
                      }
                    }));
          }
          ArrayList<String> found = new ArrayList<>();
          for (Future<String> f : fs)
            try {
              String s = f.get();
              if (s != null) found.add(s);
            } catch (Exception ignored) {
            }
          pool.shutdown();
          runOnUiThread(
              () -> {
                if (isDestroyed()) return;
                discovered.clear();
                discovered.addAll(found);
                busy = false;
                notice = tr("Открити: ", "Found: ") + found.size();
                render();
                if (!ip.isEmpty()) refresh();
              });
        });
  }
}
