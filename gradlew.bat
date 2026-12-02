@echo off
setlocal EnableExtensions EnableDelayedExpansion
set GRADLE_VERSION=9.5.0
set EXPECTED_SHA256=553c78f50dafcd54d65b9a444649057857469edf836431389695608536d6b746
where gradle >nul 2>nul
if %ERRORLEVEL%==0 (
  for /f "tokens=2" %%G in ('gradle --version ^| findstr /R /C:"^Gradle [0-9]"') do set SYSTEM_GRADLE_VERSION=%%G
  if "!SYSTEM_GRADLE_VERSION!"=="%GRADLE_VERSION%" (
    gradle %*
    exit /b !ERRORLEVEL!
  )
)
set GRADLE_HOME_BASE=%USERPROFILE%\.gradle\nexahost-bootstrap
set GRADLE_HOME=%GRADLE_HOME_BASE%\gradle-%GRADLE_VERSION%
if not exist "%GRADLE_HOME%\bin\gradle.bat" (
  if not exist "%GRADLE_HOME_BASE%" mkdir "%GRADLE_HOME_BASE%"
  powershell -NoProfile -ExecutionPolicy Bypass -Command "$ErrorActionPreference='Stop'; $u='https://services.gradle.org/distributions/gradle-%GRADLE_VERSION%-bin.zip'; $z='%GRADLE_HOME_BASE%\gradle-%GRADLE_VERSION%-bin.zip'; Invoke-WebRequest -Uri $u -OutFile $z; $h=(Get-FileHash -Algorithm SHA256 $z).Hash.ToLowerInvariant(); if ($h -ne '%EXPECTED_SHA256%') { Remove-Item $z -Force; throw 'Gradle distribution SHA-256 verification failed.' }; Expand-Archive -Path $z -DestinationPath '%GRADLE_HOME_BASE%' -Force"
  if errorlevel 1 exit /b 1
)
call "%GRADLE_HOME%\bin\gradle.bat" %*
exit /b %ERRORLEVEL%
