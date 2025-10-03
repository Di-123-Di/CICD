@echo off
REM CI/CD Pipeline Validator Wrapper Script for Windows
REM This script allows users to run 'cicd' command directly

REM Get the directory where this script is located
set SCRIPT_DIR=%~dp0

REM Default JAR file path (relative to script location)
set DEFAULT_JAR=%SCRIPT_DIR%cicd-cli\target\cicd-cli-1.0.0-SNAPSHOT.jar

REM Check if JAR file exists
if not exist "%DEFAULT_JAR%" (
    echo Error: JAR file not found at %DEFAULT_JAR%
    echo Please build the project first with: mvnw.cmd clean package
    exit /b 1
)

REM Check if Java is available
java -version >nul 2>&1
if %errorlevel% neq 0 (
    echo Error: Java is not installed or not in PATH
    echo Please install Java 21 or higher
    exit /b 1
)

REM Run the Java application with all passed arguments
java -jar "%DEFAULT_JAR%" %*
