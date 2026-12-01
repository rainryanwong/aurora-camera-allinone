/SERVICE_START pid=/ { reason = "" }
/^CLASSIC_PREPARE_REASON / { reason = substr($0, length("CLASSIC_PREPARE_REASON ") + 1) }
END { if (reason != "") print reason }
