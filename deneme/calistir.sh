mkdir -p cikti
python3 deneme/sunucu.py > cikti/sunucu.txt 2>&1 &
for i in $(seq 60); do grep -q hazır cikti/sunucu.txt && break; sleep 2; done
adb install -r app/build/outputs/apk/release/app-release.apk
KISA=1 timeout 1200 python3 deneme/dene.py 2>&1 | tee cikti/cikti.txt
exit 0
