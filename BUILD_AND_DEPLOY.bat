@echo off
setlocal enabledelayedexpansion

:: ============================================
::  Build AAR and Deploy to Unity (One-Click)
:: ============================================

echo.
echo ========================================
echo   WeChat Login - Build and Deploy
echo ========================================
echo.

if exist "%windir%\System32\chcp.com" chcp 65001 >nul

:: Get current directory where .bat is located
set SCRIPT_DIR=%~dp0
set SCRIPT_DIR=%SCRIPT_DIR:~0,-1%

echo [INFO] Script Location: %SCRIPT_DIR%
echo.

:: Try to find Android Studio project root (look for gradlew.bat)
set PROJECT_ROOT=%SCRIPT_DIR%

echo [INFO] Checking for Android Studio project...
if exist "%PROJECT_ROOT%\gradlew.bat" (
    echo [SUCCESS] Found gradlew.bat in current directory
    set AS_PROJECT=%PROJECT_ROOT%
) else if exist "%SCRIPT_DIR%\gradlew.bat" (
    echo [SUCCESS] Found gradlew.bat
    set AS_PROJECT=%SCRIPT_DIR%
) else (
    echo [ERROR] gradlew.bat not found!
    echo.
    echo This script must be placed in Android Studio project root.
    echo Expected location: Same folder as gradlew.bat
    echo.
    echo Current location: %SCRIPT_DIR%
    echo.
    pause
    exit /b 1
)

set PROJECT_ROOT=%AS_PROJECT%
echo [SUCCESS] Android Studio Project: %PROJECT_ROOT%
echo.

:: Auto-detect Unity project
:: Try multiple possible locations
set UNITY_PROJECT=
set AUTO_DEPLOY=0

echo [INFO] Searching for Unity project...

:: Try 1: wechatlogin subfolder in same directory
if exist "%SCRIPT_DIR%\wechatlogin\Assets" (
    set UNITY_PROJECT=%SCRIPT_DIR%\wechatlogin
    echo [SUCCESS] Found Unity project: %UNITY_PROJECT%
    set AUTO_DEPLOY=1
) else (
    echo [TRY 1] Not found: %SCRIPT_DIR%\wechatlogin
)

:: Try 2: One level up, then wechatlogin
if %AUTO_DEPLOY%==0 (
    if exist "%SCRIPT_DIR%\..\wechatlogin\Assets" (
        set UNITY_PROJECT=%SCRIPT_DIR%\..\wechatlogin
        echo [SUCCESS] Found Unity project: %UNITY_PROJECT%
        set AUTO_DEPLOY=1
    ) else (
        echo [TRY 2] Not found: %SCRIPT_DIR%\..\wechatlogin
    )
)

:: If still not found, disable auto-deploy
if %AUTO_DEPLOY%==0 (
    echo [WARNING] Unity project not found
    echo [INFO] Will build AAR only (manual deployment required)
)

if %AUTO_DEPLOY%==1 (
    set UNITY_LIBS=%UNITY_PROJECT%\Assets\Plugins\Android\libs
)
echo.

:: Create output directory
set OUTPUT_DIR=%PROJECT_ROOT%\build-outputs
set AAR_OUTPUT_DIR=%OUTPUT_DIR%\aar

if not exist "%OUTPUT_DIR%" mkdir "%OUTPUT_DIR%"
if not exist "%AAR_OUTPUT_DIR%" mkdir "%AAR_OUTPUT_DIR%"

:: ========================================
:: STEP 1: Clean
:: ========================================
echo ========================================
echo   Step 1/4: Cleaning previous build
echo ========================================
echo.

call gradlew.bat clean
if errorlevel 1 (
    echo [ERROR] Clean failed!
    pause
    exit /b 1
)
echo [SUCCESS] Clean completed
echo.

:: ========================================
:: STEP 2: Build AAR
:: ========================================
echo ========================================
echo   Step 2/4: Building AAR
echo ========================================
echo.

call gradlew.bat :app:assembleRelease
if errorlevel 1 (
    echo [ERROR] Build failed!
    pause
    exit /b 1
)
echo [SUCCESS] AAR built successfully
echo.

:: ========================================
:: STEP 3: Package AAR
:: ========================================
echo ========================================
echo   Step 3/4: Packaging AAR
echo ========================================
echo.

set AAR_SOURCE=%PROJECT_ROOT%\app\build\outputs\aar\app-release.aar
set AAR_FILENAME=WeChatLogin.aar

if not exist "%AAR_SOURCE%" (
    echo [ERROR] AAR file not found!
    echo Expected: %AAR_SOURCE%
    pause
    exit /b 1
)

echo [INFO] Source: %AAR_SOURCE%
echo [INFO] Destination: %AAR_OUTPUT_DIR%\%AAR_FILENAME%
echo.

copy /Y "%AAR_SOURCE%" "%AAR_OUTPUT_DIR%\%AAR_FILENAME%"
if errorlevel 1 (
    echo [ERROR] Failed to copy AAR!
    pause
    exit /b 1
)

:: Get file size
for %%A in ("%AAR_OUTPUT_DIR%\%AAR_FILENAME%") do set AAR_SIZE=%%~zA
set /a AAR_SIZE_KB=%AAR_SIZE%/1024

