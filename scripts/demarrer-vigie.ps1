# Lance l'API et le site Vigie sur Windows, puis ouvre le navigateur.
# Fichier volontairement sans accents : Windows PowerShell 5.1 les lit mal.
#
#   -NouvellesCles   redemande les cles et remplace celles enregistrees
#   -Essai           demarre, verifie, arrete tout et rend la main (utilise par la CI)
param(
    [switch]$NouvellesCles,
    [switch]$Essai
)

$ErrorActionPreference = 'Stop'
$ProgressPreference = 'SilentlyContinue'
$racine = Split-Path -Parent $PSScriptRoot
$processus = @()

function Find-Java21 {
    $dossiers = @($env:JAVA_HOME)
    $dossiers += Get-ChildItem "$env:ProgramFiles\Eclipse Adoptium\jdk-21*" -Directory -ErrorAction SilentlyContinue |
        Sort-Object LastWriteTime -Descending | ForEach-Object { $_.FullName }
    foreach ($d in $dossiers) {
        if ($d -and (Test-Path "$d\bin\javac.exe") -and (Test-Path "$d\release") -and
            (Select-String -Path "$d\release" -Pattern 'JAVA_VERSION="21' -Quiet)) {
            return $d
        }
    }
    throw 'Java 21 (JDK) introuvable. Installe-le depuis https://adoptium.net puis relance.'
}

function Test-PortLibre([int]$port) {
    return -not (Get-NetTCPConnection -LocalPort $port -State Listen -ErrorAction SilentlyContinue)
}

# Les cles sont chiffrees par Windows (DPAPI) : lisibles seulement par ce compte, sur ce PC.
# Elles sont rangees hors du depot, donc jamais dans Git.
function Get-Cle([string]$nom, [string]$variable) {
    $deja = [Environment]::GetEnvironmentVariable($variable)
    if ($deja -and -not $NouvellesCles) { return $deja }
    if ($Essai) { return '' }

    $dossier = Join-Path $env:LOCALAPPDATA 'Vigie'
    $fichier = Join-Path $dossier "$variable.txt"
    if ((Test-Path $fichier) -and -not $NouvellesCles) {
        try {
            $secret = Get-Content $fichier -Raw | ForEach-Object { $_.Trim() } | ConvertTo-SecureString
            return (New-Object Net.NetworkCredential('', $secret)).Password
        } catch {
            Write-Host "La cle $nom enregistree est illisible, il faut la ressaisir." -ForegroundColor Yellow
        }
    }
    while ($true) {
        $saisie = Read-Host "Cle $nom (clic droit pour coller, Entree pour s'en passer)" -AsSecureString
        $cle = (New-Object Net.NetworkCredential('', $saisie)).Password -replace '[\s\p{Cc}]', ''
        if ($saisie.Length -eq 0) { return '' }
        # Ctrl+V n'est pas compris par cette saisie masquee : il donne un seul caractere.
        if ($cle.Length -ge 20) { break }
        Write-Host 'Cle trop courte. Colle-la avec un clic droit, pas avec Ctrl+V.' -ForegroundColor Yellow
    }
    New-Item -ItemType Directory -Force $dossier | Out-Null
    ConvertTo-SecureString $cle -AsPlainText -Force | ConvertFrom-SecureString | Set-Content $fichier
    return $cle
}

function Wait-Page([string]$nom, [string]$url, [int]$secondes) {
    Write-Host "Demarrage : $nom..." -NoNewline
    $fin = (Get-Date).AddSeconds($secondes)
    while ((Get-Date) -lt $fin) {
        try {
            Invoke-WebRequest $url -UseBasicParsing -TimeoutSec 20 | Out-Null
            Write-Host ' OK' -ForegroundColor Green
            return
        } catch {
            Start-Sleep -Seconds 2
            Write-Host '.' -NoNewline
        }
    }
    Write-Host ''
    throw "$nom ne repond pas. Regarde le message d'erreur dans sa fenetre."
}

