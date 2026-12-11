# Active les hooks Git du dépôt sous Windows (à lancer une fois après le clone).
# Les hooks tournent dans le shell fourni avec Git for Windows.
git config core.hooksPath .githooks
if ($LASTEXITCODE -eq 0) {
    Write-Host "Hooks Git activés : messages de commit vérifiés, clé Jira ajoutée depuis la branche."
}
