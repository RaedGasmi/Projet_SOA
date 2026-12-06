<#
  ParkingFlow - start everything (MySQL, SOAP, Tomcat/REST, JavaFX GUI)

  Put this file in the project root (the folder containing the root pom.xml), then run:
      powershell -ExecutionPolicy Bypass -File .\start-parkingflow.ps1
  Options:
      -Build     run "mvn clean install -DskipTests" first (use after changing code)
      -NoGui     do not open the JavaFX window
      -ResetDb   reload sql\schema.sql + sql\data.sql (resets demo data)

  If your MySQL root password is not empty, set it first in the same terminal:
      $env:DB_PASSWORD = "yourpassword"
#>
param(
    [switch]$Build,
    [switch]$NoGui,
    [switch]$ResetDb
)

$ErrorActionPreference = "Stop"
$root = $PSScriptRoot
if (-not (Test-Path "$root\pom.xml")) { throw "Run this script from the project root (pom.xml not found in $root)." }
Set-Location $root

# ------------------------------------------------------------------ settings
$TomcatHome   = "$env:USERPROFILE\Downloads\apache-tomcat-10.1.62"
$MySqlService = "MySQL84"
$MySqlBin     = "C:\Program Files\MySQL\MySQL Server 8.4\bin"
$SoapPort     = 8081
$RestPort     = 8080

# ------------------------------------------------------------------ helpers
function Info($m)  { Write-Host "[..] $m" -ForegroundColor Cyan }
function Ok($m)    { Write-Host "[OK] $m" -ForegroundColor Green }
function Warn($m)  { Write-Host "[!!] $m" -ForegroundColor Yellow }

function Get-PortOwner($port) {
    $c = Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($c) { return $c.OwningProcess }
    return $null
}

function Wait-Url($url, $seconds) {
    $end = (Get-Date).AddSeconds($seconds)
    while ((Get-Date) -lt $end) {
        try {
            $r = Invoke-WebRequest -Uri $url -UseBasicParsing -TimeoutSec 3
            if ($r.StatusCode -eq 200) { return $true }
        } catch { }
        Start-Sleep -Seconds 2
    }
    return $false
}

# ------------------------------------------------------------------ JAVA_HOME
if (-not $env:JAVA_HOME -or -not (Test-Path "$env:JAVA_HOME\bin\javac.exe")) {
    $jdk = Get-ChildItem "C:\Program Files\Eclipse Adoptium" -Directory -Filter "jdk-17*" -ErrorAction SilentlyContinue |
           Sort-Object Name -Descending | Select-Object -First 1
    if (-not $jdk) { throw "No JDK 17 found in C:\Program Files\Eclipse Adoptium. Set JAVA_HOME manually." }
    $env:JAVA_HOME = $jdk.FullName
}
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
Ok "JAVA_HOME = $env:JAVA_HOME"

# ------------------------------------------------------------------ Maven
$mvn = (Get-Command mvn.cmd -ErrorAction SilentlyContinue).Source
if (-not $mvn) {
    $found = Get-ChildItem "C:\Program Files\JetBrains" -Recurse -Filter mvn.cmd -ErrorAction SilentlyContinue | Select-Object -First 1
    if ($found) { $mvn = $found.FullName }
}
if (-not $mvn) { throw "Maven (mvn.cmd) not found. Install Maven or edit this script." }
Ok "Maven = $mvn"

# ------------------------------------------------------------------ MySQL
$svc = Get-Service -Name $MySqlService -ErrorAction SilentlyContinue
if (-not $svc) {
    Warn "Service '$MySqlService' not found. Assuming MySQL is already running some other way."
} elseif ($svc.Status -ne "Running") {
    Info "Starting MySQL service..."
    try { Start-Service $MySqlService; Ok "MySQL started" }
    catch { throw "Could not start $MySqlService. Run this script in PowerShell as Administrator, or start MySQL manually." }
} else {
    Ok "MySQL already running"
}

if ($ResetDb) {
    Info "Reloading database..."
    $mysql = "$MySqlBin\mysql.exe"
    $pwdArg = @()
    if ($env:DB_PASSWORD) { $pwdArg = @("-p$($env:DB_PASSWORD)") }
    & $mysql -u root @pwdArg -e "source sql/schema.sql"
    & $mysql -u root @pwdArg -e "source sql/data.sql"
    Ok "Database reset"
}

# ------------------------------------------------------------------ Build
if ($Build -or -not (Test-Path "$root\parkingflow-rest\target\parkingflow-rest.war")) {
    Info "Building (mvn clean install -DskipTests)..."
    & $mvn clean install -DskipTests
    if ($LASTEXITCODE -ne 0) { throw "Maven build failed." }
    Ok "Build done"
}

