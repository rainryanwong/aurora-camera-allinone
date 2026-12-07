health() {
  local count
  case "$(getprop init.svc.vendor.camera-provider)" in
    running) ;;
    stopped|stopping|restarting) return 1;;
    *) return 2;;
  esac
  count=$(dumpsys -t 3 media.camera | sed -n 's/^Number of camera devices: //p')
  case "$count" in ''|*[!0-9]*) return 2;; esac
  [ "$count" -gt 0 ]
}
restart_and_check() {
  local previous current delay
  previous=$(getprop init.svc_debug_pid.vendor.camera-provider)
  setprop ctl.restart vendor.camera-provider || return 1
  for delay in 1 2 4 8; do
    sleep "$delay"
    current=$(getprop init.svc_debug_pid.vendor.camera-provider)
    [ -n "$current" ] && [ "$current" != "$previous" ] && health && return 0
  done
  return 1
}

# 0 healthy, 1 repeatedly unavailable, 2 inconclusive.
provider_boot_health() {
  local failures=0 delay
  for delay in 0 2 4; do
    [ "$delay" = 0 ] || sleep "$delay"
    health && return 0
    [ "$?" != 1 ] || failures=$((failures+1))
  done
  [ "$failures" = 3 ] && return 1
  return 2
}
