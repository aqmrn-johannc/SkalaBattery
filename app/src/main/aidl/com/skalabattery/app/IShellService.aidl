package com.skalabattery.app;

// Runs inside Shizuku's shell-level process.
interface IShellService {
    // Required by Shizuku: called when the service should stop.
    void destroy() = 16777114;

    // Runs a shell command and returns its output (stdout + stderr).
    String exec(String cmd) = 1;

    // Reads every battery property the phone's health service reports, one per line:
    // "id=<n> rc=<status> long=<value> str=<text>".
    String batteryProperties() = 2;
}
