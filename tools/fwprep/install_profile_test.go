// SPDX-License-Identifier: GPL-3.0-or-later

package main

import "testing"

func TestIPhone14ProFirmwareMetadata(t *testing.T) {
	fw, ok := firmwares[phoneProDevice]
	if !ok {
		t.Fatal("iPhone 14 Pro firmware is not registered")
	}
	if fw.ipswSize != 11595753374 {
		t.Errorf("IPSW size = %d, want %d", fw.ipswSize, int64(11595753374))
	}
	if fw.systemImage != "141-10354-223.dmg.aea" || fw.systemSize != 8522825728 {
		t.Errorf("system image = %q (%d bytes)", fw.systemImage, fw.systemSize)
	}
	if fw.cryptexImage != "141-09733-235.dmg.aea" || fw.cryptexSize != 2415919104 {
		t.Errorf("cryptex image = %q (%d bytes)", fw.cryptexImage, fw.cryptexSize)
	}
	if fw.deviceTree != "DeviceTree.d73ap.im4p" || fw.deviceTreeSize != 50817 {
		t.Errorf("device tree = %q (%d bytes)", fw.deviceTree, fw.deviceTreeSize)
	}
	members := fw.members()
	if len(members) != 3 {
		t.Fatalf("firmware members = %d, want 3", len(members))
	}
}
