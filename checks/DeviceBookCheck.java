package bg.tesylocal;

public final class DeviceBookCheck {
  private static int count;

  private static void check(boolean ok) {
    if (!ok) throw new AssertionError("Failed device check " + (count + 1));
    count++;
  }

  public static void main(String[] args) {
    final String a = "192.168.1.10", b = "192.168.1.11", c = "192.168.1.12";
    String mac = DeviceBook.identity("10:aB:02:03:04:05", "SN123");
    String serial = DeviceBook.identity(null, "sn-123");
    check(mac.equals("mac:10AB02030405"));
    check(mac.equals(DeviceBook.identity("10-AB-02-03-04-05", null)));
    check(mac.equals(DeviceBook.identity("10ab02030405", "")));
    check(serial.equals("serial:SN-123"));
    check(DeviceBook.identity("00:00:00:00:00:00", "SN-123").equals(serial));
    check(DeviceBook.identity("FF:FF:FF:FF:FF:FF", "null").isEmpty());
    check(DeviceBook.identity("02:00:00:00:00:00", "000000").isEmpty());
    check(DeviceBook.identity("bad address", null).isEmpty());
    check(DeviceBook.model(" CN 06 250 EA ").equals("CN 06 250 EA"));
    check(DeviceBook.model("unknown").isEmpty());
    check(DeviceBook.model("bad\nmodel").isEmpty());

    DeviceBook book = new DeviceBook();
    book.restore(a, "", "Bedroom", "");
    check(!book.get(a).stable() && book.get(a).id.equals("ip:" + a));
    check(book.accept(a, mac, "CN06AS").name.equals("Bedroom"));
    check(book.get(a).stable());
    check(book.accept(a, serial, "CN06AS") == null);
    check(book.accept(a, "", "CN06AS") == null);
    check(book.get(a).id.equals(mac));
    check(book.accept(b, mac, "").name.equals("Bedroom"));
    check(book.get(a) == null && book.entries().size() == 1);
    check(book.get(b).model.equals("CN06AS"));
    book.rename(b, "Office");
    check(book.accept(c, mac, "CN06AS").name.equals("Office"));
    check(book.accept(a, serial, "CN06AS").name.equals("TESY"));
    check(book.entries().size() == 2);
    check(book.accept(c, serial, "CN06AS") == null);
    check(book.get(a).id.equals(serial) && book.get(c).id.equals(mac));
    book.forget(c);
    check(book.accept(c, serial, "CN06AS").id.equals(serial));
    check(book.get(a) == null);

    DeviceBook restored = new DeviceBook();
    for (DeviceBook.Entry e : book.entries()) restored.restore(e.host, e.id, e.name, e.model);
    check(restored.get(c).id.equals(serial));
    check(restored.accept(c, "", "") == null);
    check(restored.accept(a, "", "CN05") != null);
    check(restored.accept(a, "", "CN06") == null);
    check(restored.accept(b, "", "CN05") != null);
    check(restored.entries().size() == 3);
    restored.rename(a, "Hall");
    check(!restored.get(b).name.equals("Hall"));
    check(restored.accept(a, mac, "CN05").name.equals("Hall"));
    check(restored.accept(a, "ip:" + b, "CN05") == null);
    System.out.println(count + " device checks passed");
  }
}
