@echo off
set DIRNAME=%~dp5
if "%DIRNAME%" == "" set DIRNAME=.
"%DIRNAME%gradlew" %*
