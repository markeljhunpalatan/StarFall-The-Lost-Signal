@echo off
rem Compiles the game and its tests, then runs the tests (see test\starlightrescue\RunTests.java).
rem   test\run-tests.bat                       every test
rem   test\run-tests.bat BossTest NebulaTest   just these
rem   test\run-tests.bat --jobs 1              one at a time
cd /d "%~dp0.."
if exist build\classes rmdir /s /q build\classes
if exist build\test-classes rmdir /s /q build\test-classes
mkdir build\classes build\test-classes
javac -nowarn -encoding UTF-8 -d build\classes src\starlightrescue\*.java || exit /b 1
javac -nowarn -encoding UTF-8 -cp build\classes -d build\test-classes test\starlightrescue\*.java || exit /b 1
java -cp build\classes;build\test-classes starlightrescue.RunTests %*
