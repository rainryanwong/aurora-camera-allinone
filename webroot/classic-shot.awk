# Only attribute records that name this exact camera file.
BEGIN { namePattern = "(^|[^[:alnum:]_.-])" ; dot = filename; gsub(/[.]/, "[.]", dot); namePattern = namePattern dot "([^[:alnum:]_.-]|$)" }
$0 ~ namePattern {
    seen = 1
    if ($0 ~ / AuroraClassicNative: paired /) paired = 1
    if ($0 ~ / AuroraClassicNative: saved /) {
        saved = 1
        rgb = ($0 ~ / rgb=1([[:space:]]|$)/)
        donor = ($0 ~ / gain=donor([[:space:]]|$)/)
    }
    if (index($0, "MiviFwkResult:") && $0 ~ /supernight=on([^[:alnum:]]|$)/) night = 1
}
END {
    if (saved && rgb && donor) print "新经典已处理并写出 RGB 增益图。"
    else if (saved) print "找到新经典保存记录，未确认写出彩色增益图。"
    else if (paired) print "已配对，目前未找到这张照片的新经典保存记录。"
    else if (seen) print "照片已保存，本次未找到新经典保存记录。"
    else print "日志中没有这张照片的记录，无法判断新经典是否参与。"
    if (night) print "本次快门触发了超级夜景。"
}
