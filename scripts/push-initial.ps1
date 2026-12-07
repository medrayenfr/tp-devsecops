# Premier push du projet (TP1 Partie 1) - a lancer depuis la racine du projet
$ErrorActionPreference = "Continue"
Set-Location (Split-Path $PSScriptRoot -Parent)
New-Item -ItemType Directory -Force .github\workflows | Out-Null
Move-Item -Force scripts\ci.yml .github\workflows\ci.yml
git init
git add .
git commit -m "Initial commit"
git branch -M main
git remote add origin https://github.com/medrayenfr/tp-devsecops.git
git push -u origin main
