// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

/**
 * The phone's logical display and the GPU's output resolution, fixed for one boot.
 * UIKit keeps its own backing scale; rendering quality changes only the window's output size.
 */
final class PhoneDisplay {
    static final String WIDTH = "points", SCALE = "scale";
    static final int[] WIDTHS = {320, 346, 390, 393, 460, 520};
    final Device device;
    final int points, scale, renderScale;
    final int width, height, renderWidth, renderHeight;

    static String prefs(Device device) { return "phone-display-" + device.model; }

    PhoneDisplay(Device device, int requested, int quality) {
        this(device, requested, 3, quality);
    }

    private PhoneDisplay(Device device, int requested, int uiScale, int quality) {
        this.device = device;
        int valid = device.panelWidth / 3;
        for (int w : WIDTHS) if (w == requested) valid = w;
        points = valid;
        scale = uiScale == 2 ? 2 : 3;
        renderScale = quality == 2 ? 2 : 3;
        // Keep the guest's logical/backing display at its selected UIKit scale.
        int heightPoints = 2 * Math.round(points / device.aspect / 2f);
        width = points * scale;
        height = heightPoints * scale;
        // Only the final Vulkan window is rendered at this lower resolution.
        renderWidth = points * renderScale;
        renderHeight = heightPoints * renderScale;
    }

    /** The guest's display mode: this controls UIKit layout and touch coordinates. */
    String spec() { return mode() + "@" + scale; }
    String mode() { return width + "x" + height; }

    /** The GPU window's output buffer, independently scaled from the guest display mode. */
    String renderMode() { return renderWidth + "x" + renderHeight; }

    PhoneDisplay effective(java.util.List<String> args) {
        int i = args.lastIndexOf("--phone-display");
        if (i < 0) return standard() ? null : this;
        if (i + 1 < args.size()) {
            for (int w : WIDTHS) for (int s = 2; s <= 3; s++) {
                PhoneDisplay candidate = new PhoneDisplay(device, w, s, renderScale);
                if (candidate.spec().equals(args.get(i + 1))) return candidate;
            }
        }
        throw new IllegalArgumentException("Invalid --phone-display");
    }

    boolean standard() {
        return points == device.panelWidth / 3 && scale == 3 && renderScale == 3;
    }
}
