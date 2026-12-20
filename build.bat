@echo off
setlocal
cd /d "%~dp0"
set "LOG=%~dp0build.log"

> "%LOG%" echo Build started %DATE% %TIME%

echo Running shared tests...
>> "%LOG%" echo Running shared tests...
call gradlew.bat test --rerun-tasks --console=plain >> "%LOG%" 2>&1
if errorlevel 1 goto :fail

call :build loaders\fabric\26.4.1
if errorlevel 1 goto :fail
call :build loaders\fabric\1.21.11
if errorlevel 1 goto :fail
call :build loaders\forge\26.4.1
if errorlevel 1 goto :fail
call :build loaders\neoforge\26.4.1
if errorlevel 1 goto :fail

set "MODS=%APPDATA%\ModrinthApp\profiles\Fabric 1.21.11 (2)\mods"
if not exist "%MODS%" goto :done
copy /y "loaders\fabric\1.21.11\build\libs\mcally-fabric-1.21.11-0.1.0.jar" "%MODS%\mcally-fabric-1.21.11-0.1.0.jar" >> "%LOG%" 2>&1
if errorlevel 1 goto :copyfailed
echo Copied 1.21.11 jar to "%MODS%"
>> "%LOG%" echo Copied 1.21.11 jar to "%MODS%"
goto :done

:copyfailed
echo Built, but could not copy the 1.21.11 jar to "%MODS%"
>> "%LOG%" echo Built, but could not copy the 1.21.11 jar to "%MODS%"
goto :done

:build
echo Building %~1...
>> "%LOG%" echo Building %~1...
pushd "%~1"
call gradlew.bat build --console=plain >> "%LOG%" 2>&1
set "RESULT=%ERRORLEVEL%"
popd
exit /b %RESULT%

:done
echo Build complete. Log: "%LOG%"
>> "%LOG%" echo Build complete.
exit /b 0

:fail
echo Build failed. See "%LOG%"
>> "%LOG%" echo Build failed.
exit /b 1
