@echo off
chcp 65001 >nul
java -Dfile.encoding=UTF-8 -cp "%~dp0target\classes;%~dp0target\wenyanj-1.0.0.jar" wenyanj.cli.WenyanJMain %*
