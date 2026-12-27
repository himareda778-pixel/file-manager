package com.ibrahim.malafaty;

/**
 * One row of the Settings screen, declared as data: what it says, what it reads, what it shows
 * before the owner changes anything, and what a tap does. The screen is built from an array of
 * these instead of from hand-written code, so a row cannot exist without all four parts, and a
 * test can walk the array and press every row without guessing from the pixels.
 *
 * <p>A row that has no label, no value reader or no action cannot be constructed at all: the
 * failure happens where the row is declared, not on the owner's phone.
 */
public final class SettingRow {

    /** A heading that names the group of rows under it. Not tappable. */
    public static final int SECTION = 0;
    /** A row that opens a dialog, opens a screen or runs something, and shows a value beside it. */
    public static final int ACTION = 1;
    /** A row that is on or off; the switch itself shows the value. */
    public static final int SWITCH = 2;

    /** Reads what the row shows right now. Never null; an empty string means "nothing to show". */
    public interface Value { String read(); }

    /** What a tap does. */
    public interface Action { void run(); }

    /** Saves a switch position; returns false when the change was refused and must be undone. */
    public interface Toggle { boolean set(boolean on); }

    /** Whether the row belongs on the screen at all (a lock type only exists with a lock on). */
    public interface Shown { boolean visible(); }

    public final String labelKey;
    public final int type;
    public final int icon;
    /** Switch rows: the small second line under the title. */
    public final String subKey;
    public final Value value;
    /** What the row reads before the owner changes anything; null when the value is live info. */
    public final String defaultValue;
    public final Action action;
    public final Toggle toggle;
    public Shown shown;

    private SettingRow(String labelKey, int type, int icon, String subKey, Value value,
                       String defaultValue, Action action, Toggle toggle, Shown shown) {
        if (labelKey == null || labelKey.isEmpty())
            throw new IllegalArgumentException("a settings row needs a label key");
        if (value == null)
            throw new IllegalArgumentException("a settings row needs a value reader: " + labelKey);
        if (action == null)
            throw new IllegalArgumentException("a settings row needs an action: " + labelKey);
        if (type != SECTION && type != ACTION && type != SWITCH)
            throw new IllegalArgumentException("unknown row type " + type + ": " + labelKey);
        if (type == SWITCH && toggle == null)
            throw new IllegalArgumentException("a switch row needs a toggle: " + labelKey);
        this.labelKey = labelKey;
        this.type = type;
        this.icon = icon;
        this.subKey = subKey;
        this.value = value;
        this.defaultValue = defaultValue;
        this.action = action;
        this.toggle = toggle;
        this.shown = shown;
    }

    /** A heading. It shows the label and nothing else; there is nothing to tap. */
    public static SettingRow section(String labelKey) {
        return new SettingRow(labelKey, SECTION, 0, null, () -> "", null, () -> { }, null, null);
    }

    /** A row that opens something and shows a value. {@code defaultValue} null means live info. */
    public static SettingRow action(String labelKey, int icon, Value value, String defaultValue, Action action) {
        return new SettingRow(labelKey, ACTION, icon, null, value, defaultValue, action, null, null);
    }

    /** An on/off row: the value it reads is the state, and a tap flips it. */
    public static SettingRow toggle(String labelKey, String subKey, int icon, Value value,
                                    boolean defaultValue, Toggle toggle) {
        if (toggle == null)
            throw new IllegalArgumentException("a switch row needs a toggle: " + labelKey);
        final SettingRow[] self = new SettingRow[1];
        SettingRow r = new SettingRow(labelKey, SWITCH, icon, subKey, value,
                defaultValue ? S.t("state_on") : S.t("state_off"),
                () -> self[0].toggle.set(!self[0].isOn()), toggle, null);
        self[0] = r;
        return r;
    }

    /** The value a switch row shows: on or off, read from the stored setting itself. */
    public static Value onOff(final java.util.function.BooleanSupplier state) {
        return () -> state.getAsBoolean() ? S.t("state_on") : S.t("state_off");
    }

    /** The row only appears while this holds. */
    public SettingRow when(Shown s) {
        this.shown = s;
        return this;
    }

    /** The on/off state a switch row is in right now. */
    public boolean isOn() {
        return S.t("state_on").equals(value.read());
    }

    public boolean isVisible() {
        try {
            return shown == null || shown.visible();
        } catch (Throwable t) {
            return false;
        }
    }

    public String label() { return S.t(labelKey); }

    /** What the row shows now, never null. */
    public String value() {
        String v = value.read();
        return v == null ? "" : v;
    }

    public boolean isSection() { return type == SECTION; }

    public boolean isSwitch() { return type == SWITCH; }
}
