//go:build windows

package main

import (
	"os/exec"
	"syscall"
)

// No black console window flashing up for each adb command.
func hideWindow(cmd *exec.Cmd) {
	cmd.SysProcAttr = &syscall.SysProcAttr{HideWindow: true, CreationFlags: 0x08000000}
}
