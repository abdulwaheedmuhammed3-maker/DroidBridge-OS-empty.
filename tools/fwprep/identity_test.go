// SPDX-License-Identifier: GPL-3.0-or-later

package main

import "testing"

func TestIPhone14ProPanelMetadata(t *testing.T) {
	got, ok := panels["iPhone15,2"]
	if !ok {
		t.Fatal("iPhone 14 Pro panel metadata is missing")
	}
	want := [3]int{1179, 2556, 460}
	if got != want {
		t.Fatalf("iPhone 14 Pro panel = %v, want %v", got, want)
	}
}
