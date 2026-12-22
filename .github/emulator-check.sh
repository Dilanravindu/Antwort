#!/bin/bash
# බොරු WhatsApp + බොරු Gemini එක්ක මුල ඉඳන් අගටම: message එක එනවා -> සිංහල -> reply -> German -> යනවා
P=com.dilan.antwort
mkdir -p shots; rm -f /tmp/gemini.log; touch /tmp/gemini.log
python3 .github/fake_gemini.py > /dev/null 2>&1 &
SERVER=$!; trap 'kill $SERVER' EXIT
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r fakewa/build/outputs/apk/debug/fakewa-debug.apk
adb shell pm grant com.whatsapp android.permission.POST_NOTIFICATIONS
adb shell settings put system screen_off_timeout 1800000
adb shell settings put global hide_error_dialogs 1
adb logcat -c
FAILS=0
ok() { local r=PASS; [ "$1" = 0 ] || { r=FAIL; FAILS=$((FAILS+1)); }; echo "$r $2" | tee -a shots/result.txt; }
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "shots/$1.png"; }
dump() { for i in 1 2 3; do adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 && adb pull /sdcard/ui.xml /tmp/ui.xml > /dev/null 2>&1 && return; sleep 2; done; }
has() { dump; grep -qF "$1" /tmp/ui.xml; ok $? "screen shows: $1"; }
tap() { dump; python3 - "$1" "${2:-text}" <<'PY'
import re, subprocess, sys
x = open('/tmp/ui.xml', encoding='utf-8').read()
for m in re.finditer(r'<node [^>]*>', x):
    n = m.group(0); t = re.search(r' ' + sys.argv[2] + r'="([^"]*)"', n); b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n)
    if t and b and sys.argv[1] in t.group(1):
        a, c, d, e = map(int, b.groups()); subprocess.run(['adb', 'shell', 'input', 'tap', str((a+d)//2), str((c+e)//2)]); sys.exit(0)
sys.exit(1)
PY
ok $? "tap: $1"; sleep 2; }
find() { for n in $(seq 1 25); do dump; if grep -qF "$1" /tmp/ui.xml; then tap "$1"; return; fi; adb shell input swipe 540 1500 540 900 400; sleep 1; done; ok 1 "find: $1"; }
msg() { adb shell "am start -W -n com.whatsapp/.Post --es from '$1' --es text '$2'" > /dev/null; sleep 4; }
sent() { adb logcat -d -s FAKEWA | grep -qF "$1"; ok $? "WhatsApp got: $1"; }

adb shell am start -W -n $P/.MainActivity; shot 01-setup
has "Choose your language"
tap "Choose your language"; shot 01b-languages 1; find "Sinhala"; has "සිංහල"
tap "Add a Gemini API key"
tap "EditText" class; adb shell input text "test-key-123"; shot 02-key 1
tap "Save"; sleep 7
adb shell cmd notification allow_listener $P/$P.Listener
adb shell pm grant $P android.permission.POST_NOTIFICATIONS; sleep 2
msg Mama "Privat 4711"
msg Chef "Können Sie morgen um 8 Uhr kommen? Lukas ist krank."
adb shell am start -W -n $P/.MainActivity; shot 03-chats
has "Chef"; has "Mama"
! grep -qE "4711|morgen" /tmp/gemini.log; ok $? "off chats were not sent"
tap "Chef"; shot 04-confirm 1; tap "Turn on"; sleep 3
has "හෙට උදේ 8ට"
tap "Chef"; shot 05-chat
tap "EditText" class; adb shell input text "ow%smata%senna%spuluwan%s8:30ta"; shot 06-typing 2
tap "Translate: German"; sleep 4; shot 07-preview
has "Passt Ihnen das?"; has "ඒක ඔබට හරිද?"
tap "du"; sleep 5; shot 08-du; has "Passt dir das?"
tap "Sie"; sleep 5
tap "Send"; shot 09-sent 2
sent "reply to=Chef text=Ja, ich kann kommen, aber erst um 8:30 Uhr. Passt Ihnen das?"
adb shell input keyevent HOME
msg Chef "Vielen Dank! 8:30 Uhr passt."
adb shell cmd statusbar expand-notifications; shot 10-notification
has "ගොඩක් ස්තූතියි"
[ "$(grep -c 'Können Sie morgen um 8 Uhr kommen? Lukas ist krank.\\n</message>' /tmp/gemini.log)" -le 2 ]; ok $? "old message not translated again"
tap "ගොඩක් ස්තූතියි"; shot 11-from-notification; has "Vielen Dank"
adb shell input keyevent HOME
adb shell "am start -W -a android.intent.action.PROCESS_TEXT -t text/plain -n $P/.SelectActivity --es android.intent.extra.PROCESS_TEXT 'mata 8:30ta enna puluwan'"; shot 12-select 5
has "Use this"
adb shell input keyevent BACK
adb shell cmd uimode night yes; adb shell settings put system font_scale 1.3; sleep 2
adb shell am start -W -n $P/.MainActivity; sleep 1; adb shell input keyevent BACK; adb shell am start -W -n $P/.MainActivity; shot 13-large-text
! grep -q 4711 /tmp/gemini.log; ok $? "Mama's chat never sent"
[ "$(grep -c "3.5-flash-lite" /tmp/gemini.log)" -le 3 ]; ok $? "slow model is skipped after the first time"
lang() { tap "$1"; find "$2"; sleep 2; }   # settings row එකක් ඔබලා භාෂාවක් තෝරනවා
has "Last translation took"
adb shell settings put system font_scale 1.0; sleep 2
adb shell am start -W -n $P/.MainActivity; sleep 1
lang "App language" "සිංහල"; shot 14-ui-si; has "ඔයාගේ භාෂාවෙන් ලියන්න"
lang "App එකේ භාෂාව" "العربية"; shot 15-ui-ar; has "اكتب بلغتك"
tap "Chef"; shot 16-chat-ar; adb shell input keyevent BACK; sleep 1
lang "لغة التطبيق" "Українська"; shot 17-ui-uk; has "Пишіть своєю мовою"
# වෙන ජාතියක කෙනෙක්: Ukrainian කතා කරන කෙනෙක් Turkish වලින් reply කරනවා
lang "Моя мова" "Українська"; lang "Мова відповіді" "Türkçe"; shot 18-uk-tr
tap "Chef"; tap "EditText" class; adb shell input text "ya%smozhu%s8:30"; sleep 1
tap "Перекласти: Турецька"; sleep 6; shot 19-uk-tr-preview; has "Evet, 8:30 gibi gelebilirim."; has "Так, я можу прийти о 8:30."; has "Офіційно"
# Build 3 එකෙන් update වෙන කෙනෙක්ගේ සිංහල තේරීම නැති වෙන්නෑ
adb shell am force-stop $P
echo '<?xml version="1.0" encoding="utf-8" standalone="yes" ?><map><string name="key">k</string></map>' > /tmp/app.xml
adb push /tmp/app.xml /data/local/tmp/app.xml > /dev/null; adb shell "run-as $P cp /data/local/tmp/app.xml shared_prefs/app.xml"
adb shell am start -W -n $P/.MainActivity; shot 20-upgraded; has "සිංහල"; has "My language"
adb logcat -d -b crash > shots/crash.txt
! grep -q "$P" shots/crash.txt; ok $? "no crash"
cp /tmp/gemini.log shots/
echo "fails: $FAILS"; [ $FAILS = 0 ]
