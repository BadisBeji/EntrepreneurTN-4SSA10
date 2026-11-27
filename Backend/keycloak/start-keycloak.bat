@echo off
REM Demarre Keycloak sur le port 8180 et importe le realm entrepreneurtn.
REM Usage : start-keycloak.bat C:\keycloak\keycloak-26.x.y
REM Compte admin de la console (developpement local uniquement) : admin / admin
if "%~1"=="" (
  echo Usage : %~nx0 ^<dossier_de_keycloak^>
  exit /b 1
)
set "KC_HOME=%~1"
set "HERE=%~dp0"
set KC_BOOTSTRAP_ADMIN_USERNAME=admin
set KC_BOOTSTRAP_ADMIN_PASSWORD=admin

if not exist "%KC_HOME%\bin\kc.bat" (
  echo kc.bat introuvable dans "%KC_HOME%\bin"
  exit /b 1
)

REM Le fichier doit etre dans <keycloak>\data\import pour --import-realm
if not exist "%KC_HOME%\data\import" mkdir "%KC_HOME%\data\import"
copy /Y "%HERE%realm-entrepreneurtn.json" "%KC_HOME%\data\import\" >nul

call "%KC_HOME%\bin\kc.bat" start-dev --http-port=8180 --import-realm
