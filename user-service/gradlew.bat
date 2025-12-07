@echo off
setlocal

set DIR=%~dp0
set WRAPPER_DIR=%DIR%gradle\wrapper
set WRAPPER_JAR=%WRAPPER_DIR%\gradle-wrapper.jar
set DIST_VERSION=9.0
set DIST_URL=https://services.gradle.org/distributions/gradle-%DIST_VERSION%-bin.zip

REM Ensure wrapper directory exists
if not exist "%WRAPPER_DIR%" (
    mkdir "%WRAPPER_DIR%" >nul 2>&1
)

REM Bootstrap: download gradle-wrapper.jar if missing
if not exist "%WRAPPER_JAR%" (
    echo Gradle wrapper JAR not found. Bootstrapping from %DIST_URL% ...
    set ZIP_PATH=%TEMP%\gradle-%DIST_VERSION%-bin.zip
    
    REM Try curl first (Windows 10+ ships curl)
    where curl >nul 2>&1
    if not errorlevel 1 (
        curl -L -f -o "%ZIP_PATH%" "%DIST_URL%"
        if errorlevel 1 (
            echo curl download failed, falling back to PowerShell...
        )
    )
    
    REM If zip not downloaded, try PowerShell Invoke-WebRequest
    if not exist "%ZIP_PATH%" (
        powershell -NoProfile -ExecutionPolicy Bypass -Command ^
            "$ErrorActionPreference='Stop';" ^
            "$zip = '%ZIP_PATH%';" ^
            "$url = '%DIST_URL%';" ^
            "Invoke-WebRequest -Uri $url -OutFile $zip -UseBasicParsing"
    )
    
    if not exist "%ZIP_PATH%" (
        echo Failed to download Gradle distribution. Trying system Gradle on PATH...
        where gradle >nul 2>&1
        if errorlevel 1 (
            echo No system Gradle found. Please ensure internet access to download Gradle %DIST_VERSION% or install Gradle 8.14+ (or 9.x) and try again.
            exit /b 1
        ) else (
            echo Using system Gradle. Ensure it's 8.14+ (or 9.x) to be compatible with Spring Boot 4.0.0.
            gradle %*
            exit /b %ERRORLEVEL%
        )
    )
    
    REM Extract and copy wrapper jar
    powershell -NoProfile -ExecutionPolicy Bypass -Command ^
        "$ErrorActionPreference='Stop';" ^
        "$zip = '%ZIP_PATH%';" ^
        "$extract = Join-Path $env:TEMP 'gradle-%DIST_VERSION%-bin';" ^
        "if (Test-Path $extract) { Remove-Item -Recurse -Force $extract }" ^
        "; Expand-Archive -Path $zip -DestinationPath $extract -Force;" ^
        "; $jar = Get-ChildItem -Path (Join-Path $extract 'gradle-%DIST_VERSION%/lib') -Filter 'gradle-wrapper-*.jar' | Select-Object -First 1;" ^
        "; if (-not $jar) { throw 'gradle-wrapper jar not found in distribution lib folder.' }" ^
        "; Copy-Item -Force $jar.FullName '%WRAPPER_JAR%';"
    if errorlevel 1 (
        echo Failed to bootstrap Gradle wrapper JAR. Trying system Gradle on PATH...
        where gradle >nul 2>&1
        if errorlevel 1 (
            echo No system Gradle found. Please ensure internet access to download Gradle %DIST_VERSION% or install Gradle 8.14+ (or 9.x) and try again.
            exit /b 1
        ) else (
            echo Using system Gradle. Ensure it's 8.14+ (or 9.x) to be compatible with Spring Boot 4.0.0.
            gradle %*
            exit /b %ERRORLEVEL%
        )
    )
)

set JAVA_EXE=java
if defined JAVA_HOME (
    set JAVA_EXE=%JAVA_HOME%\bin\java.exe
)

"%JAVA_EXE%" -cp "%WRAPPER_JAR%" org.gradle.wrapper.GradleWrapperMain %*
exit /b %ERRORLEVEL%
