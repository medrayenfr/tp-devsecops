@echo off
cd /d "%~dp0.."
if not exist .github\workflows mkdir .github\workflows
if exist scripts\ci.yml move /Y scripts\ci.yml .github\workflows\ci.yml
git init
git config user.email >nul 2>&1 || git config user.email "medrayenfr@users.noreply.github.com"
git config user.name >nul 2>&1 || git config user.name "medrayenfr"
git add .
git commit -m "Initial commit"
git branch -M main
git remote add origin https://github.com/medrayenfr/tp-devsecops.git
git push -u origin main
git log --oneline -3 > scripts\push-result.txt 2>&1
git status >> scripts\push-result.txt 2>&1
git ls-remote origin >> scripts\push-result.txt 2>&1
pause
