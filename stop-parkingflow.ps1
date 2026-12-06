<#
  ParkingFlow - stop SOAP service, Tomcat and the GUI.
      powershell -ExecutionPolicy Bypass -File .\stop-parkingflow.ps1
  MySQL is left running (add -StopMySql to stop it too; needs Administrator).
#>
param([switch]$StopMySql)

$TomcatHome = "$env:USERPROFILE\Downloads\apache-tomcat-10.1.62"

if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\javac.exe")) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -Filter "jdk-17*" -ErrorAction SilentlyContinue |
           Sort-Object Name -Descending | Select-Object -First 1
    if ($jdk) { $env:JAVA_HOME = $jdk.FullName }
}
$env:CATALINA_HOME = $TomcatHome

function Stop-Port($port, $label) {
    $c = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($c) {
        Stop-Process -Id $c.OwningProcess -Force -ErrorAction SilentlyContinue
        Write-Host "[OK] Stopped $label (port $port, PID $($c.OwningProcess))" -ForegroundColor Green
    } else {
        Write-Host "[..] $label not running (port $port free)" -ForegroundColor Cyan
    }
}

# Tomcat: graceful first, then force if still listening
if (Test-Path "$TomcatHome\bin\shutdown.bat") { Start-Process -FilePath "$TomcatHome\bin\shutdown.bat" -WorkingDirectory "$TomcatHome\bin" -WindowStyle Hidden -Wait; Start-Sleep -Seconds 4 }
Stop-Port 8080 "Tomcat"
Stop-Port 8081 "SOAP service"

# GUI (JavaFX run by Maven)
Get-CimInstance Win32_Process -Filter "Name='java.exe'" -ErrorAction SilentlyContinue |
    Where-Object { $_.CommandLine -match "parkingflow-fx|ParkingFlowApp" } |
    ForEach-Object { Stop-Process -Id $_.ProcessId -Force -ErrorAction SilentlyContinue; Write-Host "[OK] Stopped GUI (PID $($_.ProcessId))" -ForegroundColor Green }

if ($StopMySql) { Stop-Service MySQL84 -ErrorAction SilentlyContinue; Write-Host "[OK] MySQL stopped" -ForegroundColor Green }
