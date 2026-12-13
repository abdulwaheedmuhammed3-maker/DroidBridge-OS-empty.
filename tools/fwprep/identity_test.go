// SPDX-License-Identifier: GPL-3.0-or-later

package main

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
)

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

func TestWriteIPhone14ProIdentityIncludesNativePanel(t *testing.T) {
	root := t.TempDir()
	dir := filepath.Join(root, registryDir)
	if err := os.MkdirAll(dir, 0o755); err != nil {
		t.Fatal(err)
	}
	dt := &dtNode{props: []dtProp{
		{name: "model", value: []byte("iPhone15,2\\x00")},
		{name: "compatible", value: []byte("D73AP\\x00iPhone15,2\\x00AppleARM\\x00")},
		{name: "target-type", value: []byte("D73\\x00")},
	}}
	if err := writeIdentity(dir, dt); err != nil {
		t.Fatal(err)
	}
	b, err := os.ReadFile(filepath.Join(dir, identityFile))
	if err != nil {
		t.Fatal(err)
	}
	for _, want := range []string{
		"machine=iPhone15,2",
		"board=D73AP",
		"target_type=D73",
		"panel_width=1179",
		"panel_height=2556",
		"panel_ppi=460",
	} {
		if !strings.Contains(string(b), want) {
			t.Errorf("identity is missing %q:\\n%s", want, b)
		}
	}
}
