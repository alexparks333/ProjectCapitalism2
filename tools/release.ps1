# Publishes a new version of the mod for players: tools\release.ps1 0.1.1 "What changed"
#
# 1. sets mod_version in gradle.properties,
# 2. builds the jar (build\libs\capitalism-<version>.jar) from this project,
# 3. commits gradle.properties and tags v<version> here (and pushes both),
# 4. makes a GitHub Release v<version> on the PUBLIC releases repo with that jar attached
#    (players download it from there: https://github.com/<RepoOwner>/<ReleaseRepo>/releases/latest).
# Needs the GitHub CLI (gh), logged in once with: gh auth login
# Stop the dev server first: building while it runs can crash it.
param(
    [Parameter(Mandatory = $true)][string]$Version,
    [string]$Notes = "",
    [string]$ReleaseRepo = "alexparks333/ProjectCapitalism2-Releases"
)
# (not Stop: Windows PowerShell 5.1 turns a program's normal stderr output into an error; exit codes are checked instead)
$ErrorActionPreference = "Continue"
function Assert-Ok($what) { if ($LASTEXITCODE -ne 0) { throw "$what failed (exit $LASTEXITCODE)" } }
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

if ($Version -notmatch '^\d+\.\d+\.\d+$') { throw "Version must look like 0.1.1" }
$gh = (Get-Command gh -ErrorAction SilentlyContinue).Source
if (-not $gh) { $gh = "$env:LOCALAPPDATA\gh-cli\bin\gh.exe" }
if (-not (Test-Path $gh)) { $gh = 'C:\Program Files\GitHub CLI\gh.exe' }
if (-not (Test-Path $gh)) { throw "GitHub CLI not found: winget install GitHub.cli, then gh auth login" }

# the version
$propsPath = Join-Path $root 'gradle.properties'
$props = [IO.File]::ReadAllText($propsPath)
$old = [regex]::Match($props, '(?m)^mod_version=(.*)$').Groups[1].Value.Trim()
if ($old -ne $Version) {
    if ([version]$Version -le [version]$old) { throw "New version $Version must be higher than $old" }
    $props = [regex]::Replace($props, '(?m)^mod_version=.*$', "mod_version=$Version")
    [IO.File]::WriteAllText($propsPath, $props)
}

# the jar
& .\gradlew.bat build -x test
if ($LASTEXITCODE -ne 0) { throw "Build failed" }
$jar = Join-Path $root "build\libs\capitalism-$Version.jar"
if (-not (Test-Path $jar)) { throw "No jar at $jar" }

# remember it here
git add gradle.properties
git diff --cached --quiet
if ($LASTEXITCODE -ne 0) { git commit -m "Release v$Version"; Assert-Ok "git commit" }
git tag -a "v$Version" -m "Release v$Version"; Assert-Ok "git tag"
git push; Assert-Ok "git push"
git push origin "v$Version"; Assert-Ok "git push tag"

# publish it
if (-not $Notes) { $Notes = "Version $Version" }
$body = @"
$Notes

**Install / update:** download ``capitalism-$Version.jar`` below and put it in your Minecraft ``mods`` folder.
**Delete the old ``capitalism-*.jar`` first** (two versions at once won't start).
Needs Minecraft 26.3 with NeoForge 26.3.0.119. Your version must match the server's.
"@
& $gh release create "v$Version" $jar --repo $ReleaseRepo --title "Project Capitalism 2 v$Version" --notes $body --latest
if ($LASTEXITCODE -ne 0) { throw "Release failed" }
Write-Host "Released v$Version : https://github.com/$ReleaseRepo/releases/tag/v$Version"
