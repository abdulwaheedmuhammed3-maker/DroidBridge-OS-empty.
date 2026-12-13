// SPDX-License-Identifier: GPL-3.0-or-later
package dev.idroid.panel;

public final class PhoneDisplayTest {
    public static void main(String[] args) {
        PhoneDisplay phone14 = new PhoneDisplay(Device.PHONE, 390, 3);
        if (!phone14.standard()) throw new AssertionError("iPhone 14 default display");
        if (!phone14.mode().equals("1170x2532")) throw new AssertionError(phone14.mode());
        if (!new PhoneDisplay(Device.PHONE, 390, 2).mode().equals("780x1688"))
            throw new AssertionError("iPhone 14 2x mode");
        if (phone14.effective(java.util.Collections.emptyList()) != null)
            throw new AssertionError("standard iPhone 14 mode should not need an override");

        PhoneDisplay pro = new PhoneDisplay(Device.PHONE_PRO, 393, 3);
        if (!pro.standard()) throw new AssertionError("iPhone 14 Pro default display");
        if (!pro.mode().equals("1179x2556")) throw new AssertionError(pro.mode());
        if (!new PhoneDisplay(Device.PHONE_PRO, 393, 2).mode().equals("786x1704"))
            throw new AssertionError("iPhone 14 Pro 2x mode");
        if (pro.effective(java.util.Collections.emptyList()) != null)
            throw new AssertionError("standard iPhone 14 Pro mode should not need an override");

        PhoneDisplay custom = pro.effective(java.util.Arrays.asList("--phone-display", "780x1692@2"));
        if (custom == null || !custom.mode().equals("780x1692"))
            throw new AssertionError("iPhone 14 Pro custom aspect ratio");
        try {
            pro.effective(java.util.Arrays.asList("--phone-display", "123x456@2"));
            throw new AssertionError("invalid display mode was accepted");
        } catch (IllegalArgumentException expected) { }

        for (Device device : new Device[]{Device.PHONE, Device.PHONE_PRO}) {
            for (int w : PhoneDisplay.WIDTHS) {
                PhoneDisplay fast = new PhoneDisplay(device, w, 2);
                PhoneDisplay full = new PhoneDisplay(device, w, 3);
                if (fast.height * 3 != full.height * 2 || fast.width * 3 != full.width * 2
                        || full.height % 2 != 0 || full.width % 2 != 0)
                    throw new AssertionError(device.model + " / " + w);
            }
        }
    }
}
