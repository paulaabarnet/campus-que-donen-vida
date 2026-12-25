# Arrenca la demo completa: PostgreSQL i Mailpit (Docker), el backend amb dades de demostració i el navegador.
#
#   powershell -ExecutionPolicy Bypass -File server\demo.ps1            (des de l'arrel del projecte)
#   powershell -ExecutionPolicy Bypass -File server\demo.ps1 -Reinicia  (esborra la base de dades i torna a sembrar)
#   O doble clic a demo.cmd (a l'arrel del projecte), o «Executa amb PowerShell» des de l'explorador.
#   demo.cmd -ObreXarxa  obre el port 8081 al firewall de Windows (una sola vegada; demana permís d'administrador)
#                        perquè altres dispositius de la mateixa xarxa s'hi puguin connectar.
#
# Comptes: vegeu CREDENCIALS.md (admin@campusvida.cat i estudiant@campusvida.cat); també hi ha botons d'accés ràpid.
# Correus enviats: http://localhost:8025   Codi del punt per donar: http://localhost:8081/codi-exemple.html
# Atura-ho amb Ctrl+C. MAI facis servir el perfil «demo» en producció: crea comptes amb contrasenyes públiques.
param([switch]$Reinicia, [switch]$SenseNavegador, [switch]$ObreXarxa)
Set-Location $PSScriptRoot

# Si s'ha obert des de l'explorador, la finestra es tanca en acabar: abans d'acabar per un error, s'espera
# que la persona l'hagi pogut llegir.
function Surt([string]$missatge) {
    Write-Host ""
    Write-Host $missatge -ForegroundColor Red
    Write-Host ""
    Read-Host "Prem Enter per tancar"
    exit 1
}

$regla = "Campus vida demo (port 8081)"

# Adreces per entrar des d'altres dispositius de la mateixa xarxa, amb avisos si Windows no els deixarà entrar
function Mostra-Adreces {
    $ips = Get-NetIPAddress -AddressFamily IPv4 -AddressState Preferred -ErrorAction SilentlyContinue |
        Where-Object { $_.IPAddress -notlike "127.*" -and $_.IPAddress -notlike "169.254.*" -and
                       $_.InterfaceAlias -notmatch "vEthernet|WSL|Loopback|VirtualBox|VMware|Docker|Bluetooth" } |
        ForEach-Object { $_.IPAddress }
    if (-not $ips) { return }
    Write-Host ""
    Write-Host "Des d'altres dispositius de la mateixa xarxa:" -ForegroundColor Green
    $ips | ForEach-Object { Write-Host "          http://${_}:8081" -ForegroundColor Green }
    $publiques = @(Get-NetConnectionProfile -ErrorAction SilentlyContinue | Where-Object { $_.NetworkCategory -eq "Public" })
    if ($publiques.Count -gt 0) {
        Write-Host "Atenció: Windows té la xarxa «$($publiques[0].Name)» com a pública i no hi deixarà entrar ningú." -ForegroundColor Yellow
        Write-Host "          Canvia-la a privada: Configuració > Xarxa i Internet > propietats de la xarxa." -ForegroundColor Yellow
    }
    if (-not (Get-NetFirewallRule -DisplayName $regla -ErrorAction SilentlyContinue)) {
        Write-Host "Atenció: el port 8081 encara no està obert al firewall. Executa una vegada  demo.cmd -ObreXarxa" -ForegroundColor Yellow
        Write-Host "          (o, si Windows pregunta si deixa passar Java, marca «Xarxes privades»)." -ForegroundColor Yellow
    }
}

# -ObreXarxa: regla del firewall perquè altres dispositius de la xarxa privada arribin al port 8081
if ($ObreXarxa) {
    if (Get-NetFirewallRule -DisplayName $regla -ErrorAction SilentlyContinue) {
        Write-Host "El port 8081 ja està obert al firewall per a xarxes privades." -ForegroundColor Green
    } else {
        Write-Host "Windows demanarà permís d'administrador per obrir el port 8081 (només xarxes privades)..."
        $ordre = "New-NetFirewallRule -DisplayName '$regla' -Direction Inbound -Protocol TCP -LocalPort 8081 -Action Allow -Profile Private"
        try { Start-Process powershell -Verb RunAs -Wait -ArgumentList "-NoProfile", "-Command", $ordre } catch { }
        if (Get-NetFirewallRule -DisplayName $regla -ErrorAction SilentlyContinue) {
            Write-Host "Port 8081 obert per a xarxes privades." -ForegroundColor Green
        } else {
            Surt "No s'ha pogut obrir el port (s'ha cancel·lat el permís d'administrador?)."
        }
    }
}

# El projecte compila per a Java 25; qualsevol JDK 25 o posterior serveix.
function Test-Java25([string]$exe) {
    try {
        $sortida = & $exe -version 2>&1 | Out-String
        return ($sortida -match 'version "(\d+)') -and ([int]$Matches[1] -ge 25)
    } catch { return $false }
}

