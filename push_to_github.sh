#!/data/data/com.termux/files/usr/bin/bash
set -e

echo "=========================================="
echo "   ScoreBar Pro v1.0 -> GitHub Pusher"
echo "=========================================="

if ! command -v git >/dev/null 2>&1; then
    echo "[*] Installing git..."
    pkg update -y && pkg install -y git
fi

read -p "أدخل رابط مستودع GitHub (مثال: https://github.com/USERNAME/ScoreBarPro.git): " REPO_URL
if [ -z "$REPO_URL" ]; then
    echo "[-] لم يتم إدخال رابط المستودع!"
    exit 1
fi

git init
git branch -M main
git config user.name "ScoreBarDev"
git config user.email "dev@scorebar.local"
git add .
git commit -m "ScoreBar Pro v1.0.0 - 365Scores to Now Bar Bridge"
git remote remove origin 2>/dev/null || true
git remote add origin "$REPO_URL"
git push -u origin main --force

echo ""
echo "[+] تم الرفع بنجاح! افتح تبويب Actions أو Releases على GitHub خلال دقيقتين لتحميل الـ APK الجاهز."
