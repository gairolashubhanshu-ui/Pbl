@echo off
echo ===================================================
echo   Compiling Smart Task Scheduler Backend...
echo ===================================================
javac *.java

if %errorlevel% neq 0 (
    echo.
    echo [ERROR] Compilation failed! Please check the errors above.
    pause
    exit /b %errorlevel%
)

echo.
echo   Packaging into server.jar and cleaning class files...
jar cf server.jar *.class
del /q *.class

echo.
echo ===================================================
echo   Starting Smart Task Scheduler Server...
echo   Open http://localhost:8080 in your browser.
echo ===================================================
java -cp server.jar SimpleHttpServer
pause