# 1. Java 25 o posterior
if (-not (Test-Java25 "java")) {
    $candidats = @()
    if ($env:JAVA_HOME) { $candidats += $env:JAVA_HOME }
    $candidats += Get-ChildItem "$env:USERPROFILE\.jdks", "C:\Program Files\Java", "C:\Program Files\Eclipse Adoptium", "C:\Program Files\Microsoft" -Directory -ErrorAction SilentlyContinue |
        ForEach-Object { $_.FullName }
    $jdk = $candidats | Where-Object { Test-Java25 (Join-Path $_ "bin\java.exe") } | Select-Object -First 1
    if (-not $jdk) { Surt "No trobo Java 25 o posterior. Instal·la'l (des de WebStorm/IntelliJ o adoptium.net) i torna-ho a provar." }
    $env:JAVA_HOME = $jdk
    $env:Path = "$jdk\bin;$env:Path"
}
Write-Host "Java: $(if ($env:JAVA_HOME) { $env:JAVA_HOME } else { 'el del sistema' })"

# 2. Port 8081: potser la demo ja està en marxa en una altra finestra
if (Get-NetTCPConnection -LocalPort 8081 -State Listen -ErrorAction SilentlyContinue) {
    try {
        Invoke-WebRequest "http://localhost:8081/api/health" -UseBasicParsing -TimeoutSec 3 | Out-Null
        Write-Host "La demo ja està en marxa (potser en una altra finestra). S'obre el navegador." -ForegroundColor Green
        if (-not $SenseNavegador) { Start-Process "http://localhost:8081" }
        Mostra-Adreces
        Write-Host ""
        Read-Host "Prem Enter per tancar"
        exit 0
    } catch {
        Surt "Un altre programa ja fa servir el port 8081. Tanca'l (o reinicia l'ordinador) i torna-ho a provar."
    }
}

# 3. Docker: si l'ordre no és al PATH, es busca on la instal·la Docker Desktop; si no està obert, s'obre.
if (-not (Get-Command docker -ErrorAction SilentlyContinue)) {
    $bin = "$env:LOCALAPPDATA\Programs\DockerDesktop\resources\bin", "$env:ProgramFiles\Docker\Docker\resources\bin" |
        Where-Object { Test-Path (Join-Path $_ "docker.exe") } | Select-Object -First 1
    if (-not $bin) { Surt "No trobo Docker. Instal·la Docker Desktop (docker.com) i torna-ho a provar." }
    $env:Path = "$bin;$env:Path"
}
docker info *> $null
if ($LASTEXITCODE -ne 0) {
    $app = "$env:LOCALAPPDATA\Programs\DockerDesktop\Docker Desktop.exe", "$env:ProgramFiles\Docker\Docker\Docker Desktop.exe" |
        Where-Object { Test-Path $_ } | Select-Object -First 1
    if (-not $app) { Surt "Docker no respon. Obre Docker Desktop, espera que digui que està en marxa i torna-ho a provar." }
    Write-Host "Docker Desktop no està obert: l'obro i espero que arrenqui (pot trigar un minut)" -NoNewline
    Start-Process $app
    for ($i = 0; $i -lt 60; $i++) {
        Start-Sleep -Seconds 3
        Write-Host "." -NoNewline
        docker info *> $null
        if ($LASTEXITCODE -eq 0) { break }
    }
    Write-Host ""
    if ($LASTEXITCODE -ne 0) { Surt "Docker Desktop no ha arrencat a temps. Espera que digui que està en marxa i torna-ho a provar." }
}

# 4. Base de dades i correu
if ($Reinicia) { docker compose down -v }
docker compose up -d --wait
if ($LASTEXITCODE -ne 0) { Surt "No s'han pogut arrencar els contenidors de PostgreSQL i Mailpit. Mira els missatges de més amunt." }

# 5. Obre el navegador quan el servidor respongui (en segon pla)
if (-not $SenseNavegador) { Start-Job -ScriptBlock {
    for ($i = 0; $i -lt 120; $i++) {
        try {
            Invoke-WebRequest "http://localhost:8081/api/health" -UseBasicParsing -TimeoutSec 2 | Out-Null
            Start-Process "http://localhost:8081"
            return
        } catch { Start-Sleep -Seconds 2 }
    }
} | Out-Null }

Write-Host ""
Write-Host "Web:      http://localhost:8081   (s'obrira sola quan estigui llesta)" -ForegroundColor Green
Write-Host "Donant:   estudiant@campusvida.cat / estudiant2026"
Write-Host "Personal: admin@campusvida.cat / admin2026   (CREDENCIALS.md)"
Write-Host "Codi del punt: http://localhost:8081/codi-exemple.html   Correus: http://localhost:8025"
Mostra-Adreces
Write-Host "Deixa aquesta finestra oberta mentre facis servir la web. Ctrl+C per aturar."
Write-Host ""

# 6. Backend amb dades de demostració (només se sembren si la base de dades és buida)
& .\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=demo"
if ($LASTEXITCODE -ne 0) { Surt "El servidor s'ha aturat amb un error. Mira els missatges de més amunt." }
