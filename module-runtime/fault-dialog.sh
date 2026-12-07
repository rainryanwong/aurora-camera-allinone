# Binder rejects regular module log descriptors. Only pass a pipe to am.
show_fault_dialog() {
    local message rc=0
    message=$(/system/bin/am start --user 0 -f 0x30000000 \
        -n 'com.aurora.camera.compat/.trace.FaultNotification$OpenDiagnostics' \
        --es phase "$1" </dev/null 2>&1) || rc=$?
    printf 'FAULT_DIALOG phase=%s rc=%s %s\n' "$1" "$rc" "$message"
}
