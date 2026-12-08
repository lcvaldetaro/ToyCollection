@echo off
rem Publishes the Gepetto Toy Database Manager Windows installer (MSI) to its GitHub release.
rem The download link stays the same, so the website does not change.
rem
rem Usage:
rem   publish-installer.bat windows
rem
rem Build the MSI first. This script uploads
rem composeApp\build\outputs\msi\toydatabasemanager.msi
rem The Mac DMGs are published with publish-installer.sh on a Mac.
rem
rem Needs the GitHub CLI (gh), signed in with "gh auth login".
rem Install it with: winget install GitHub.cli

setlocal EnableExtensions

set "APP_NAME=Gepetto Toy Database Manager"
set "REPO=lcvaldetaro/ToyCollection"
set "TAG=toydatabase-current"
set "FILE_NAME=toydatabasemanager.msi"
set "FILE=%~dp0composeApp\build\outputs\msi\%FILE_NAME%"

if /i "%~1"=="windows" goto :check
if /i "%~1"=="mac-m1" goto :mac
if /i "%~1"=="mac-intel" goto :mac
if /i "%~1"=="-h" goto :help
if /i "%~1"=="--help" goto :help
call :usage
exit /b 1

:help
call :usage
exit /b 0

:mac
echo ERROR: The Mac DMGs are published on a Mac with: ./publish-installer.sh %~1 1>&2
exit /b 1

:check
where gh >nul 2>&1
if errorlevel 1 (
    echo ERROR: The GitHub CLI ^(gh^) is not installed. Install it with: winget install GitHub.cli 1>&2
    exit /b 1
)
gh auth status >nul 2>&1
if errorlevel 1 (
    echo ERROR: The GitHub CLI is not signed in. Run: gh auth login 1>&2
    exit /b 1
)
if not exist "%FILE%" (
    echo ERROR: Installer not found: %FILE% ^(build it first^) 1>&2
    exit /b 1
)
gh release view %TAG% --repo %REPO% >nul 2>&1
if errorlevel 1 (
    echo Release %TAG% does not exist in %REPO%. Creating it...
    gh release create %TAG% --repo %REPO% --title "%APP_NAME% (current version)" --notes "Current desktop installers for %APP_NAME%. The download links stay the same for each new version."
    if errorlevel 1 (
        echo ERROR: Cannot create release %TAG% in %REPO% 1>&2
        exit /b 1
    )
)

for %%F in ("%FILE%") do set "LOCAL_SIZE=%%~zF"
set "LOCAL_SHA="
for /f "skip=1 delims=" %%H in ('certutil -hashfile "%FILE%" SHA256') do (
    if not defined LOCAL_SHA set "LOCAL_SHA=%%H"
)
set "LOCAL_SHA=%LOCAL_SHA: =%"

echo App:      %APP_NAME%
echo File:     %FILE_NAME% ^(%LOCAL_SIZE% bytes^)
echo Release:  https://github.com/%REPO%/releases/tag/%TAG%
echo Uploading...

gh release upload %TAG% "%FILE%" --repo %REPO% --clobber
if errorlevel 1 (
    echo ERROR: Upload failed 1>&2
    exit /b 1
)

rem Make sure GitHub has exactly the file that was uploaded.
set "REMOTE_SIZE="
set "REMOTE_SHA="
for /f "tokens=1-3" %%A in ('gh api repos/%REPO%/releases/tags/%TAG% --jq ".assets[] | [.name, .size, .digest] | @tsv"') do (
    if /i "%%A"=="%FILE_NAME%" (
        set "REMOTE_SIZE=%%B"
        set "REMOTE_SHA=%%C"
    )
)
if not "%REMOTE_SIZE%"=="%LOCAL_SIZE%" (
    echo ERROR: Upload check failed: GitHub has %REMOTE_SIZE% bytes, local file has %LOCAL_SIZE% bytes 1>&2
    exit /b 1
)
if defined REMOTE_SHA if /i not "%REMOTE_SHA%"=="null" (
    if /i not "%REMOTE_SHA%"=="sha256:%LOCAL_SHA%" (
        echo ERROR: Upload check failed: SHA-256 on GitHub does not match the local file 1>&2
        exit /b 1
    )
)

echo.
echo ==================================================================
echo SUCCESS: %FILE_NAME% is published.
echo Download link ^(open it in a browser to test^):
echo.
echo   https://github.com/%REPO%/releases/download/%TAG%/%FILE_NAME%
echo ==================================================================
echo.
echo When all installers are published, update versionName, versionCodeMac and
echo versionCodeWindows in the website's version.json, then push the website.
exit /b 0

:usage
echo Usage: %~nx0 windows
echo Publishes the %APP_NAME% MSI to https://github.com/%REPO%/releases/tag/%TAG%
exit /b 0