# ------------------------------------------------------------------ SOAP service
$pid8081 = Get-PortOwner $SoapPort
if ($pid8081) {
    $wsdlOk = $false
    try { $wsdlOk = (Invoke-WebRequest "http://localhost:$SoapPort/parkingflow/ParkingService?wsdl" -UseBasicParsing -TimeoutSec 3).StatusCode -eq 200 } catch { }
    if ($wsdlOk) {
        Ok "SOAP service already running on port $SoapPort (PID $pid8081) - reusing it"
    } else {
        $p = Get-Process -Id $pid8081 -ErrorAction SilentlyContinue
        throw "Port $SoapPort is used by '$($p.ProcessName)' (PID $pid8081) and it is not the SOAP service. Stop it (Stop-Process -Id $pid8081) and retry."
    }
} else {
    Info "Starting SOAP service in a new window..."
    $cmd = "`$host.UI.RawUI.WindowTitle='ParkingFlow SOAP'; Set-Location '$root'; & '$mvn' -pl parkingflow-soap exec:java"
    Start-Process powershell -ArgumentList "-NoExit", "-Command", $cmd
}

# ------------------------------------------------------------------ Tomcat / REST
if (-not (Test-Path "$TomcatHome\bin\startup.bat")) { throw "Tomcat not found at $TomcatHome (edit `$TomcatHome in this script)." }
$env:CATALINA_HOME = $TomcatHome

$war      = "$root\parkingflow-rest\target\parkingflow-rest.war"
$deployed = "$TomcatHome\webapps\parkingflow-rest.war"
$needDeploy = (-not (Test-Path $deployed)) -or ((Get-Item $war).LastWriteTime -gt (Get-Item $deployed).LastWriteTime)

$pid8080 = Get-PortOwner $RestPort
if ($pid8080 -and $needDeploy) {
    Info "New WAR found: restarting Tomcat..."
    Start-Process -FilePath "$TomcatHome\bin\shutdown.bat" -WorkingDirectory "$TomcatHome\bin" -WindowStyle Hidden -Wait
    $end = (Get-Date).AddSeconds(20)
    while ((Get-PortOwner $RestPort) -and (Get-Date) -lt $end) { Start-Sleep -Seconds 1 }
    $pid8080 = Get-PortOwner $RestPort
    if ($pid8080) { Warn "Tomcat did not stop; killing PID $pid8080"; Stop-Process -Id $pid8080 -Force; Start-Sleep -Seconds 2; $pid8080 = $null }
}

if ($needDeploy) {
    Info "Deploying parkingflow-rest.war..."
    Remove-Item "$TomcatHome\webapps\parkingflow-rest*" -Recurse -Force -ErrorAction SilentlyContinue
    Remove-Item "$TomcatHome\work\Catalina\localhost\parkingflow-rest" -Recurse -Force -ErrorAction SilentlyContinue
    Copy-Item $war "$TomcatHome\webapps\"
}

if ($pid8080) {
    Ok "Tomcat already running on port $RestPort (PID $pid8080)"
} else {
    Info "Starting Tomcat..."
    Start-Process -FilePath "$TomcatHome\bin\startup.bat" -WorkingDirectory "$TomcatHome\bin"
}

# ------------------------------------------------------------------ wait for services
Info "Waiting for SOAP (WSDL)..."
if (Wait-Url "http://localhost:$SoapPort/parkingflow/ParkingService?wsdl" 90) { Ok "SOAP ready: http://localhost:$SoapPort/parkingflow/ParkingService?wsdl" }
else { Warn "SOAP did not answer in time. Look at the 'ParkingFlow SOAP' window for errors." }

Info "Waiting for REST..."
if (Wait-Url "http://localhost:$RestPort/parkingflow-rest/api/spots" 90) { Ok "REST ready: http://localhost:$RestPort/parkingflow-rest/api" }
else { Warn "REST did not answer in time (500 usually = MySQL/DB_PASSWORD problem). Check $TomcatHome\logs\catalina.*.log" }

# ------------------------------------------------------------------ GUI
if (-not $NoGui) {
    Info "Starting JavaFX GUI in a new window..."
    $cmd = "`$host.UI.RawUI.WindowTitle='ParkingFlow GUI'; Set-Location '$root'; & '$mvn' -pl parkingflow-fx javafx:run"
    Start-Process powershell -ArgumentList "-NoExit", "-Command", $cmd
}

Ok "All done. To stop everything run: .\stop-parkingflow.ps1"
