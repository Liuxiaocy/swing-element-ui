@echo off
rem ---- Shared JDK 8 locator.
rem ---- From a repo-root script:   call "%~dp0tools\jdk8.bat"
rem ---- From mcp-server:           call "%~dp0..\tools\jdk8.bat"
rem ---- Sets JAVAC, JRUN, JAR. Order:
rem ----   JAVA8_HOME -> JAVA8 -> JAVA_HOME (only when it is a JDK 8)
rem ----   -> %ProgramFiles%\Java\jdk1.8* (also ProgramFiles(x86)) -> PATH (with a WARN).
rem ---- Keep this file pure ASCII and CRLF.
rem ---- JAVA_HOME counts only when its release file says JAVA_VERSION="1.8
rem ---- (regex: the dot stands for the quote character).
set "JAVAC=javac"
set "JRUN=java"
set "JAR=jar"
set "JDK8_DIR="
if defined JAVA8_HOME if exist "%JAVA8_HOME%\bin\javac.exe" set "JDK8_DIR=%JAVA8_HOME%"
if not defined JDK8_DIR if defined JAVA8 if exist "%JAVA8%\bin\javac.exe" set "JDK8_DIR=%JAVA8%"
if not defined JDK8_DIR if defined JAVA_HOME if exist "%JAVA_HOME%\bin\javac.exe" findstr /B /R /C:"JAVA_VERSION=.1[.]8" "%JAVA_HOME%\release" >nul 2>nul && set "JDK8_DIR=%JAVA_HOME%"
if not defined JDK8_DIR for /d %%d in ("%ProgramFiles%\Java\jdk1.8*") do if not defined JDK8_DIR if exist "%%~d\bin\javac.exe" set "JDK8_DIR=%%~d"
if not defined JDK8_DIR for /d %%d in ("%ProgramFiles(x86)%\Java\jdk1.8*") do if not defined JDK8_DIR if exist "%%~d\bin\javac.exe" set "JDK8_DIR=%%~d"
if defined JDK8_DIR (
  set "JAVAC=%JDK8_DIR%\bin\javac.exe"
  set "JRUN=%JDK8_DIR%\bin\java.exe"
  set "JAR=%JDK8_DIR%\bin\jar.exe"
) else (
  echo WARN: JDK 8 not found; set JAVA8_HOME or JAVA_HOME; falling back to PATH javac/java
)
exit /b 0
