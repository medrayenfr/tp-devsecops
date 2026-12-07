@echo off
cd /d "%~dp0.."
if exist scripts\ci.yml move /Y scripts\ci.yml .github\workflows\ci.yml
set /p MSG=<scripts\commit-msg.txt
git add -A
git commit -m "%MSG%"
git push
git log --oneline -5 > scripts\push-result.txt 2>&1
pause