echo [SUCCESS] AAR packaged: %AAR_SIZE_KB% KB
echo.

:: ========================================
:: STEP 4: Deploy to Unity (if found)
:: ========================================
echo ========================================
echo   Step 4/4: Deploying to Unity
echo ========================================
echo.

if %AUTO_DEPLOY%==1 (
    if not exist "%UNITY_LIBS%" (
        echo [INFO] Creating Unity libs directory...
        mkdir "%UNITY_LIBS%"
    )
    
    echo [INFO] Copying AAR to Unity...
    echo From: %AAR_OUTPUT_DIR%\%AAR_FILENAME%
    echo To:   %UNITY_LIBS%\%AAR_FILENAME%
    echo.
    
    copy /Y "%AAR_OUTPUT_DIR%\%AAR_FILENAME%" "%UNITY_LIBS%\%AAR_FILENAME%"
    if errorlevel 1 (
        echo [ERROR] Failed to copy to Unity!
        set AUTO_DEPLOY=0
    ) else (
        echo [SUCCESS] AAR deployed to Unity!
        
        :: Check if .meta file exists, if not create a placeholder
        if not exist "%UNITY_LIBS%\%AAR_FILENAME%.meta" (
            echo [INFO] Meta file will be auto-generated by Unity
        )
    )
) else (
    echo [SKIPPED] Unity project not found
    echo [INFO] Manual deployment required
)
echo.

:: Create build info
set INFO_FILE=%AAR_OUTPUT_DIR%\build-info.txt
for /f "tokens=2-4 delims=/ " %%a in ('date /t') do (set BUILD_DATE=%%c-%%a-%%b)
for /f "tokens=1-2 delims=/:" %%a in ('time /t') do (set BUILD_TIME=%%a:%%b)

echo Build Information > "%INFO_FILE%"
echo ================================================== >> "%INFO_FILE%"
echo. >> "%INFO_FILE%"
echo Build Date: %BUILD_DATE% %BUILD_TIME% >> "%INFO_FILE%"
echo AAR File: %AAR_FILENAME% >> "%INFO_FILE%"
echo File Size: %AAR_SIZE_KB% KB >> "%INFO_FILE%"
echo. >> "%INFO_FILE%"
echo Locations: >> "%INFO_FILE%"
echo - Android Studio: %AAR_OUTPUT_DIR% >> "%INFO_FILE%"

if %AUTO_DEPLOY%==1 (
    echo - Unity Project: %UNITY_LIBS% >> "%INFO_FILE%"
    echo. >> "%INFO_FILE%"
    echo [AUTO-DEPLOYED] Successfully copied to Unity >> "%INFO_FILE%"
) else (
    echo. >> "%INFO_FILE%"
    echo [MANUAL REQUIRED] Copy to Unity: >> "%INFO_FILE%"
    echo   From: %AAR_OUTPUT_DIR%\%AAR_FILENAME% >> "%INFO_FILE%"
    echo   To:   [Unity]\Assets\Plugins\Android\libs\ >> "%INFO_FILE%"
)

echo. >> "%INFO_FILE%"
echo Next Steps: >> "%INFO_FILE%"
echo 1. Open Unity Editor >> "%INFO_FILE%"
echo 2. Press Ctrl+R to refresh assets >> "%INFO_FILE%"
echo 3. Build APK: File ^> Build Settings ^> Build >> "%INFO_FILE%"
echo 4. Install and test on Android device >> "%INFO_FILE%"

:: ========================================
:: Summary
:: ========================================
echo ========================================
echo   BUILD SUMMARY
echo ========================================
echo.
echo [✓] AAR Build:    SUCCESS
echo [✓] AAR Package:  SUCCESS (%AAR_SIZE_KB% KB)

if %AUTO_DEPLOY%==1 (
    echo [✓] Unity Deploy: SUCCESS
) else (
    echo [!] Unity Deploy: MANUAL REQUIRED
)

echo.
echo ========================================
echo   Output Locations
echo ========================================
echo.
echo Android Studio Build:
echo   %AAR_OUTPUT_DIR%\%AAR_FILENAME%
echo.

if %AUTO_DEPLOY%==1 (
    echo Unity Project:
    echo   %UNITY_LIBS%\%AAR_FILENAME%
    echo.
    echo ========================================
    echo   NEXT: Open Unity and Refresh (Ctrl+R)
    echo ========================================
) else (
    echo ========================================
    echo   MANUAL STEP REQUIRED
    echo ========================================
    echo.
    echo Copy AAR to Unity:
    echo   From: %AAR_OUTPUT_DIR%\%AAR_FILENAME%
    echo   To:   [Unity]\Assets\Plugins\Android\libs\
    echo.
    echo Then in Unity: Press Ctrl+R to refresh
)

echo.
echo Opening output directory...
start "" "%AAR_OUTPUT_DIR%"

if %AUTO_DEPLOY%==1 (
    timeout /t 2 /nobreak >nul
    echo Opening Unity libs directory...
    start "" "%UNITY_LIBS%"
)

echo.
echo ========================================
echo   Process completed!
echo ========================================
echo.
pause

endlocal

