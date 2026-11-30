@echo off
setlocal
echo Checking firebase-tools via npx.cmd...
call npx.cmd --yes firebase-tools --version
if errorlevel 1 (
  echo firebase-tools check failed. Install Node.js and run: npm install -g firebase-tools
  exit /b 1
)
echo firebase-tools is available. Run "npx.cmd firebase-tools login" to authenticate when ready.
echo Offline seed fallback is active until a Firebase project is configured.
exit /b 0
