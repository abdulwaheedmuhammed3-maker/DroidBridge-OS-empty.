// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

/** The phone's logical size and the pixels drawn per point, fixed for one boot. */
final class PhoneDisplay {
    static final String WIDTH = "points", SCALE = "scale";
    static final int[] WIDTHS = {320, 346, 390, 393, 460, 520};
    final Device device;
    final int points, scale, width, height;

    static String prefs(Device device) { return "phone-display-" + device.model; }

    PhoneDisplay(Device device, int requested, int quality) {
        this.device = device;
        int valid = device.panelWidth / 3;
        for (int w : WIDTHS) if (w == requested) valid = w;
        points = valid;
        scale = quality == 2 ? 2 : 3;
        width = points * scale;
        // Keep the selected point width at the device's native screen aspect ratio.
        height = 2 * Math.round(points / device.aspect / 2f) * scale;
    }

    String spec() { return mode() + "@" + scale; }

    PhoneDisplay effective(java.util.List<String> args) {
        int i = args.lastIndexOf("--phone-display");
        if (i < 0) return standard() ? null : this;
        if (i + 1 < args.size()) {
            for (int w : WIDTHS) for (int s = 2; s <= 3; s++) {
                PhoneDisplay candidate = new PhoneDisplay(device, w, s);
                if (candidate.spec().equals(args.get(i + 1))) return candidate;
            }
        }
        throw new IllegalArgumentException("Invalid --phone-display");
    }

    boolean standard() { return points == device.panelWidth / 3 && scale == 3; }
    String mode() { return width + "x" + height; }
}