function Start-Fenetre([string]$titre, [string]$dossier, [string]$commande) {
    $options = @{
        FilePath = 'cmd.exe'; WorkingDirectory = $dossier; PassThru = $true
        ArgumentList = '/k', "title $titre & $commande"
    }
    if ($Essai) { $options.ArgumentList = '/c', $commande; $options.NoNewWindow = $true }
    else { $options.WindowStyle = 'Minimized' }
    return Start-Process @options
}

$code = 0
try {
    $env:JAVA_HOME = Find-Java21
    if (-not (Get-Command npm.cmd -ErrorAction SilentlyContinue)) {
        throw 'Node.js introuvable. Installe-le depuis https://nodejs.org puis relance.'
    }
    if (-not (Test-PortLibre 3000)) {
        throw 'Le port 3000 est deja pris. Ferme les anciennes fenetres de Vigie, puis relance.'
    }
    $portApi = 8081..8090 | Where-Object { Test-PortLibre $_ } | Select-Object -First 1
    if (-not $portApi) { throw 'Aucun port libre entre 8081 et 8090 pour l''API.' }

    # L'API recoit les cles par son environnement ; elles sont retirees avant de lancer le site.
    $env:URLHAUS_AUTH_KEY = Get-Cle 'URLhaus' 'URLHAUS_AUTH_KEY'
    $env:SAFE_BROWSING_API_KEY = Get-Cle 'Google Safe Browsing' 'SAFE_BROWSING_API_KEY'
    foreach ($v in 'URLHAUS_AUTH_KEY', 'SAFE_BROWSING_API_KEY') {
        if (-not (Test-Path "env:$v")) { Write-Host "Sans $v : ce service sera ignore." -ForegroundColor Yellow }
    }
    $env:SERVER_PORT = "$portApi"
    $processus += Start-Fenetre 'Vigie - API' "$racine\backend" 'mvnw.cmd spring-boot:run'
    Remove-Item env:URLHAUS_AUTH_KEY, env:SAFE_BROWSING_API_KEY, env:SERVER_PORT -ErrorAction SilentlyContinue

    $installe = Get-Item "$racine\frontend\node_modules\.package-lock.json" -Force -ErrorAction SilentlyContinue
    if (-not $installe -or $installe.LastWriteTime -lt (Get-Item "$racine\frontend\package-lock.json").LastWriteTime) {
        Write-Host 'Installation des dependances du site (une a deux minutes)...'
        Push-Location "$racine\frontend"
        try { & npm.cmd ci --no-audit --no-fund } finally { Pop-Location }
        if ($LASTEXITCODE -ne 0) { throw 'npm ci a echoue (voir ci-dessus).' }
    }
    $env:BACKEND_URL = "http://localhost:$portApi"
    $processus += Start-Fenetre 'Vigie - site' "$racine\frontend" 'npm.cmd run dev -- -p 3000'

    Wait-Page 'API' "http://localhost:$portApi/actuator/health" 300
    Wait-Page 'site' 'http://localhost:3000' 120

    # Meme chemin que le navigateur : site, puis API.
    $verdict = Invoke-RestMethod 'http://localhost:3000/api/v1/analyses/url' -Method Post `
        -ContentType 'application/json' -Body '{"url":"https://paypa1.com/login"}' -TimeoutSec 30
    if ($verdict.verdict -ne 'DANGEROUS') { throw "Essai rate : paypa1.com est classe $($verdict.verdict)." }
    Write-Host 'Vigie est prete : http://localhost:3000' -ForegroundColor Green

    if (-not $Essai) {
        Start-Process 'http://localhost:3000'
        Read-Host 'Garde cette fenetre ouverte. Appuie sur Entree pour tout arreter' | Out-Null
    }
} catch {
    Write-Host $_.Exception.Message -ForegroundColor Red
    $code = 1
    if (-not $Essai) { Read-Host 'Appuie sur Entree pour fermer Vigie' | Out-Null }
} finally {
    # /T arrete aussi Java et Node, lances par ces fenetres.
    foreach ($p in $processus) { cmd.exe /c "taskkill /PID $($p.Id) /T /F >nul 2>&1" }
}
exit $code
